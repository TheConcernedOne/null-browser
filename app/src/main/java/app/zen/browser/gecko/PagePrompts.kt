/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.IsoFields
import java.util.Locale
import java.util.UUID

/** UI data and one-shot answers. No Activity, Compose state or credentials are persisted. */
sealed class PagePrompt private constructor(val host: String, internal val response: PagePromptResponse) {
    val id: String get() = response.id
    internal var active = true

    fun dismiss() { if (active) response.dismiss() }
    protected fun answer(action: (PromptDelegate.BasePrompt) -> PromptDelegate.PromptResponse) {
        if (active) response.finish(action)
    }

    class Alert internal constructor(host: String, val message: String, response: PagePromptResponse) : PagePrompt(host, response) {
        // AlertPrompt has no public confirm overload in GeckoView 162; dismiss acknowledges OK too.
        fun confirm() = dismiss()
    }
    class Confirm internal constructor(host: String, val message: String, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm() = answer { (it as PromptDelegate.ButtonPrompt).confirm(PromptDelegate.ButtonPrompt.Type.POSITIVE) }
    }
    class Text internal constructor(host: String, val message: String, val defaultValue: String, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm(value: String) = answer { (it as PromptDelegate.TextPrompt).confirm(value) }
    }
    class Auth internal constructor(host: String, val message: String, val username: String, val password: String, val passwordOnly: Boolean, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm(username: String, password: String) = answer {
            val auth = it as PromptDelegate.AuthPrompt
            if (passwordOnly) auth.confirm(password) else auth.confirm(username, password)
        }
    }
    class Choice internal constructor(host: String, val title: String, val message: String, val multiple: Boolean, val choices: List<DisplayChoice>, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm(ids: Set<String>) = answer {
            // Preserve selected disabled options in a multiple select; the UI cannot toggle them.
            val selected = choices.filter { row -> row.kind == ChoiceKind.OPTION && row.id in ids }
            val choice = it as PromptDelegate.ChoicePrompt
            if (multiple) choice.confirm(selected.map { row -> row.id }.toTypedArray())
            else choice.confirm(selected.first().id)
        }
    }
    class DateTime internal constructor(host: String, val type: HtmlDateTimeType, val defaultValue: String, val minValue: String, val maxValue: String, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm(value: String) = answer {
            (it as PromptDelegate.DateTimePrompt).confirm(clampHtmlDateTime(type, value, minValue, maxValue))
        }
    }
    class Colour internal constructor(host: String, val defaultValue: String, val swatches: List<String>, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm(value: String) {
            val colour = parseHtmlColour(value) ?: return
            answer { (it as PromptDelegate.ColorPrompt).confirm(formatHtmlColour(colour)) }
        }
    }
    class File internal constructor(host: String, val multiple: Boolean, val mimeTypes: List<String>, response: PagePromptResponse) : PagePrompt(host, response) {
        /**
         * Gecko can't read the content:// URIs the system picker returns ("Unrecognized path"), so, like Firefox,
         * copy the picked files into the app cache off the main thread and hand Gecko file:// URIs.
         */
        fun confirm(context: Context, uris: List<Uri>) {
            if (uris.isEmpty()) return dismiss()
            val app = context.applicationContext
            val picked = if (multiple) uris else uris.take(1)
            val folder = java.io.File(uploadRoot(app), UUID.randomUUID().toString())
            Thread {
                val files = copyForUpload(app, picked, folder)
                Handler(Looper.getMainLooper()).post {
                    var handed = false
                    if (files.isEmpty()) dismiss()
                    // Does nothing if the page, its tab or a crash ended the prompt meanwhile.
                    else answer { prompt -> (prompt as PromptDelegate.FilePrompt).confirm(app, files.toTypedArray()).also { handed = true } }
                    response.uploads.settle(folder, handed)
                }
            }.start()
        }
    }
    class BeforeUnload internal constructor(host: String, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm() = answer { (it as PromptDelegate.BeforeUnloadPrompt).confirm(AllowOrDeny.ALLOW) }
    }
    class Repost internal constructor(host: String, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm() = answer { (it as PromptDelegate.RepostConfirmPrompt).confirm(AllowOrDeny.ALLOW) }
    }
    class Share internal constructor(host: String, val title: String, val text: String, val uri: String, response: PagePromptResponse) : PagePrompt(host, response) {
        fun confirm() = answer { (it as PromptDelegate.SharePrompt).confirm(PromptDelegate.SharePrompt.Result.SUCCESS) }
        fun abort() = answer { (it as PromptDelegate.SharePrompt).confirm(PromptDelegate.SharePrompt.Result.ABORT) }
    }
    class LoginSave internal constructor(
        host: String, val options: List<Autocomplete.LoginSaveOption>,
        private val approve: (Autocomplete.LoginEntry) -> Unit,
        private val rememberException: suspend (String) -> Unit,
        response: PagePromptResponse,
    ) : PagePrompt(host, response) {
        var updating: Boolean = false
            internal set
        val origin: String get() = options.first().value.origin

        fun save(index: Int) = answer {
            val option = options[index]
            approve(option.value)
            (it as PromptDelegate.AutocompleteRequest<*>).confirm(option)
        }

        suspend fun never() {
            if (!active) return
            rememberException(origin)
            dismiss()
        }
    }
    class LoginSelect internal constructor(
        host: String, val options: List<Autocomplete.LoginSelectOption>, response: PagePromptResponse,
    ) : PagePrompt(host, response) {
        fun select(index: Int) = answer { (it as PromptDelegate.AutocompleteRequest<*>).confirm(options[index]) }
    }

