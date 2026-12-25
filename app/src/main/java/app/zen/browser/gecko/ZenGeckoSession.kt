/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import app.zen.browser.ZenBrowserApp
import app.zen.browser.passwords.loginOrigin
import app.zen.browser.service.MediaCommand
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.Autocomplete
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.NavigationDelegate.LoadRequest
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.ProgressDelegate.SecurityInformation
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.io.IOException
import java.lang.ref.WeakReference

/** What the address bar may claim about the current page, taken from Gecko's own security state. */
data class SiteSecurity(
    val isSecure: Boolean,
    val host: String?,
    /** Certificate issuer organisation, when Gecko provides a certificate. */
    val issuer: String?,
    /** Passive or active mixed content was loaded on a secure page. */
    val mixedContent: Boolean,
    /** The user accepted a certificate exception for this site. */
    val isException: Boolean,
)

/**
 * One tab's Gecko engine session plus the delegates the UI needs. The UI attaches it to a single shared
 * [GeckoView] with [attachView]; visible and background-playing sessions stay active ([setVisible]).
 */
class ZenGeckoSession(
    context: Context,
    private val runtime: GeckoRuntime = (context.applicationContext as ZenBrowserApp).geckoRuntime,
    private val tabId: String,
    isIncognito: Boolean = false,
    userAgent: String? = null,
    historyRecorder: HistoryRecorder? = null,
    private val sitePermissions: SitePermissionState = SitePermissionState(),
    /** False for a Glance preview and for locked private tabs: a page there must not start the browser-wide add-on install. */
    @Volatile var allowExtensionInstall: Boolean = true,
    /** The cookie jar (ui/main/PrivateTabs.kt, PrivateJars); null is the ordinary one. Fixed for the session's lifetime. */
    val contextId: String? = null,
) {
    /** Asked when a page wants a generated password; the browser says no for a locked tab. Never offered in a private tab. */
    @Volatile var generatedPasswordsAllowed: () -> Boolean = { true }
    private fun offerGenerated() = !privateMode && generatedPasswordsAllowed()

    private val tag = "ZenGeckoSession[${tabId.take(8)}]"
    private val appContext = context.applicationContext
    private val extensions = (appContext as ZenBrowserApp).extensions
    private val requestedContentPermissions = mutableMapOf<Pair<String, SitePermission>, ContentPermission>()
    // Drop the sink as well as omitting the delegate: private title callbacks cannot persist anything.
    private val historyRecorder = historyRecorder.takeUnless { isIncognito }

    val session = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isIncognito)
            .allowJavascript(true)
            .useTrackingProtection(true)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .apply {
                userAgent?.let { userAgentOverride(it) }
                contextId?.let { contextId(it) }
            }
            .build()
    )

    var progressListener: ProgressListener? = null
    var navigationListener: NavigationListener? = null
    var contentListener: ContentListener? = null
    var downloadListener: DownloadListener? = null
    var promptListener: PromptListener? = null
    var scrollListener: ((Int) -> Unit)? = null
    /** When set, a reclaimed content process calls this instead of reopening the page (Glance closes instead). */
    var onKilled: (() -> Unit)? = null
    var selectionSearchListener: ((String) -> Unit)? = null
    var pageScrollY: Int = 0
        private set
    private val pendingPrompts = mutableMapOf<PagePromptResponse, PagePrompt>()
    private val uploads = UploadCopies()
    private var destroyed = false
    private val privateMode = isIncognito
    private val loginStorage = (appContext as ZenBrowserApp).loginStorage
    private val promptScope = MainScope()
    private var findGeneration = 0

    private var currentUrl: String? = null
    /** Raw document URL, unlike currentUrl which deliberately retains the failed URL on error pages. */
    private var contentUrl: String? = null
    private val reader = ReaderSession(session,
        changed = { navigationListener?.onReaderChange(it.readerable, it.active) },
        failed = { navigationListener?.onReaderFailed() })
    val translations = PageTranslations(session, (appContext as ZenBrowserApp).translations,
        promptScope, { contentUrl }, privateMode)
    private var historyTitle: String? = null
    /** Last URL Gecko reported as a top-level visit (or recorded by the fallback) in this tab. */
    private var lastReportedTopLevelUrl: String? = null
    private var currentTitle: String? = null
    private var failedUrl: String? = null
    private var loadAttemptFailed = false
    private var canGoBack = false
    private var canGoForward = false
    private var sessionState: GeckoSession.SessionState? = null
    private var attachedView: WeakReference<GeckoView>? = null
    private var selectionLifecycle: Lifecycle? = null
    private val selectionLifecycleObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_DESTROY) releaseSelectionDelegate()
    }
    private var trackersBlocked = 0
    /** What a tab that takes this session over (Glance, Open in tab) starts from, as the listeners it replaces last heard it. */
    val trackerCount: Int get() = trackersBlocked
    var security: SiteSecurity? = null
        private set

    /** The content process for this tab crashed or was killed; [recover] brings it back. */
    var crashed = false

    /** False once the content process crashed or was killed, whoever listened: Gecko closes the session with it. */
    val alive: Boolean get() = !crashed && session.isOpen

    /** On screen ([setVisible]). */
    private var visible = false

    /** Android killed the content process while this tab was hidden; it is restored when shown. */
    private var killedInBackground = false

    private var browserVisible = true
    private var pictureInPicture = false
    private val mediaController = (appContext as ZenBrowserApp).mediaPlayback
    private val media = GeckoMediaSession(tabId, isIncognito, mediaController, ::refreshMediaActivity)
    val isPlayingMedia: Boolean get() = media.mediaState.playing

    /**
     * Set while a page is being restored or first loaded, until it reports its real location. A new or reopened
     * session passes through about:blank first; reporting that would blank the address bar and save about:blank
     * as the tab URL.
     */
    private var restoring = false

    /** Whether this session has reported a page location yet. */
    private var reportedLocation = false

    init {
        session.setTranslationsSessionDelegate(translations)
        session.setMediaSessionDelegate(media)
        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                pageScrollY = scrollY
                scrollListener?.invoke(scrollY)
            }
        }
        if (!isIncognito) {
            session.historyDelegate = object : GeckoSession.HistoryDelegate {
                override fun onVisited(
                    session: GeckoSession,
                    url: String,
                    lastVisitedURL: String?,
                    flags: Int,
                ): GeckoResult<Boolean> {
                    val recorder = this@ZenGeckoSession.historyRecorder
                    if (flags and GeckoSession.HistoryDelegate.VISIT_TOP_LEVEL != 0) lastReportedTopLevelUrl = url
                    if (recorder == null || !shouldRecordVisit(url, flags)) return GeckoResult.fromValue(false)
                    recorder.onVisit(url)
                    // Gecko can deliver the title before the visit; fill it after the row is created too.
                    if (contentUrl == url && !loadAttemptFailed) {
                        historyTitle?.let { recorder.onTitle(url, it) }
                    }
                    return GeckoResult.fromValue(true)
                }

                override fun getVisited(session: GeckoSession, urls: Array<out String>): GeckoResult<BooleanArray>? = null
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                reader.pageStarted()
                translations.pageStarted()
                pageScrollY = 0
                scrollListener?.invoke(0)
                sitePermissions.pageStarted()
                Log.d(tag, "onPageStart")
                // Showing our own error page is not a new navigation; keep the failed state.
                if (!url.startsWith(ERROR_PAGE_PREFIX)) {
                    loadAttemptFailed = false
                    historyTitle = null
                    trackersBlocked = 0
                    security = null
                    navigationListener?.onTrackersBlocked(0)
                }
                navigationListener?.onPageStart(url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                Log.d(tag, "onPageStop success=$success failed=$loadAttemptFailed")
                if (!loadAttemptFailed) navigationListener?.onLoadFailed(false)
                val url = contentUrl
                val recorder = historyRecorder
                if (recorder != null && needsFallbackVisit(url, success && !loadAttemptFailed, lastReportedTopLevelUrl)) {
                    recorder.onVisit(url!!)
                    historyTitle?.let { recorder.onTitle(url, it) }
                    lastReportedTopLevelUrl = url
                }
                navigationListener?.onPageStop(success)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                progressListener?.onProgress(progress.toFloat())
            }

            override fun onSecurityChange(session: GeckoSession, securityInfo: SecurityInformation) {
                val info = securityInfo.toSiteSecurity()
                security = info
                navigationListener?.onSecurityChange(info)
            }

            override fun onSessionStateChange(session: GeckoSession, state: GeckoSession.SessionState) {
                sessionState = state
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                Log.d(tag, "onLocationChange")
                // A reopened session passes through about:blank before its restored page; keep showing the old URL.
                if (isRestorePlaceholder(restoring, url)) return
                restoring = false
                reportedLocation = true
                // Our error page is a data: URI; keep reporting the URL that failed so the address bar stays meaningful.
                val isErrorPage = url != null && url.startsWith(ERROR_PAGE_PREFIX)
                if (contentUrl != url) historyTitle = null
                contentUrl = url
                val shown = if (isErrorPage) failedUrl ?: url else url
                currentUrl = shown
                media.locationChanged(shown)
                shown?.let { navigationListener?.onLocationChange(it) }
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                val failure = if (error.code == WebRequestError.ERROR_HTTPS_ONLY) LoadFailure.HTTPS_ONLY else when (error.category) {
                    WebRequestError.ERROR_CATEGORY_NETWORK, WebRequestError.ERROR_CATEGORY_PROXY ->
                        if (isOnline()) LoadFailure.NETWORK else LoadFailure.OFFLINE
                    WebRequestError.ERROR_CATEGORY_SECURITY -> LoadFailure.SECURITY
                    WebRequestError.ERROR_CATEGORY_URI -> LoadFailure.ADDRESS
                    else -> LoadFailure.GENERIC
                }
                Log.w(tag, "onLoadError category=${error.category} code=${error.code} -> $failure") // no page address in logs
                failedUrl = uri
                loadAttemptFailed = true
                navigationListener?.onLoadFailed(true)
                // The security error page has no "proceed anyway" path: certificate checks are never bypassed.
                return GeckoResult.fromValue(errorPageDataUri(uri, failure))
            }

            override fun onLoadRequest(session: GeckoSession, request: LoadRequest): GeckoResult<AllowOrDeny>? {
                if (allowExtensionInstall && isExtensionDownload(request.uri)) {
                    extensions.install(request.uri, tabId)
                    return GeckoResult.deny()
                }
                return if (isLocalFile(request.uri) || navigationListener?.onLoadRequest(request) == true) {
                    GeckoResult.deny()
                } else {
                    null
                }
            }

            override fun onSubframeLoadRequest(session: GeckoSession, request: LoadRequest): GeckoResult<AllowOrDeny>? {
                return if (isLocalFile(request.uri)) GeckoResult.deny() else null
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                this@ZenGeckoSession.canGoBack = canGoBack
                navigationListener?.onHistoryChange(canGoBack, canGoForward)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                this@ZenGeckoSession.canGoForward = canGoForward
                navigationListener?.onHistoryChange(canGoBack, canGoForward)
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onContextMenu(session: GeckoSession, screenX: Int, screenY: Int, element: GeckoSession.ContentDelegate.ContextElement) {
                if (element.linkUri.isNullOrBlank() && element.srcUri.isNullOrBlank()) return
                contentListener?.onContextMenu(LinkContext(element.linkUri, element.srcUri, element.title, element.altText))
            }

            override fun onTitleChange(session: GeckoSession, title: String?) {
                currentTitle = title
                historyTitle = title
                title?.let { navigationListener?.onTitleChange(it) }
                val url = contentUrl
                if (title != null && url != null && !loadAttemptFailed &&
                    shouldRecordVisit(url, GeckoSession.HistoryDelegate.VISIT_TOP_LEVEL)) {
                    historyRecorder?.onTitle(url, title)
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                media.elementFullscreen(fullScreen)
                contentListener?.onFullscreenChange(fullScreen)
            }

            override fun onFirstContentfulPaint(session: GeckoSession) {
                navigationListener?.onFirstContentfulPaint()
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                if (installExtensionResponse(response)) return
                val listener = downloadListener
                if (listener != null) {
                    listener.onDownloadRequest(response, fromNavigation = true)
                } else {
                    try {
                        response.body?.close()
                    } catch (error: IOException) {
                        Log.w(tag, "Could not close unused response", error)
                    }
                }
            }

            override fun onCrash(session: GeckoSession) {
                // Gecko closes the session after a content crash; recover() reopens it.
                Log.w(tag, "onCrash")
                markCrashed()
            }

            override fun onKill(session: GeckoSession) {
                // Android reclaimed the content process to free memory, usually while the tab was in the
                // background. That is not a fault of the page: restore it quietly, now if it is on screen,
                // otherwise the next time it is shown. Only real crashes show the "stopped working" page.
                Log.w(tag, "onKill (content process killed), visible=$visible")
                reader.pageStarted()
                media.reset()
                dismissPrompts()
                val killed = onKilled
                if (killed != null) killed() else if (visible) recover() else killedInBackground = true
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) {
                trackersBlocked++
                navigationListener?.onTrackersBlocked(trackersBlocked)
            }
        }

        session.promptDelegate = object : PromptDelegate {
            override fun onLoginSave(session: GeckoSession, request: PromptDelegate.AutocompleteRequest<Autocomplete.LoginSaveOption>): GeckoResult<PromptDelegate.PromptResponse> {
                if (privateMode || request.options.isEmpty()) return GeckoResult.fromValue(request.dismiss())
                return offerPrompt(request, createModel = { raw, response ->
                    @Suppress("UNCHECKED_CAST")
                    val options = (raw as PromptDelegate.AutocompleteRequest<Autocomplete.LoginSaveOption>).options.toList()
                    PagePrompt.LoginSave(pagePromptHost(options.first().value.origin), options,
                        loginStorage::approve, { origin -> withContext(Dispatchers.IO) { loginStorage.repository.neverSave(origin) } }, response)
                }, prepare = { model ->
                    val save = model as PagePrompt.LoginSave
                    withContext(Dispatchers.IO) {
                        val allowed = loginStorage.repository.canSave(save.origin, privateMode)
                        save.updating = allowed && loginStorage.repository.existing(save.options.first().value.toInput()) != null
                        allowed
                    }
                })
            }

            override fun onLoginSelect(session: GeckoSession, request: PromptDelegate.AutocompleteRequest<Autocomplete.LoginSelectOption>): GeckoResult<PromptDelegate.PromptResponse> {
                if (planLoginSelect(request.options.map { it.hint }, offerGenerated()) is LoginSelectPlan.None) return GeckoResult.fromValue(request.dismiss())
                val page = loginOrigin(contentUrl ?: currentUrl).orEmpty()
                return offerPrompt(request, createModel = { raw, response ->
                    @Suppress("UNCHECKED_CAST")
                    val options = (raw as PromptDelegate.AutocompleteRequest<Autocomplete.LoginSelectOption>).options.toList()
                    when (val plan = planLoginSelect(options.map { it.hint }, offerGenerated())) {
                        is LoginSelectPlan.Saved -> {
                            val saved = plan.indices.map { options[it] }
                            PagePrompt.LoginSelect(pagePromptHost(saved.first().value.origin), saved, response)
                        }
                        is LoginSelectPlan.Generate -> PagePrompt.GeneratedPassword(
                            pagePromptHost(page), page, loginStorage::approve,
                            { entry -> withContext(Dispatchers.IO) { runCatching { loginStorage.repository.save(entry.toInput()) }.getOrDefault(false) } },
                            response,
                        )
                        LoginSelectPlan.None -> error("No login choice to show")
                    }
                }, prepare = { model ->
                    withContext(Dispatchers.IO) {
                        if (model is PagePrompt.GeneratedPassword) loginStorage.repository.canSave(model.origin, privateMode)
                        else (appContext as ZenBrowserApp).preferencesRepository.get(app.zen.browser.prefs.PrefKeys.AUTOFILL_LOGINS, true)
                    }
                })
            }

            override fun onAlertPrompt(session: GeckoSession, prompt: PromptDelegate.AlertPrompt) = offerPrompt(prompt)
            override fun onButtonPrompt(session: GeckoSession, prompt: PromptDelegate.ButtonPrompt) = offerPrompt(prompt)
            override fun onTextPrompt(session: GeckoSession, prompt: PromptDelegate.TextPrompt) = offerPrompt(prompt)
            override fun onAuthPrompt(session: GeckoSession, prompt: PromptDelegate.AuthPrompt) = offerPrompt(prompt)
            override fun onChoicePrompt(session: GeckoSession, prompt: PromptDelegate.ChoicePrompt) = offerPrompt(prompt)
            override fun onDateTimePrompt(session: GeckoSession, prompt: PromptDelegate.DateTimePrompt) = offerPrompt(prompt)
            override fun onColorPrompt(session: GeckoSession, prompt: PromptDelegate.ColorPrompt) = offerPrompt(prompt)
            override fun onFilePrompt(session: GeckoSession, prompt: PromptDelegate.FilePrompt) = offerPrompt(prompt)
            override fun onBeforeUnloadPrompt(session: GeckoSession, prompt: PromptDelegate.BeforeUnloadPrompt) = offerPrompt(prompt)
            override fun onRepostConfirmPrompt(session: GeckoSession, prompt: PromptDelegate.RepostConfirmPrompt) = offerPrompt(prompt)
            override fun onSharePrompt(session: GeckoSession, prompt: PromptDelegate.SharePrompt) = offerPrompt(prompt)
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: ContentPermission,
            ): GeckoResult<Int>? {
                val kind = SitePermission.fromContent(perm.permission)
                val host = permissionHost(perm.uri)
                if (kind != null && host != null && !privateMode) requestedContentPermissions[host to kind] = perm
                val allowed = if (privateMode) kind != null && permissionAllowed(perm.uri, kind)
                    else perm.value == ContentPermission.VALUE_ALLOW
                if (!allowed && kind != null && host != null) contentListener?.onPermissionBlocked(host, kind, sitePermissions.page)
                // Gecko asks for Android's location permission after resolving the content permission.
                return GeckoResult.fromValue(if (allowed) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY)
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession, uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback,
            ) {
                val camera = video?.isNotEmpty() == true
                val microphone = audio?.isNotEmpty() == true
                // Evaluate both so each blocked capability can be offered once.
                val cameraAllowed = !camera || permissionAllowed(uri, SitePermission.CAMERA)
                val micAllowed = !microphone || permissionAllowed(uri, SitePermission.MICROPHONE)
                if (cameraAllowed && micAllowed) callback.grant(video?.firstOrNull(), audio?.firstOrNull())
                else callback.reject()
            }

            override fun onAndroidPermissionsRequest(
                session: GeckoSession, requested: Array<out String>?, callback: GeckoSession.PermissionDelegate.Callback,
            ) {
                val permissions = requested.orEmpty().toList().toTypedArray()
                val uri = currentUrl ?: contentUrl.orEmpty()
                fun respond(stored: List<ContentPermission>) {
                    val permitted = permissions.map { name ->
                        val kind = SitePermission.fromAndroid(name)
                        val saved = stored.firstOrNull { SitePermission.fromContent(it.permission) == kind }
                        if (kind == null) false
                        else if (saved != null && kind.canRemember) saved.value == ContentPermission.VALUE_ALLOW
                        else permissionAllowed(uri, kind, checkAndroid = false)
                    }.all { it }
                    if (!permitted || destroyed || uri != (currentUrl ?: contentUrl.orEmpty())) { callback.reject(); return }
                    if (permissions.all(::androidPermissionGranted)) { callback.grant(); return }
                    contentListener?.onAndroidPermissionsRequest(permissions.toList()) { granted ->
                        if (!destroyed && granted && permissions.all(::androidPermissionGranted)) callback.grant() else callback.reject()
                    } ?: callback.reject()
                }
                if (privateMode) respond(emptyList())
                else runtime.storageController.getPermissions(uri, false).accept(
                    { respond(it.orEmpty()) }, { callback.reject() },
                )
            }
        }

        session.open(runtime)
        extensions.attachSession(session, reader)
    }

    fun loadUrl(url: String) {
        if (!isLocalFile(url)) {
            if (crashed || killedInBackground) reopen()
            // Gecko reports page start only once the request is under way; on a cold start that is seconds away.
            // Announce the load now so the UI can show activity (and Stop) straight away. onPageStop ends it.
            navigationListener?.onPageStart(url)
            if (!reportedLocation && url != "about:blank") restoring = true
            session.loadUri(url)
        }
    }

    fun toggleReaderView() = reader.toggle()

    fun goBack() {
        if (reader.state.active) reader.toggle() else session.goBack()
    }
    fun goForward() = session.goForward()
    fun reload() = if (crashed) recover() else session.reload()
    fun stop() = session.stop()

    /** The page action is explicitly labelled Always allow for stored content permissions in normal tabs. */
    fun allowSitePermission(host: String, kind: SitePermission) {
        if (!privateMode && kind.canRemember) {
            val permission = requestedContentPermissions[host to kind] ?: return
            runtime.storageController.setPermission(permission, ContentPermission.VALUE_ALLOW)
        } else {
            sitePermissions.allow(host, kind)
        }
        reload()
    }

    private fun androidPermissionGranted(name: String) = appContext.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED

    private fun permissionAllowed(uri: String, kind: SitePermission, checkAndroid: Boolean = true): Boolean {
        val host = permissionHost(uri) ?: return false
        val androidGranted = !checkAndroid || kind.androidPermissions.isEmpty() ||
            if (kind == SitePermission.LOCATION) androidPermissionGranted(android.Manifest.permission.ACCESS_COARSE_LOCATION)
            else kind.androidPermissions.all(::androidPermissionGranted)
        if (sitePermissions.allows(host, kind) && androidGranted) return true
        contentListener?.onPermissionBlocked(host, kind, sitePermissions.page)
        return false
    }

    fun find(text: String, callback: (FindResult) -> Unit) {
        val generation = ++findGeneration
        if (text.isEmpty()) { session.finder.clear(); callback(FindResult()); return }
        session.finder.displayFlags = GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL
        session.finder.find(text, 0).accept({ result ->
            if (generation == findGeneration && !destroyed)
                callback(result?.let { FindResult(it.current, it.total, it.found) } ?: FindResult())
        }, { if (generation == findGeneration) callback(FindResult()) })
    }

    fun findNext(backwards: Boolean, callback: (FindResult) -> Unit) {
        val generation = ++findGeneration
        session.finder.find(null, if (backwards) GeckoSession.FINDER_FIND_BACKWARDS else 0).accept({ result ->
            if (generation == findGeneration && !destroyed)
                callback(result?.let { FindResult(it.current, it.total, it.found) } ?: FindResult())
        }, { if (generation == findGeneration) callback(FindResult()) })
    }

    fun clearFind() { findGeneration++; if (!destroyed && session.isOpen) session.finder.clear() }

    /** For a request made for this page outside the page. */
    val fetchFlags: Int get() = when {
        !privateMode -> GeckoWebExecutor.FETCH_FLAGS_NONE
        contextId == null -> GeckoWebExecutor.FETCH_FLAGS_PRIVATE
        // It cannot use another jar, so go without cookies rather than with those of the ordinary private tabs.
        else -> GeckoWebExecutor.FETCH_FLAGS_PRIVATE or GeckoWebExecutor.FETCH_FLAGS_ANONYMOUS
    }

    /** Fetch through Gecko's cookie jar (including private mode), then use the existing download offer. */
    fun download(url: String) {
        if (allowExtensionInstall && isExtensionDownload(url)) {
            extensions.install(url, tabId)
            return
        }
        if (isLocalFile(url)) return
        GeckoWebExecutor(runtime).fetch(
            WebRequest.Builder(url).referrer(currentUrl).build(),
            fetchFlags,
        ).accept({ response ->
            when {
                response == null -> contentListener?.onDownloadFailed()
                destroyed -> response.body?.close()
                installExtensionResponse(response) -> Unit
                else -> downloadListener?.onDownloadRequest(response, fromNavigation = false) ?: response.body?.close()
            }
        }, { contentListener?.onDownloadFailed() })
    }

    private fun installExtensionResponse(response: WebResponse): Boolean {
        if (!allowExtensionInstall) return false
        val mime = response.headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
        if (!isExtensionDownload(response.uri, mime)) return false
        try { response.body?.close() } catch (_: IOException) { }
        extensions.install(response.uri, tabId)
        return true
    }

    fun canGoBack(): Boolean = canGoBack
    fun canGoForward(): Boolean = canGoForward
    fun getTitle(): String? = currentTitle
    fun getUrl(): String? = currentUrl

    /**
     * Media tabs retain activity/priority without retaining input focus or a background compositor.
     */
    fun setVisible(visible: Boolean) {
        this.visible = visible
        if (!visible) {
            pictureInPicture = false
            releaseSelectionDelegate()
        }
        if (visible && killedInBackground) recover()
        extensions.setSessionActive(session, visible)
        refreshMediaActivity()
    }

    /** Focus follows the browser; media retention also covers GeckoView's automatic surface teardown. */
    fun setBrowserVisible(visible: Boolean) {
        browserVisible = visible
        val view = attachedView?.get()
        if (!visible && !pictureInPicture) {
            releaseSelectionDelegate()
        } else if (this.visible && view?.isAttachedToWindow == true && view.session !== session) {
            attachView(view)
        }
        refreshMediaActivity()
    }

    fun setPictureInPicture(enabled: Boolean) {
        pictureInPicture = enabled
        setBrowserVisible(browserVisible)
    }

    private fun refreshMediaActivity() {
        if (destroyed || !session.isOpen) return
        val shown = visible && (browserVisible || pictureInPicture)
        val keepPlaying = isPlayingMedia && (mediaController.backgroundPlaybackEnabled || pictureInPicture)
        // GeckoView's Display uses maybeSetActive(false) when its surface disappears or is released.
        // In GV 162 this public flag defers that deactivation, including across tab/view swaps.
        session.sessionPictureInPicture.setKeepActive(keepPlaying || pictureInPicture)
        if (!shown && isPlayingMedia && !keepPlaying) media.command(MediaCommand.PAUSE)
        session.setFocused(shown)
        session.setActive(shown || keepPlaying)
        session.setPriorityHint(if (shown || keepPlaying) GeckoSession.PRIORITY_HIGH else GeckoSession.PRIORITY_DEFAULT)
    }

    /** Shows this session in [view]. GeckoView releases whichever session it showed before. */
    fun attachView(view: GeckoView) {
        if (destroyed) return
        attachedView?.get()?.takeIf { it !== view }?.let(::detachView)
        attachedView = WeakReference(view)
        if (!session.isOpen || !visible || !browserVisible && !pictureInPicture) return
        if (view.session !== session) view.setSession(session)
        // The wrapper is owned by the ViewModel and has an application Context. Resolve the current
        // Activity from the attached view so rotation cannot leave the selection bar on an old Activity.
        if (session.selectionActionDelegate !is SearchSelectionActionDelegate) {
            view.context.selectionActivity()?.let { activity ->
                session.selectionActionDelegate = SearchSelectionActionDelegate(activity) { text ->
                    if (visible && !destroyed) selectionSearchListener?.invoke(text)
                }
                selectionLifecycle = (activity as? LifecycleOwner)?.lifecycle
                selectionLifecycle?.addObserver(selectionLifecycleObserver)
            }
        }
        refreshMediaActivity()
    }

    /** Lets go of whichever view shows it: Glance hands its page to a tab, whose view attaches it next. */
    fun detachFromView() { attachedView?.get()?.let(::detachView) }

    fun detachView(view: GeckoView) {
        if (attachedView?.get() === view) releaseSelectionDelegate()
        if (view.session === session) {
            view.releaseSession()
        }
        if (attachedView?.get() === view) {
            attachedView = null
        }
        refreshMediaActivity()
    }

    private fun releaseSelectionDelegate() {
        (session.selectionActionDelegate as? SearchSelectionActionDelegate)?.dismiss()
        session.selectionActionDelegate = null
        selectionLifecycle?.removeObserver(selectionLifecycleObserver)
        selectionLifecycle = null
    }

    /** Reopens a crashed session and restores its history, or reloads its last URL. */
    fun recover() {
        val state = sessionState
        val url = currentUrl
        reopen()
        restoring = state != null || url != null
        when {
            state != null -> session.restoreState(state)
            url != null -> loadUrl(url)
        }
    }

    private fun reopen() {
        if (!session.isOpen) session.open(runtime)
        killedInBackground = false
        crashed = false
        navigationListener?.onCrashChange(false)
    }

    private fun markCrashed() {
        reader.pageStarted()
        media.reset()
        dismissPrompts()
        crashed = true
        navigationListener?.onPageStop(false)
        navigationListener?.onCrashChange(true)
    }

    fun captureBitmap(callback: (Bitmap?) -> Unit) {
        val view = attachedView?.get()
        if (view == null || view.session !== session || !view.isAttachedToWindow) {
            callback(null)
            return
        }
        view.capturePixels().accept(
            { bitmap -> callback(bitmap.takeIf { view.session === session }) },
            { error ->
                Log.w(tag, "Could not capture page pixels", error)
                callback(null)
            },
        )
    }

    /** [reload] is false when called from a load request: the load that follows uses the new mode. */
    fun setDesktopMode(enabled: Boolean, reload: Boolean = true) {
        session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (enabled) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
        if (reload) session.reload()
    }

    /** The page as a PDF stream (Gecko 162 has it; checked with javap on the AAR). */
    fun saveAsPdf(): GeckoResult<java.io.InputStream> = session.saveAsPdf()

    fun isDesktopMode(): Boolean = session.settings.userAgentMode == GeckoSessionSettings.USER_AGENT_MODE_DESKTOP

    /** Returns the latest state delivered by Gecko's progress delegate. */
    fun saveState(): GeckoSession.SessionState? = sessionState

    fun restoreState(state: GeckoSession.SessionState) {
        if (!reportedLocation) restoring = true
        session.restoreState(state)
    }

    fun destroy() {
        clearFind()
        releaseSelectionDelegate()
        selectionSearchListener = null
        destroyed = true
        session.sessionPictureInPicture.setKeepActive(false)
        media.close()
        session.setMediaSessionDelegate(null)
        dismissPrompts()
        uploads.close()
        promptScope.cancel()
        attachedView?.get()?.let(::detachView)
        extensions.detachSession(session)
        if (session.isOpen) {
            session.close()
        }
    }

    private fun offerPrompt(
        raw: PromptDelegate.BasePrompt,
        createModel: ((PromptDelegate.BasePrompt, PagePromptResponse) -> PagePrompt)? = null,
        prepare: (suspend (PagePrompt) -> Boolean)? = null,
    ): GeckoResult<PromptDelegate.PromptResponse> {
        val response = PagePromptResponse(raw, uploads)
        if (destroyed) {
            response.dismiss()
            return response.result
        }
        val origin = contentUrl ?: currentUrl
        var delivered: PagePrompt? = null
        fun modelFor(prompt: PromptDelegate.BasePrompt) = createModel?.invoke(prompt, response) ?: toPagePrompt(prompt, origin, response)
        fun notifyListener(model: PagePrompt) {
            val previous = delivered
            delivered = model
            if (previous == null) promptListener?.onPrompt(model) ?: model.dismiss()
            else promptListener?.onPromptUpdated(previous, model) ?: model.dismiss()
        }
        fun deliver(model: PagePrompt) {
            if (prepare == null) {
                notifyListener(model)
            } else promptScope.launch {
                val allowed = try { prepare(model) } catch (_: Exception) { false }
                if (!model.active || response.completed || destroyed) return@launch
                if (!allowed) model.dismiss()
                else notifyListener(model)
            }
        }
        val model = modelFor(raw)
        pendingPrompts[response] = model
        response.onFinished = {
            pendingPrompts.remove(response)?.let { finished ->
                finished.active = false
                delivered?.let { promptListener?.onPromptDismissed(it) }
            }
        }
        raw.setDelegate(object : PromptDelegate.PromptInstanceDelegate {
            override fun onPromptDismiss(prompt: PromptDelegate.BasePrompt) {
                response.dismiss()
            }

            override fun onPromptUpdate(prompt: PromptDelegate.BasePrompt) {
                if (response.completed) return
                val previous = pendingPrompts[response] ?: return
                response.prompt.setDelegate(null)
                response.prompt = prompt
                val updated = runCatching { modelFor(prompt) }.getOrElse { response.dismiss(); return }
                previous.active = false
                pendingPrompts[response] = updated
                deliver(updated)
            }
        })
        deliver(model)
        return response.result
    }

    private fun dismissPrompts() {
        pendingPrompts.values.toList().forEach { it.dismiss() }
    }

    private fun isOnline(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isLocalFile(url: String): Boolean {
        val scheme = Uri.parse(url.trim()).scheme
        return scheme.equals("file", ignoreCase = true) || scheme.equals("content", ignoreCase = true)
    }

    interface ProgressListener {
        fun onProgress(progress: Float)
    }

    interface NavigationListener {
        fun onLocationChange(url: String)
        fun onTitleChange(title: String)
        fun onLoadRequest(request: LoadRequest): Boolean
        fun onPageStart(url: String)
        fun onPageStop(success: Boolean)
        fun onHistoryChange(canGoBack: Boolean, canGoForward: Boolean)
        /** The page failed to load (an error page is showing) or a later load cleared that state. */
        fun onLoadFailed(failed: Boolean) {}
        fun onSecurityChange(security: SiteSecurity) {}
        fun onTrackersBlocked(count: Int) {}
        fun onFirstContentfulPaint() {}
        fun onCrashChange(crashed: Boolean) {}
        fun onReaderChange(readerable: Boolean, active: Boolean) {}
        fun onReaderFailed() {}
    }

    interface ContentListener {
        fun onFullscreenChange(fullscreen: Boolean)
        fun onContextMenu(context: LinkContext) {}
        fun onPermissionBlocked(host: String, permission: SitePermission, page: Long) {}
        fun onAndroidPermissionsRequest(permissions: List<String>, result: (Boolean) -> Unit) { result(false) }
        fun onDownloadFailed() {}
    }

    interface DownloadListener {
        fun onDownloadRequest(request: WebResponse, fromNavigation: Boolean)
    }

    interface PromptListener {
        fun onPrompt(prompt: PagePrompt)
        /** Called after either a UI answer or page-side dismissal completes the request. */
        fun onPromptDismissed(prompt: PagePrompt)
        fun onPromptUpdated(previous: PagePrompt, updated: PagePrompt)
    }
}

private tailrec fun Context.selectionActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.selectionActivity()
    else -> null
}

private fun SecurityInformation.toSiteSecurity(): SiteSecurity {
    val issuerOrg = certificate?.issuerX500Principal?.name
        ?.split(',')
        ?.map { it.trim() }
        ?.firstOrNull { it.startsWith("O=") }
        ?.removePrefix("O=")
    return SiteSecurity(
        isSecure = isSecure,
        host = host,
        issuer = issuerOrg,
        mixedContent = mixedModeActive == SecurityInformation.CONTENT_LOADED ||
            mixedModePassive == SecurityInformation.CONTENT_LOADED,
        isException = isException,
    )
}

/** While a session is restoring, Gecko's interim about:blank (or a null location) is not the tab's page. */
internal fun isRestorePlaceholder(restoring: Boolean, url: String?): Boolean =
    restoring && (url == null || url == "about:blank")
