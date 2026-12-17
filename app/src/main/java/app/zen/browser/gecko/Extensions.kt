/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.util.Log
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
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

/** Application-owned. Gecko owns the installed extensions and persists their settings in its profile.
 * All entry points and Gecko callbacks run on Main; the mutex serializes changes and list snapshots.
 */
class Extensions(private val preferences: PreferencesRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val operations = Mutex()
    private lateinit var controller: WebExtensionController
    private var installed = emptyList<WebExtension>()
    private val errors = mutableMapOf<String, String>()
    private var busyId: String? = null
    private var promptHost: Any? = null
    private var nextPromptId = 0L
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

    /** Called once, in the lazy runtime initializer, before the first session opens. */
    internal fun start(runtime: GeckoRuntime) {
        check(!::controller.isInitialized)
        controller = runtime.webExtensionController
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                // Arbitrary installs are not exposed. Never approve without a resumed prompt host.
                if (promptHost == null || !_installing.value || extension.id != UBLOCK_EXTENSION_ID || promptResult != null) {
                    return GeckoResult.fromValue(WebExtension.PermissionPromptResponse(false, false, false))
                }
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                val request = ExtensionInstallPrompt(
                    id = ++nextPromptId,
                    name = extension.metaData?.name?.takeIf { it.isNotBlank() } ?: "uBlock Origin",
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
        if (_installing.value || busyId != null || _refreshing.value || installed.any { it.id == UBLOCK_EXTENSION_ID }) return
        _installing.value = true
        _installError.value = null
        scope.launch {
            operations.withLock {
                try {
                    controller.install(UBLOCK_INSTALL_URL, WebExtensionController.INSTALLATION_METHOD_MANAGER).awaitResult()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (_installError.value == null) {
                        _installError.value = "Couldn't install uBlock Origin. Check your connection and try again."
                    }
                    Log.w(TAG, "uBlock Origin install failed or was cancelled", error)
                } finally {
                    _pendingPrompt.value?.let { answerInstall(it.id, false) }
                    refreshAfterOperation()
                    _installing.value = false
                }
            }
        }
    }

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
        installed = checkNotNull(controller.list().awaitResult())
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
