/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.TranslationsController.SessionTranslation

enum class TranslationPhase(val label: String) {
    CHECKING("Checking language download…"),
    DOWNLOADING("Downloading language…"),
    TRANSLATING("Translating page…"),
    RESTORING("Restoring original…"),
}

data class PageTranslationState(
    val page: Long = 0,
    val detectedLanguage: String? = null,
    val translated: Boolean = false,
    val phase: TranslationPhase? = null,
    val downloadBytes: Long? = null,
    val error: String? = null,
    val offer: Boolean = false,
)

/** One document's translation state; navigation cancels pending work and invalidates late results. */
class PageTranslations(
    private val session: GeckoSession,
    private val translations: Translations,
    private val scope: CoroutineScope,
    private val url: () -> String?,
    private val privateMode: Boolean,
) : SessionTranslation.Delegate {
    private val _state = MutableStateFlow(PageTranslationState())
    val state = _state.asStateFlow()
    private var operation: Job? = null

    fun pageStarted() {
        operation?.cancel()
        _state.value = PageTranslationState(page = _state.value.page + 1)
    }

    override fun onOfferTranslate(session: GeckoSession) {
        // Gecko also suppresses repeated site offers. Keep a process-local guard across tabs and reloads.
        if (translations.claimOffer(url(), privateMode)) _state.update { it.copy(offer = true) }
    }

    override fun onExpectedTranslate(session: GeckoSession) {
        // GeckoView 162 calls this for any supported detected language, even before a request.
        // It is an eligibility notification; only translate() starts progress.
    }

    override fun onTranslationStateChange(session: GeckoSession, state: SessionTranslation.TranslationState?) {
        if (state == null) return
        _state.update { old ->
            val translated = state.hasVisibleChange == true
            val error = state.error?.let { "Couldn't translate this page ($it). Try again." }
            old.copy(
                detectedLanguage = state.detectedLanguages?.docLangTag ?: old.detectedLanguage,
                translated = translated,
                phase = when {
                    error != null || translated -> null
                    state.isEngineReady == true && old.phase != null -> TranslationPhase.TRANSLATING
                    else -> old.phase
                },
                error = error,
                offer = old.offer && !translated && state.requestedTranslationPair == null,
            )
        }
    }

    fun dismissOffer() { _state.update { it.copy(offer = false) } }

    suspend fun downloadSize(from: String, to: String): Long = translations.downloadPlan(from, to).bytes

    fun translate(from: String, to: String) {
        if (!translations.supported.value || _state.value.phase != null || sameTranslationLanguage(from, to)) return
        val page = _state.value.page
        _state.update { it.copy(phase = TranslationPhase.CHECKING, error = null, offer = false, downloadBytes = null) }
        operation = scope.launch {
            try {
                withTimeout(300_000) {
                    val controller = session.sessionTranslation ?: error("Session translation unavailable")
                    val plan = translations.downloadPlan(from, to)
                    if (_state.value.page != page) return@withTimeout
                    _state.update { it.copy(downloadBytes = plan.bytes,
                        phase = if (plan.bytes > 0) TranslationPhase.DOWNLOADING else TranslationPhase.TRANSLATING) }
                    plan.models.forEach { translations.downloadModel(it.code) }
                    controller.translate(from, to,
                        SessionTranslation.TranslationOptions.Builder().downloadModel(true).build()).awaitTranslation()
                    // translate() acknowledges the request before the model and visible page are ready.
                    state.first { it.page != page || it.translated || it.error != null }
                }
            } catch (cancelled: CancellationException) {
                if (cancelled is kotlinx.coroutines.TimeoutCancellationException && _state.value.page == page) {
                    _state.update { it.copy(phase = null, error = "Translation timed out. Check your connection and try again.") }
                } else throw cancelled
            } catch (_: Exception) {
                if (_state.value.page == page) _state.update {
                    it.copy(phase = null, error = "Couldn't download the language or translate this page. Check your connection and try again.")
                }
            }
        }
    }

    fun restoreOriginal() {
        if (_state.value.phase != null) return
        val page = _state.value.page
        _state.update { it.copy(phase = TranslationPhase.RESTORING, error = null, offer = false) }
        operation = scope.launch {
            try {
                withTimeout(30_000) {
                    val controller = session.sessionTranslation ?: error("Session translation unavailable")
                    controller.restoreOriginalPage().awaitTranslation()
                }
                if (_state.value.page == page) _state.update { it.copy(phase = null, translated = false) }
            } catch (cancelled: CancellationException) {
                if (cancelled is kotlinx.coroutines.TimeoutCancellationException && _state.value.page == page) {
                    _state.update { it.copy(phase = null, error = "Restoring the original page timed out. Try again.") }
                } else throw cancelled
            } catch (_: Exception) {
                if (_state.value.page == page) _state.update { it.copy(phase = null, error = "Couldn't restore the original page. Try again.") }
            }
        }
    }
}