    /**
     * Gecko offered a generated password for a new-password field (hint GENERATED). The text comes from the caller. The
     * login is saved first and only then handed to Gecko, so a failed save fills nothing; the approval is given just
     * before that, so Gecko's own save callback for the same entry is accepted (it is then an update of the same row).
     */
    class GeneratedPassword internal constructor(
        host: String, private val offered: Autocomplete.LoginSelectOption,
        private val approve: (Autocomplete.LoginEntry) -> Unit,
        private val save: suspend (Autocomplete.LoginEntry) -> Boolean,
        response: PagePromptResponse,
    ) : PagePrompt(host, response) {
        val origin: String get() = offered.value.origin

        /** False when it could not be saved (nothing was filled and the prompt stays open). */
        suspend fun use(password: String): Boolean {
            if (!active) return false
            val entry = withPassword(offered.value, password)
            if (!save(entry)) return false
            answer {
                approve(entry)
                (it as PromptDelegate.AutocompleteRequest<*>).confirm(Autocomplete.LoginSelectOption(entry, Autocomplete.SelectOption.Hint.GENERATED))
            }
            return true
        }
    }
}

/** What a login choice from Gecko turns into. */
internal sealed interface LoginSelectPlan {
    data object None : LoginSelectPlan
    /** Saved logins to pick from (indices into the offered options). */
    data class Saved(val indices: List<Int>) : LoginSelectPlan
    data class Generate(val index: Int) : LoginSelectPlan
}

/**
 * Saved logins always win: a field that has one is never offered a generated password. A generated one is offered only
 * when [offerGenerated] (not a private or locked tab, saving allowed).
 */
internal fun planLoginSelect(hints: List<Int>, offerGenerated: Boolean): LoginSelectPlan {
    val generated = hints.indices.filter { hints[it] and Autocomplete.SelectOption.Hint.GENERATED != 0 }
    val saved = hints.indices - generated.toSet()
    return when {
        saved.isNotEmpty() -> LoginSelectPlan.Saved(saved)
        generated.isNotEmpty() && offerGenerated -> LoginSelectPlan.Generate(generated.first())
        else -> LoginSelectPlan.None
    }
}

