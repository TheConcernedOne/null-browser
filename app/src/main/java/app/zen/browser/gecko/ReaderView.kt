/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.util.Log
import app.zen.browser.prefs.ReaderOptions
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/** Installs the packaged reader once and binds tabs opened before or after installation completes. */
internal class ReaderView {
    private var extension: WebExtension? = null
    private val sessions = mutableMapOf<GeckoSession, ReaderSession>()
    private var options = ReaderOptions()

    /** The Mods reading choices; sent to every open reader and to each one that connects later. */
    fun options(value: ReaderOptions) {
        options = value
        sessions.values.forEach { it.setOptions(value) }
    }

    fun start(runtime: GeckoRuntime) {
        val controller = runtime.webExtensionController
        controller.ensureBuiltIn("resource://android/assets/extensions/reader/", READER_EXTENSION_ID).accept(
            { installed ->
                if (installed == null) {
                    Log.w("ZenReader", "Reader installation returned no extension")
                } else controller.setAllowedInPrivateBrowsing(installed, true).accept(
                    { allowed ->
                        if (allowed == null) Log.w("ZenReader", "Reader private access returned no extension")
                        else {
                            extension = allowed
                            sessions.forEach { (session, reader) -> bind(session, reader, allowed) }
                        }
                    },
                    { Log.w("ZenReader", "Could not allow reader in private browsing", it) },
                )
            },
            { Log.w("ZenReader", "Could not install built-in reader", it) },
        )
    }

    fun attach(session: GeckoSession, reader: ReaderSession) {
        sessions[session] = reader
        reader.setOptions(options)
        extension?.let { bind(session, reader, it) }
    }

    private fun bind(session: GeckoSession, reader: ReaderSession, extension: WebExtension) {
        session.webExtensionController.setMessageDelegate(extension, reader, READER_NATIVE_APP)
    }

    fun detach(session: GeckoSession) {
        sessions.remove(session)?.pageStarted()
        extension?.let { session.webExtensionController.setMessageDelegate(it, null, READER_NATIVE_APP) }
    }
}

/** Native ports are scoped to the tab and top-level document, including private tabs. */
internal class ReaderSession(
    private val session: GeckoSession,
    private val changed: (ReaderState) -> Unit,
    private val failed: () -> Unit,
) : WebExtension.MessageDelegate, WebExtension.PortDelegate {
    var state = ReaderState()
        private set
    private var port: WebExtension.Port? = null
    private var options = ReaderOptions()

    /** Only the fixed pref strings of [ReaderOptions] are sent, never CSS or free text. */
    fun setOptions(value: ReaderOptions) {
        options = value
        postOptions()
    }

    private fun postOptions() {
        val connection = port ?: return
        try {
            connection.postMessage(JSONObject().put("type", "options").put("font", options.font.pref)
                .put("spacing", options.spacing.pref).put("width", options.width.pref))
        } catch (_: Exception) {
            // A closing port is replaced by the next connect, which sends the options again.
        }
    }

    private fun update(value: ReaderState) {
        state = value
        changed(value)
    }

    fun pageStarted() {
        val previous = port
        port = null
        previous?.disconnect()
        update(ReaderState())
    }

    override fun onConnect(port: WebExtension.Port) {
        val sender = port.sender
        if (sender.session !== session || !sender.isTopLevel() || sender.webExtension.id != READER_EXTENSION_ID ||
            sender.environmentType != WebExtension.MessageSender.ENV_TYPE_CONTENT_SCRIPT || !isHttpPage(sender.url)) {
            port.disconnect()
            return
        }
        pageStarted()
        this.port = port
        port.setDelegate(this)
        postOptions()
    }

    override fun onPortMessage(message: Any, port: WebExtension.Port) {
        if (this.port !== port) return
        val json = message as? JSONObject ?: return
        val type = json.optString("type")
        update(state.message(type, json.optBoolean("value")))
        if (type == "failed") failed()
    }

    override fun onDisconnect(port: WebExtension.Port) {
        if (this.port !== port) return
        this.port = null
        update(ReaderState())
    }

    fun toggle() {
        val command = state.command() ?: return
        val connection = port ?: return
        try {
            connection.postMessage(JSONObject().put("type", command))
        } catch (_: Exception) {
            pageStarted()
            failed()
        }
    }
}
