package app.zen.browser.gecko

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import app.zen.browser.ZenBrowserApp
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.NavigationDelegate.LoadRequest
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController.ClearFlags
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.io.IOException
import java.lang.ref.WeakReference

class ZenGeckoSession(
    context: Context,
    private val runtime: GeckoRuntime = (context.applicationContext as ZenBrowserApp).geckoRuntime,
    tabId: String,
    isIncognito: Boolean = false,
    userAgent: String? = null,
) : LifecycleObserver {

    private val tag = "ZenGeckoSession[$tabId]"

    val session = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isIncognito)
            .allowJavascript(true)
            .useTrackingProtection(true)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .apply { userAgent?.let { userAgentOverride(it) } }
            .build()
    )

    var progressListener: ProgressListener? = null
    var navigationListener: NavigationListener? = null
    var contentListener: ContentListener? = null
    var downloadListener: DownloadListener? = null
    var crashListener: CrashListener? = null

    private var currentUrl: String? = null
    private var currentTitle: String? = null
    private var failedUrl: String? = null
    private var loadAttemptFailed = false
    private var canGoBack = false
    private var canGoForward = false
    private var sessionState: GeckoSession.SessionState? = null
    private var attachedView: WeakReference<GeckoView>? = null

    init {
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                Log.d(tag, "onPageStart url=${url.take(80)}")
                // Showing our own error page is not a new navigation; keep the failed state.
                if (!url.startsWith(ERROR_PAGE_PREFIX)) loadAttemptFailed = false
                navigationListener?.onPageStart(url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                Log.d(tag, "onPageStop success=$success failed=$loadAttemptFailed")
                if (!loadAttemptFailed) navigationListener?.onLoadFailed(false)
                navigationListener?.onPageStop(success)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                progressListener?.onProgress(progress.toFloat())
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
                Log.d(tag, "onLocationChange url=${url?.take(80)}")
                // Our error page is a data: URI; keep reporting the URL that failed so the address bar stays meaningful.
                val isErrorPage = url != null && url.startsWith(ERROR_PAGE_PREFIX)
                val shown = if (isErrorPage) failedUrl ?: url else url
                currentUrl = shown
                shown?.let { navigationListener?.onLocationChange(it) }
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                val failure = when (error.category) {
                    WebRequestError.ERROR_CATEGORY_NETWORK, WebRequestError.ERROR_CATEGORY_PROXY -> LoadFailure.NETWORK
                    WebRequestError.ERROR_CATEGORY_SECURITY -> LoadFailure.SECURITY
                    WebRequestError.ERROR_CATEGORY_URI -> LoadFailure.ADDRESS
                    else -> LoadFailure.GENERIC
                }
                Log.w(tag, "onLoadError uri=$uri category=${error.category} code=${error.code} -> $failure")
                failedUrl = uri
                loadAttemptFailed = true
                navigationListener?.onLoadFailed(true)
                return GeckoResult.fromValue(errorPageDataUri(uri, failure))
            }

            override fun onLoadRequest(session: GeckoSession, request: LoadRequest): GeckoResult<AllowOrDeny>? {
                Log.d(tag, "onLoadRequest uri=${request.uri} target=${request.target} redirect=${request.isRedirect}")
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
                Log.d(tag, "onCanGoBack $canGoBack")
                this@ZenGeckoSession.canGoBack = canGoBack
                navigationListener?.onHistoryChange(canGoBack, canGoForward)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                Log.d(tag, "onCanGoForward $canGoForward")
                this@ZenGeckoSession.canGoForward = canGoForward
                navigationListener?.onHistoryChange(canGoBack, canGoForward)
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                currentTitle = title
                title?.let { navigationListener?.onTitleChange(it) }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                contentListener?.onFullscreenChange(fullScreen)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val listener = downloadListener
                if (listener != null) {
                    listener.onDownloadRequest(response)
                } else {
                    try {
                        response.body?.close()
                    } catch (error: IOException) {
                        Log.w(tag, "Could not close unused response", error)
                    }
                }
            }

            override fun onCrash(session: GeckoSession) {
                Log.w(tag, "onCrash")
                crashListener?.onCrash()
            }

            override fun onKill(session: GeckoSession) {
                Log.w(tag, "onKill (content process killed)")
                crashListener?.onCrash()
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: ContentPermission,
            ): GeckoResult<Int>? {
                contentListener?.onPermissionRequest(perm)
                return super.onContentPermissionRequest(session, perm)
            }
        }

        session.open(runtime)
    }

    fun loadUrl(url: String) {
        if (!isLocalFile(url)) {
            // Gecko reports page start only once the request is under way; on a cold start that is seconds away.
            // Announce the load now so the UI can show activity (and Stop) straight away. onPageStop ends it.
            navigationListener?.onPageStart(url)
            session.loadUri(url)
        }
    }

    fun loadUri(uri: Uri) = loadUrl(uri.toString())

    fun goBack() {
        Log.d(tag, "goBack() canGoBack=$canGoBack", Throwable("goBack caller"))
        session.goBack()
    }

    fun goForward() {
        Log.d(tag, "goForward() canGoForward=$canGoForward")
        session.goForward()
    }
    fun reload() = session.reload()
    fun stop() = session.stop()

    fun canGoBack(): Boolean = canGoBack
    fun canGoForward(): Boolean = canGoForward
    fun getTitle(): String? = currentTitle
    fun getUrl(): String? = currentUrl

    fun attachView(view: GeckoView) {
        val previousView = attachedView?.get()
        if (previousView === view && view.session === session) return
        previousView?.let(::detachView)
        view.setSession(session)
        attachedView = WeakReference(view)
    }

    fun detachView(view: GeckoView) {
        if (view.session === session) {
            view.releaseSession()
        }
        if (attachedView?.get() === view) {
            attachedView = null
        }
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

    fun setDesktopMode(enabled: Boolean) {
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
    }

    fun isDesktopMode(): Boolean = session.settings.userAgentMode == GeckoSessionSettings.USER_AGENT_MODE_DESKTOP

    fun setTrackingProtection(enabled: Boolean) {
        session.settings.useTrackingProtection = enabled
    }

    fun clearHistory() = session.purgeHistory()
    fun clearCache(): GeckoResult<Void> = runtime.storageController.clearData(ClearFlags.ALL_CACHES)
    fun clearCookies(): GeckoResult<Void> = runtime.storageController.clearData(ClearFlags.COOKIES)

    /** Clears this session's history and the runtime's cache and cookies. */
    fun clearAllData(): GeckoResult<Void> {
        clearHistory()
        return runtime.storageController.clearData(ClearFlags.ALL_CACHES or ClearFlags.COOKIES)
    }

    fun installExtension(location: String): GeckoResult<WebExtension> {
        val controller = runtime.webExtensionController
        if (controller.promptDelegate == null) {
            return GeckoResult.fromException(IllegalStateException("Extension installation requires a consent prompt"))
        }
        return controller.install(location)
    }

    fun uninstallExtension(extension: WebExtension): GeckoResult<Void> = runtime.webExtensionController.uninstall(extension)

    fun getInstalledExtensions(): GeckoResult<List<WebExtension>> = runtime.webExtensionController.list()

    fun setExtensionEnabled(extension: WebExtension, enabled: Boolean): GeckoResult<WebExtension> {
        val controller = runtime.webExtensionController
        val source = WebExtensionController.EnableSource.USER
        return if (enabled) controller.enable(extension, source) else controller.disable(extension, source)
    }

    /** Returns the latest state delivered by Gecko's progress delegate. */
    fun saveState(): GeckoSession.SessionState? = sessionState

    fun restoreState(state: GeckoSession.SessionState) = session.restoreState(state)

    fun destroy() {
        attachedView?.get()?.let(::detachView)
        if (session.isOpen) {
            session.close()
        }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun onDestroy() = destroy()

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
    }

    interface ContentListener {
        fun onFullscreenChange(fullscreen: Boolean)
        fun onPermissionRequest(request: ContentPermission)
    }

    interface DownloadListener {
        fun onDownloadRequest(request: WebResponse)
    }

    interface CrashListener {
        fun onCrash()
    }

    companion object {
        fun create(
            context: Context,
            tabId: String,
            isIncognito: Boolean = false,
            userAgent: String? = null,
        ): ZenGeckoSession = ZenGeckoSession(
            context = context,
            tabId = tabId,
            isIncognito = isIncognito,
            userAgent = userAgent,
        )
    }
}