/** A new entry for the same site and form; no guid, so it is a new login. */
internal fun withPassword(entry: Autocomplete.LoginEntry, password: String): Autocomplete.LoginEntry =
    Autocomplete.LoginEntry.Builder()
        .origin(entry.origin).formActionOrigin(entry.formActionOrigin).httpRealm(entry.httpRealm)
        .username(entry.username).password(password).build()

/** All callers run on Main. Mark before calling Gecko, which can synchronously trigger other callbacks. */
internal class PromptOnce {
    var completed = false
        private set
    fun run(action: () -> Unit) {
        if (completed) return
        completed = true
        action()
    }
}

internal class PagePromptResponse(var prompt: PromptDelegate.BasePrompt, val uploads: UploadCopies = UploadCopies()) {
    val id: String = UUID.randomUUID().toString()
    val result = GeckoResult<PromptDelegate.PromptResponse>()
    private val once = PromptOnce()
    val completed: Boolean get() = once.completed
    var onFinished: () -> Unit = {}

    fun dismiss() = finish {
        when (it) {
            is PromptDelegate.BeforeUnloadPrompt -> it.confirm(AllowOrDeny.DENY)
            is PromptDelegate.RepostConfirmPrompt -> it.confirm(AllowOrDeny.DENY)
            is PromptDelegate.SharePrompt -> it.confirm(PromptDelegate.SharePrompt.Result.ABORT)
            else -> it.dismiss()
        }
    }

    fun finish(action: (PromptDelegate.BasePrompt) -> PromptDelegate.PromptResponse) = once.run {
        try {
            val answer = try {
                action(prompt)
            } catch (error: Exception) {
                // A provider may revoke a file URI between picking it and Gecko reading its metadata.
                if (!prompt.isComplete) prompt.dismiss() else throw error
            }
            result.complete(answer)
        } catch (error: Exception) {
            result.completeExceptionally(error)
        } finally {
            prompt.setDelegate(null)
            onFinished()
        }
    }
}

/** Copies picked files to [folder]/<number>/<name>: two of them can have the same name. */
private fun copyForUpload(context: Context, uris: List<Uri>, folder: java.io.File): List<Uri> = uris.mapIndexedNotNull { index, uri ->
    runCatching {
        val name = uploadFileName(context, uri)
        val dir = java.io.File(folder, "$index").apply { mkdirs() }
        val target = java.io.File(dir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { input.copyTo(it) }
        } ?: return@runCatching null
        Uri.fromFile(target)
    }.getOrNull()
}

private fun uploadFileName(context: Context, uri: Uri): String {
    val display = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    return sanitizeUploadName(display ?: uri.lastPathSegment)
}

/** Keeps the page-visible file name, minus path separators and control characters. */
internal fun sanitizeUploadName(name: String?): String =
    name.orEmpty().substringAfterLast('/').replace(Regex("[\\\\:*?\"<>|\\p{Cntrl}]"), "_").trim().trimStart('.')
        .take(120).ifEmpty { "upload" }

