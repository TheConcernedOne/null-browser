/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.TranslationsController.Language
import org.mozilla.geckoview.TranslationsController.RuntimeTranslation
import java.net.URI
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class TranslationModel(val code: String, val name: String, val bytes: Long, val downloaded: Boolean)
data class TranslationDownloadPlan(val models: List<TranslationModel>, val bytes: Long)

/** Process-wide capability check and Gecko's on-device language model store. No page content leaves Gecko. */
class Translations {
    private val _supported = MutableStateFlow(false)
    val supported = _supported.asStateFlow()
    private var started = false
    private val offeredSites = mutableSetOf<Pair<Boolean, String>>()

    /** Called only after the runtime exists. Hide translation UI until the hardware check succeeds. */
    fun start() {
        if (started) return
        started = true
        RuntimeTranslation.isTranslationsEngineSupported().accept(
            { supported ->
                _supported.value = supported == true
                if (supported != true) Log.i("ZenTranslations", "On-device translations engine is unsupported")
            },
            { Log.w("ZenTranslations", "Could not check on-device translations support", it) },
        )
    }

    suspend fun languages(): TranslationLanguages {
        val result = RuntimeTranslation.listSupportedLanguages().awaitTranslation()
            ?: error("No translation languages returned")
        return TranslationLanguages(
            result.fromLanguages.orEmpty().mapNotNull { it.toTranslationLanguage() },
            result.toLanguages.orEmpty().mapNotNull { it.toTranslationLanguage() },
        )
    }

    private suspend fun allModels(): List<TranslationModel> = RuntimeTranslation.listModelDownloadStates().awaitTranslation()
        .orEmpty().mapNotNull { rawModel ->
            val model = rawModel ?: return@mapNotNull null
            val language = model.language.toTranslationLanguage() ?: return@mapNotNull null
            TranslationModel(language.code, language.name, model.size, model.isDownloaded == true)
        }

    suspend fun models(): List<TranslationModel> = allModels().filter { it.downloaded }

    suspend fun downloadPlan(from: String, to: String): TranslationDownloadPlan {
        // Gecko's downloaded-language API requires complete packages, including the reverse direction.
        val models = allModels().filter { !it.downloaded && (it.code == from || it.code == to) }
        val pairBytes = RuntimeTranslation.checkPairDownloadSize(from, to).awaitTranslation() ?: 0
        return TranslationDownloadPlan(models, maxOf(models.sumOf { it.bytes }, pairBytes))
    }

    suspend fun downloadModel(code: String) = manageModel(code, RuntimeTranslation.DOWNLOAD)
    suspend fun deleteModel(code: String) = manageModel(code, RuntimeTranslation.DELETE)

    private suspend fun manageModel(code: String, operation: String) {
        RuntimeTranslation.manageLanguageModel(
            RuntimeTranslation.ModelManagementOptions.Builder()
                .languageToManage(code)
                .operation(operation)
                .operationLevel(RuntimeTranslation.LANGUAGE)
                .build(),
        ).awaitTranslation()
    }

    fun claimOffer(url: String?, privateMode: Boolean): Boolean {
        val host = runCatching { URI(url.orEmpty()).host?.lowercase() }.getOrNull() ?: return false
        return offeredSites.add(privateMode to host)
    }
}

private fun Language?.toTranslationLanguage(): TranslationLanguage? {
    val language = this ?: return null
    return TranslationLanguage(language.code, language.localizedDisplayName ?: language.code)
}

internal suspend fun <T> GeckoResult<T>.awaitTranslation(): T? = suspendCancellableCoroutine { continuation ->
    accept(
        { if (continuation.isActive) continuation.resume(it) },
        { if (continuation.isActive) continuation.resumeWithException(it ?: IllegalStateException("Translation operation failed")) },
    )
}
