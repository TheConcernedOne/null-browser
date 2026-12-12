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
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP)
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
    private var canGoBack = false
    private var canGoForward = false
    private var sessionState: GeckoSession.SessionState? = null
    private var attachedView: WeakReference<GeckoView>? = null

    init {
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                navigationListener?.onPageStart(url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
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
                currentUrl = url
                url?.let { navigationListener?.onLocationChange(it) }
            }

            override fun onLoadRequest(session: GeckoSession, request: LoadRequest): GeckoResult<AllowOrDeny>? {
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
            session.loadUri(url)
        }
    }

    fun loadUri(uri: Uri) = loadUrl(uri.toString())

    fun goBack() = session.goBack()
    fun goForward() = session.goForward()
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