internal fun toPagePrompt(raw: PromptDelegate.BasePrompt, url: String?, response: PagePromptResponse): PagePrompt {
    val host = pagePromptHost(url)
    return when (raw) {
        is PromptDelegate.AlertPrompt -> PagePrompt.Alert(host, raw.message.orEmpty(), response)
        is PromptDelegate.ButtonPrompt -> PagePrompt.Confirm(host, raw.message.orEmpty(), response)
        is PromptDelegate.TextPrompt -> PagePrompt.Text(host, raw.message.orEmpty(), raw.defaultValue.orEmpty(), response)
        is PromptDelegate.AuthPrompt -> PagePrompt.Auth(
            pagePromptHost(raw.authOptions.uri ?: url), raw.message.orEmpty(), raw.authOptions.username.orEmpty(), raw.authOptions.password.orEmpty(),
            raw.authOptions.flags and PromptDelegate.AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD != 0, response,
        )
        is PromptDelegate.ChoicePrompt -> PagePrompt.Choice(host, raw.title.orEmpty(), raw.message.orEmpty(), raw.type == PromptDelegate.ChoicePrompt.Type.MULTIPLE, flattenChoices(raw.choices), response)
        is PromptDelegate.DateTimePrompt -> PagePrompt.DateTime(host, when (raw.type) {
            PromptDelegate.DateTimePrompt.Type.TIME -> HtmlDateTimeType.TIME
            PromptDelegate.DateTimePrompt.Type.DATETIME_LOCAL -> HtmlDateTimeType.DATETIME_LOCAL
            PromptDelegate.DateTimePrompt.Type.MONTH -> HtmlDateTimeType.MONTH
            PromptDelegate.DateTimePrompt.Type.WEEK -> HtmlDateTimeType.WEEK
            else -> HtmlDateTimeType.DATE
        }, raw.defaultValue.orEmpty(), raw.minValue.orEmpty(), raw.maxValue.orEmpty(), response)
        is PromptDelegate.ColorPrompt -> PagePrompt.Colour(host, raw.defaultValue.orEmpty(), raw.predefinedValues?.toList().orEmpty(), response)
        is PromptDelegate.FilePrompt -> PagePrompt.File(host, raw.type == PromptDelegate.FilePrompt.Type.MULTIPLE, raw.mimeTypes?.filter { it.isNotBlank() }.orEmpty().ifEmpty { listOf("*/*") }, response)
        is PromptDelegate.BeforeUnloadPrompt -> PagePrompt.BeforeUnload(host, response)
        is PromptDelegate.RepostConfirmPrompt -> PagePrompt.Repost(host, response)
        is PromptDelegate.SharePrompt -> PagePrompt.Share(host, raw.title.orEmpty(), raw.text.orEmpty(), raw.uri.orEmpty(), response)
        else -> error("Unsupported page prompt")
    }
}

enum class ChoiceKind { OPTION, GROUP, SEPARATOR }
data class PromptChoice(val id: String, val label: String, val disabled: Boolean = false, val selected: Boolean = false, val separator: Boolean = false, val items: List<PromptChoice>? = null)
data class DisplayChoice(val id: String, val label: String, val kind: ChoiceKind, val depth: Int, val disabled: Boolean, val selected: Boolean)

fun flattenChoices(choices: Array<out PromptDelegate.ChoicePrompt.Choice>): List<DisplayChoice> {
    fun convert(choice: PromptDelegate.ChoicePrompt.Choice): PromptChoice = PromptChoice(
        choice.id.orEmpty(), choice.label.orEmpty(), choice.disabled, choice.selected, choice.separator, choice.items?.map(::convert),
    )
    return flattenChoices(choices.map(::convert))
}

fun flattenChoices(choices: List<PromptChoice>): List<DisplayChoice> = buildList {
    fun visit(items: List<PromptChoice>, depth: Int, parentDisabled: Boolean) {
        items.forEach { choice ->
            val disabled = parentDisabled || choice.disabled
            val kind = when { choice.separator -> ChoiceKind.SEPARATOR; choice.items != null -> ChoiceKind.GROUP; else -> ChoiceKind.OPTION }
            add(DisplayChoice(choice.id, choice.label, kind, depth, disabled, choice.selected))
            choice.items?.let { visit(it, depth + 1, disabled) }
        }
    }
    visit(choices, 0, false)
}

enum class HtmlDateTimeType { DATE, TIME, DATETIME_LOCAL, MONTH, WEEK }
private val htmlDate = DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ROOT).withResolverStyle(java.time.format.ResolverStyle.STRICT)
private val htmlTime = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withResolverStyle(java.time.format.ResolverStyle.STRICT)
private val htmlDateTime = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm", Locale.ROOT).withResolverStyle(java.time.format.ResolverStyle.STRICT)
private val htmlMonth = DateTimeFormatter.ofPattern("uuuu-MM", Locale.ROOT).withResolverStyle(java.time.format.ResolverStyle.STRICT)

