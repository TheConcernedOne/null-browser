/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.util.Log
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.readerOptionsFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExtensionInstallPrompt(
    val id: Long,
    val name: String,
    val permissions: List<String>,
    val canAllowPrivate: Boolean,
)

/** An ephemeral engine surface, never registered as a browser tab or attached to a history recorder. */
data class ExtensionPopup(val extensionId: String, val title: String, val session: GeckoSession)

/** Application-owned. Gecko owns the installed extensions and persists their settings in its profile.
 * All entry points and Gecko callbacks run on Main; the mutex serializes changes and list snapshots.
 */
class Extensions(private val preferences: PreferencesRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val operations = Mutex()
    private lateinit var controller: WebExtensionController
    private lateinit var runtime: GeckoRuntime
    private val readerView = ReaderView()
    private var installed = emptyList<WebExtension>()
    private val sessionActions = mutableMapOf<GeckoSession, MutableMap<String, WebExtension.Action>>()
    private val defaultActions = mutableMapOf<String, WebExtension.Action>()
    private var activeSession: GeckoSession? = null
    private var clickedSession: GeckoSession? = null
    private var clickedExtensionId: String? = null
    private var popupHost: Any? = null
    private val errors = mutableMapOf<String, String>()
    private var busyId: String? = null
    private var promptHost: Any? = null
    private var nextPromptId = 0L
    private val installSource = InstallSource()
    private var promptResult: GeckoResult<WebExtension.PermissionPromptResponse>? = null
    private var promptTimeout: Job? = null

    private val _extensions = MutableStateFlow<List<ExtensionInfo>>(emptyList())
    val extensions = _extensions.asStateFlow()
    private val _installing = MutableStateFlow(false)
    val installing = _installing.asStateFlow()
    private val _installError = MutableStateFlow<String?>(null)
    val installError = _installError.asStateFlow()
    private val _refreshing = MutableStateFlow(true)
    val refreshing = _refreshing.asStateFlow()
    private val _listError = MutableStateFlow<String?>(null)
    val listError = _listError.asStateFlow()
    private val _pendingPrompt = MutableStateFlow<ExtensionInstallPrompt?>(null)
    val pendingPrompt = _pendingPrompt.asStateFlow()
    private val _browserActions = MutableStateFlow<Map<String, ExtensionBrowserAction>>(emptyMap())
    val browserActions = _browserActions.asStateFlow()
    private val _popup = MutableStateFlow<ExtensionPopup?>(null)
    val popup = _popup.asStateFlow()

    /** Called once, in the lazy runtime initializer, before the first session opens. */
    internal fun start(runtime: GeckoRuntime) {
        check(!::controller.isInitialized)
        this.runtime = runtime
        controller = runtime.webExtensionController
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                if (!isUserExtension(extension.id, extension.isBuiltIn)) {
                    return GeckoResult.fromValue(WebExtension.PermissionPromptResponse(true, true, false))
                }
                // Only an AMO install started here may request approval from a resumed prompt host.
                if (promptHost == null || !_installing.value || promptResult != null || installSource.cancelled) {
                    return GeckoResult.fromValue(WebExtension.PermissionPromptResponse(false, false, false))
                }
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                val request = ExtensionInstallPrompt(
                    id = ++nextPromptId,
                    name = extension.metaData?.name?.takeIf { it.isNotBlank() } ?: extension.id,
                    permissions = extensionPermissionDescriptions(
                        permissions.toList(), origins.toList(), dataCollectionPermissions.toList(),
                    ),
                    canAllowPrivate = extension.metaData?.incognito != "not_allowed",
                )
                promptResult = result
                _pendingPrompt.value = request
                promptTimeout = scope.launch {
                    delay(120_000)
                    answerInstall(request.id, false)
                }
                return result
            }

            // Updates requesting additional permissions are declined during background checks.
            override fun onUpdatePrompt(
                extension: WebExtension,
                newPermissions: Array<out String>,
                newOrigins: Array<out String>,
                newDataCollectionPermissions: Array<out String>,
            ) = GeckoResult.deny()

            override fun onOptionalPrompt(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>,
            ) = GeckoResult.deny()
        }
        readerView.start(runtime)
        scope.launch { readerOptionsFlow(preferences).collect { readerView.options(it) } }
        scope.launch {
            operations.withLock {
                try {
                    readInstalled()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _listError.value = "Couldn't load extensions. Try again."
                    Log.w(TAG, "Extension startup failed", error)
                } finally {
                    _refreshing.value = false
                }
            }
            updateAfterStart()
        }
    }

    /** Register tab sessions even before extensions finish loading, so installs also bind existing tabs. */
    internal fun attachSession(session: GeckoSession, reader: ReaderSession) {
        readerView.attach(session, reader)
        sessionActions.getOrPut(session) { mutableMapOf() }
        installed.forEach { session.webExtensionController.setActionDelegate(it, actionDelegate(session)) }
    }

    internal fun detachSession(session: GeckoSession) {
        readerView.detach(session)
        setSessionActive(session, false)
        sessionActions.remove(session)
        installed.forEach { session.webExtensionController.setActionDelegate(it, null) }
    }

    internal fun setSessionActive(session: GeckoSession, active: Boolean) {
        // Rendering activity alone does not set the active tab exposed by the WebExtension tabs API.
        if (active) {
            if (activeSession !== session) {
                activeSession?.let { controller.setTabActive(it, false) }
                dismissPopup()
                activeSession = session
            }
        } else if (activeSession === session) {
            dismissPopup()
            activeSession = null
        }
        controller.setTabActive(session, active)
        publishActions()
    }

    fun setPopupHost(host: Any, resumed: Boolean) {
        if (resumed) popupHost = host
        else if (popupHost === host) {
            popupHost = null
            dismissPopup()
        }
    }

    fun clickBrowserAction(id: String, session: GeckoSession) {
        if (session !== activeSession || popupHost == null) return
        val extension = installed.firstOrNull { it.id == id && canUseAction(it, session) } ?: return
        val action = effectiveAction(extension.id, session)?.takeUnless { it.enabled == false } ?: return
        controller.setTabActive(session, true)
        clickedSession = session
        clickedExtensionId = id
        action.click()
    }

    /** Session identity prevents a stale sheet's disposal from closing a newer popup. */
    fun dismissPopup(session: GeckoSession? = _popup.value?.session) {
        if (session != null && _popup.value?.session !== session) return
        clickedSession = null
        clickedExtensionId = null
        val current = _popup.value ?: return
        _popup.value = null
        current.session.setActive(false)
        if (current.session.isOpen) current.session.close()
    }

    private fun actionDelegate(source: GeckoSession? = null) = object : WebExtension.ActionDelegate {
        override fun onBrowserAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
            if (session == null) defaultActions[extension.id] = action
            else sessionActions[session]?.set(extension.id, action)
            publishActions()
        }

        override fun onTogglePopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? {
            val opener = clickedSession?.takeIf { clickedExtensionId == extension.id } ?: return null
            clickedSession = null
            clickedExtensionId = null
            if (_popup.value?.extensionId == extension.id) {
                dismissPopup()
                return null
            }
            return openPopup(extension, action, opener)
        }

        override fun onOpenPopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? =
            (source ?: activeSession)?.let { openPopup(extension, action, it) }
    }

    private fun canUseAction(extension: WebExtension, session: GeckoSession): Boolean =
        extension.metaData?.enabled == true &&
            (!session.settings.usePrivateMode || extension.metaData?.allowedInPrivateBrowsing == true)

    private fun effectiveAction(id: String, session: GeckoSession): WebExtension.Action? {
        val tabAction = sessionActions[session]?.get(id)
        val default = defaultActions[id]
        return if (tabAction != null && default != null) tabAction.withDefault(default) else tabAction ?: default
    }

    private fun publishActions() {
        val session = activeSession
        _browserActions.value = if (session == null) emptyMap() else installed.mapNotNull { extension ->
            if (!canUseAction(extension, session)) return@mapNotNull null
            val action = effectiveAction(extension.id, session) ?: return@mapNotNull null
            extension.id to ExtensionBrowserAction(
                action.title?.takeIf { it.isNotBlank() } ?: extension.metaData?.name ?: extension.id,
                action.enabled != false, action.badgeText.orEmpty(),
            )
        }.toMap()
    }

    private fun openPopup(extension: WebExtension, action: WebExtension.Action, opener: GeckoSession): GeckoResult<GeckoSession>? {
        val current = installed.firstOrNull { it.id == extension.id } ?: return null
        if (popupHost == null || opener !== activeSession || !opener.isOpen || !canUseAction(current, opener)) return null
        dismissPopup()
        val session = GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(opener.settings.usePrivateMode).build())
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCloseRequest(session: GeckoSession) { dismissPopup(session) }
            override fun onCrash(session: GeckoSession) { dismissPopup(session) }
            override fun onKill(session: GeckoSession) { dismissPopup(session) }
        }
        session.webExtensionController.setTabDelegate(current, object : WebExtension.SessionTabDelegate {
            override fun onCloseTab(extension: WebExtension?, session: GeckoSession): GeckoResult<AllowOrDeny> {
                dismissPopup(session)
                return GeckoResult.allow()
            }
        })
        session.open(runtime)
        _popup.value = ExtensionPopup(extension.id, action.title ?: current.metaData?.name ?: extension.id, session)
        // Action.openPopup marks this as an extension popup and loads its URI after this result resolves.
        return GeckoResult.fromValue(session)
    }

    fun setPromptHost(host: Any, resumed: Boolean) {
        if (resumed) {
            promptHost = host
        } else if (promptHost === host) {
            promptHost = null
            _pendingPrompt.value?.let { answerInstall(it.id, false) }
        }
    }

    fun answerInstall(id: Long, allow: Boolean, allowPrivate: Boolean = false) {
        val request = _pendingPrompt.value?.takeIf { it.id == id } ?: return
        val result = promptResult ?: return
        val granted = allow && promptHost != null
        if (!granted) _installError.value = "Installation cancelled."
        promptResult = null
        _pendingPrompt.value = null
        promptTimeout?.cancel()
        promptTimeout = null
        result.complete(WebExtension.PermissionPromptResponse(
            granted, granted && request.canAllowPrivate && allowPrivate, false,
        ))
    }

    fun installUblock() {
        if (installed.any { it.id == UBLOCK_EXTENSION_ID }) return
        install(UBLOCK_INSTALL_URL)
    }

    /** The tab that started the install is hidden by a lock now: decline it, asked already or not, and say nothing. */
    fun cancelInstallFrom(isHidden: (tabId: String) -> Boolean) {
        if (!installSource.hide(isHidden)) return
        _pendingPrompt.value?.let { answerInstall(it.id, false) }
        _installError.value = null
    }

    /** [tabId]: the tab whose page asks, null for Settings. */
    fun install(url: String, tabId: String? = null) {
        if (!_installing.value) installSource.start(tabId)
        if (!isAmoInstallUrl(url)) {
            _installError.value = "Pocket Zen only installs add-ons from addons.mozilla.org"
            return
        }
        if (_installing.value || busyId != null) return
        if (promptHost == null) {
            _installError.value = "Open Pocket Zen to install this add-on."
            return
        }
        _installing.value = true
        _installError.value = null
        scope.launch {
            operations.withLock {
                try {
                    controller.install(url, WebExtensionController.INSTALLATION_METHOD_MANAGER).awaitResult()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (_installError.value == null && !installSource.cancelled) {
                        _installError.value = "Couldn't install this add-on. Check your connection and try again."
                    }
                    Log.w(TAG, "Add-on install failed or was cancelled", error)
                } finally {
                    _pendingPrompt.value?.let { answerInstall(it.id, false) }
                    refreshAfterOperation()
                    _installing.value = false
                }
            }
        }
    }

    fun clearInstallError() { _installError.value = null }

    fun setEnabled(id: String, enabled: Boolean) = change(id) { extension ->
        if (enabled) controller.enable(extension, WebExtensionController.EnableSource.USER).awaitResult()
        else controller.disable(extension, WebExtensionController.EnableSource.USER).awaitResult()
    }

    fun setAllowedInPrivate(id: String, allowed: Boolean) = change(id) { extension ->
        controller.setAllowedInPrivateBrowsing(extension, allowed).awaitResult()
    }

    fun uninstall(id: String) = change(id) { extension -> controller.uninstall(extension).awaitResult() }

    fun refresh() {
        if (_refreshing.value) return
        _refreshing.value = true
        scope.launch {
            operations.withLock {
                try {
                    refreshAfterOperation()
                } finally {
                    _refreshing.value = false
                }
            }
        }
    }

    private fun change(id: String, action: suspend (WebExtension) -> Unit) {
        if (busyId != null || _installing.value || _refreshing.value) return
        busyId = id
        errors.remove(id)
        publish()
        scope.launch {
            operations.withLock {
                try {
                    installed.firstOrNull { it.id == id }?.let { action(it) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    errors[id] = "Couldn't change this extension. Try again."
                    Log.w(TAG, "Extension operation failed: $id", error)
                } finally {
                    refreshAfterOperation()
                    busyId = null
                    publish()
                }
            }
        }
    }

    private suspend fun readInstalled() {
        val previous = installed
        installed = checkNotNull(controller.list().awaitResult()).filter { isUserExtension(it.id, it.isBuiltIn) }
        val ids = installed.map { it.id }.toSet()
        previous.filterNot { it.id in ids }.forEach { extension ->
            extension.setActionDelegate(null)
            sessionActions.keys.forEach { it.webExtensionController.setActionDelegate(extension, null) }
        }
        defaultActions.keys.retainAll(ids)
        sessionActions.values.forEach { it.keys.retainAll(ids) }
        installed.forEach { extension ->
            sessionActions.keys.forEach { it.webExtensionController.setActionDelegate(extension, actionDelegate(it)) }
            extension.setActionDelegate(actionDelegate())
        }
        _popup.value?.let { popup ->
            val extension = installed.firstOrNull { it.id == popup.extensionId }
            val opener = activeSession
            if (extension == null || opener == null || !canUseAction(extension, opener)) dismissPopup()
        }
        errors.keys.retainAll(installed.map { it.id }.toSet())
        _listError.value = null
        publish()
    }

    private suspend fun refreshAfterOperation() {
        try {
            readInstalled()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _listError.value = "Couldn't refresh extensions. Try again."
            Log.w(TAG, "Extension list failed", error)
        }
    }

    private fun publish() {
        _extensions.value = installed.map { extension ->
            val metadata = extension.metaData
            extensionInfo(
                extension.id, metadata?.name, metadata?.version, metadata?.enabled == true,
                metadata?.allowedInPrivateBrowsing == true, metadata?.optionsPageUrl,
                isBusy = extension.id == busyId, error = errors[extension.id],
            )
        }
        publishActions()
    }

    private suspend fun updateAfterStart() {
        try {
            val now = System.currentTimeMillis()
            val lastAttempt = preferences.get(PrefKeys.EXTENSIONS_LAST_UPDATE_ATTEMPT, 0L)
            if (installed.isEmpty() || !extensionUpdateDue(lastAttempt, now)) return
            // Persist before making requests: failed/offline attempts also respect the daily limit.
            preferences.update(PrefKeys.EXTENSIONS_LAST_UPDATE_ATTEMPT, now)
            installed.toList().forEach { extension ->
                operations.withLock {
                    val current = installed.firstOrNull { it.id == extension.id } ?: return@withLock
                    try {
                        controller.update(current).awaitResult()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.w(TAG, "Extension update failed: ${extension.id}", error)
                    } finally {
                        try {
                            readInstalled()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Log.w(TAG, "Extension list after update failed", error)
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Extension update check failed", error)
        }
    }

    private companion object { const val TAG = "Extensions" }
}

private suspend fun <T> GeckoResult<T>.awaitResult(): T? = suspendCancellableCoroutine { continuation ->
    accept(
        { value -> if (continuation.isActive) continuation.resume(value) },
        { error -> if (continuation.isActive) continuation.resumeWithException(
            error ?: IllegalStateException("Gecko extension operation failed"),
        ) },
    )
}
