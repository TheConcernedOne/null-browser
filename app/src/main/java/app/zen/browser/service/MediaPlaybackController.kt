/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.asFlow
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** A tab owns its Gecko transport; the service owns the single Android transport and notification. */
interface MediaPlaybackTarget {
    val mediaState: MediaPlaybackState
    fun command(command: MediaCommand, positionSeconds: Double = 0.0)
    fun refreshMediaActivity()
}

/** Application lifetime, main-thread only. No Activity or View references are retained here. */
class MediaPlaybackController(private val context: Context, prefs: PreferencesRepository) {
    private val targets = linkedMapOf<String, MediaPlaybackTarget>()
    private val _states = MutableStateFlow<Map<String, MediaPlaybackState>>(emptyMap())
    val states = _states.asStateFlow()
    private val _current = MutableStateFlow<MediaPlaybackState?>(null)
    val current = _current.asStateFlow()
    private val _background = MutableStateFlow(false)
    val background = _background.asStateFlow()
    var backgroundPlaybackEnabled = runBlocking { prefs.get(PrefKeys.PLAY_MEDIA_IN_BACKGROUND, true) }
        private set
    private var lockedTabs = emptySet<String>()
    private var serviceStarting = false
    private var serviceAttached = false

    init {
        MainScope().launch {
            prefs.observe(PrefKeys.PLAY_MEDIA_IN_BACKGROUND, true).asFlow().collect { enabled ->
                backgroundPlaybackEnabled = enabled
                targets.values.toList().forEach { it.refreshMediaActivity() }
            }
        }
    }

    fun register(target: MediaPlaybackTarget) { targets[target.mediaState.tabId] = target }

    fun update(target: MediaPlaybackTarget, prefer: Boolean = false) {
        val id = target.mediaState.tabId
        if (targets[id] !== target) return
        if (prefer) { targets.remove(id); targets[id] = target }
        publish()
    }

    fun remove(target: MediaPlaybackTarget) {
        if (targets[target.mediaState.tabId] === target) targets.remove(target.mediaState.tabId)
        publish()
    }

    /** Tabs of a lock, open or not: the notification, media session and picture-in-picture learn as little as of a private tab. */
    fun setLockedTabs(tabIds: Set<String>) {
        if (lockedTabs == tabIds) return
        lockedTabs = tabIds
        publish()
    }

    private fun publish() {
        val active = targets.values.map { it.mediaState }.filter { it.active }
            .map { if (it.tabId in lockedTabs) withoutMetadata(it) else it }
        _states.value = active.associateBy { it.tabId }
        _current.value = mediaNotificationOwner(active, _current.value?.tabId)
        if (_current.value?.playing == true && !serviceAttached && !serviceStarting) {
            serviceStarting = true
            try {
                context.startForegroundService(Intent(context, MediaPlaybackService::class.java))
            } catch (error: IllegalStateException) {
                serviceStarting = false
                Log.w("ZenMedia", "Android did not allow the media service to start", error)
            } catch (error: SecurityException) {
                serviceStarting = false
                Log.w("ZenMedia", "Android denied the media service", error)
            }
        }
    }

    fun command(tabId: String, command: MediaCommand, positionSeconds: Double = 0.0) {
        targets[tabId]?.takeIf { it.mediaState.active }?.command(command, positionSeconds)
    }

    fun setAppInBackground(background: Boolean) { _background.value = background }

    fun serviceCreated() { serviceStarting = false; serviceAttached = true }

    fun serviceStopping() { serviceAttached = false }

    fun serviceDestroyed(pausePlayback: Boolean) {
        serviceStarting = false
        serviceAttached = false
        // A killed/dismissed service must not leave unprotected audio playing without system controls.
        if (pausePlayback) targets.values.toList().filter { it.mediaState.playing }.forEach { it.command(MediaCommand.PAUSE) }
    }
}