/** TIME uses a fixed anchor; WEEK uses the Monday of the ISO week, including across year boundaries. */
fun parseHtmlDateTime(type: HtmlDateTimeType, value: String): LocalDateTime? = try {
    val parsed = when (type) {
        HtmlDateTimeType.DATE -> LocalDate.parse(value, htmlDate).atStartOfDay()
        HtmlDateTimeType.TIME -> LocalTime.parse(value, htmlTime).atDate(LocalDate.of(1970, 1, 1))
        HtmlDateTimeType.DATETIME_LOCAL -> LocalDateTime.parse(value, htmlDateTime)
        HtmlDateTimeType.MONTH -> YearMonth.parse(value, htmlMonth).atDay(1).atStartOfDay()
        HtmlDateTimeType.WEEK -> {
            if (!Regex("[0-9]{4}-W[0-9]{2}").matches(value)) null else {
                val year = value.take(4).toInt()
                val week = value.takeLast(2).toLong()
                val monday = LocalDate.of(year, 1, 4).with(java.time.DayOfWeek.MONDAY).plusWeeks(week - 1)
                monday.takeIf { it.get(IsoFields.WEEK_BASED_YEAR) == year && it.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toLong() == week }?.atStartOfDay()
            }
        }
    }
    parsed?.takeIf { type == HtmlDateTimeType.TIME || it.year > 0 }
} catch (_: DateTimeParseException) { null } catch (_: java.time.DateTimeException) { null }

fun formatHtmlDateTime(type: HtmlDateTimeType, value: LocalDateTime): String = when (type) {
    HtmlDateTimeType.DATE -> value.format(htmlDate)
    HtmlDateTimeType.TIME -> value.format(htmlTime)
    HtmlDateTimeType.DATETIME_LOCAL -> value.format(htmlDateTime)
    HtmlDateTimeType.MONTH -> value.format(htmlMonth)
    HtmlDateTimeType.WEEK -> String.format(Locale.ROOT, "%04d-W%02d", value.get(IsoFields.WEEK_BASED_YEAR), value.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
}

fun clampHtmlDateTime(type: HtmlDateTimeType, value: String, min: String?, max: String?): String {
    var date = parseHtmlDateTime(type, value) ?: return ""
    val lower = min?.let { parseHtmlDateTime(type, it) }
    val upper = max?.let { parseHtmlDateTime(type, it) }
    // HTML time ranges may wrap over midnight (e.g. 22:00 to 02:00).
    if (type == HtmlDateTimeType.TIME && lower != null && upper != null && lower > upper) {
        if (date < lower && date > upper) {
            date = if (java.time.Duration.between(date, lower) <= java.time.Duration.between(upper, date)) lower else upper
        }
    } else {
        if (lower != null && date < lower) date = lower
        if (upper != null && (lower == null || upper >= lower) && date > upper) date = upper
    }
    return formatHtmlDateTime(type, date)
}

fun parseHtmlColour(value: String): Int? = if (Regex("#[0-9a-fA-F]{6}").matches(value)) value.drop(1).toInt(16) else null
fun formatHtmlColour(rgb: Int): String = String.format(Locale.ROOT, "#%06x", rgb and 0xffffff)

fun pagePromptHost(url: String?): String = try {
    URI(url.orEmpty()).let { uri ->
        uri.host?.lowercase(Locale.ROOT) ?: if (uri.scheme == "blob") pagePromptHost(uri.schemeSpecificPart) else "This page"
    }
} catch (_: java.net.URISyntaxException) { "This page" }
fun pagePromptTitle(url: String?): String = "${pagePromptHost(url)} says"
