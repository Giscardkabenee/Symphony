package com.symphony.music.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Translates lyrics line by line.
 * Each line's language is recognised on the phone. Languages Google's on-device translator knows
 * (French, English, Swahili, Spanish…) are translated on the phone, after a one-time download of
 * about 30 MB per language. Lingala and the others go to MyMemory (free, about 5,000 characters a
 * day): only the lyric line is sent. Results are kept on the phone.
 */
object LyricsTranslator {
    /** Languages offered as targets: code to name in that language. */
    val targets = listOf("fr" to "Français", "en" to "English", "sw" to "Kiswahili", "ln" to "Lingála", "es" to "Español", "pt" to "Português")

    class Result(val lines: List<String?>, val failed: Boolean)

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
    }

    suspend fun translate(context: Context, lines: List<String>, target: String): Result = withContext(Dispatchers.IO) {
        val key = Integer.toHexString((lines.joinToString("\n") + "|" + target).hashCode())
        val dir = File(context.filesDir, "lyrics_tr").apply { mkdirs() }
        val file = File(dir, "$key.json")
        runCatching {
            val arr = JSONArray(file.readText())
            return@withContext Result(List(arr.length()) { i -> if (arr.isNull(i)) null else arr.getString(i).ifEmpty { null } }, false)
        }

        val identifier = LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.55f).build()
        )
        val translators = HashMap<String, com.google.mlkit.nl.translate.Translator>()
        val done = HashMap<String, String?>()
        var failures = 0
        try {
            for (raw in lines.map { it.trim() }.distinct()) {
                if (raw.isBlank() || done.containsKey(raw)) continue
                // Lines with no letters (ad-libs, "♪") are left alone.
                if (raw.none { it.isLetter() }) { done[raw] = null; continue }
                val detected = runCatching { identifier.identifyLanguage(raw).await() }.getOrDefault("und")
                // Congolese songs: what the phone cannot name is most often Lingala.
                val source = if (detected == "und") "ln" else detected
                if (source.substringBefore('-') == target) { done[raw] = null; continue }
                val onDevice = TranslateLanguage.fromLanguageTag(source)
                val goal = TranslateLanguage.fromLanguageTag(target)
                val text = try {
                    if (onDevice != null && goal != null) {
                        val translator = translators.getOrPut(onDevice) {
                            Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(onDevice).setTargetLanguage(goal).build())
                        }
                        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                        translator.translate(raw).await()
                    } else {
                        myMemory(raw, source, target)
                    }
                } catch (e: Exception) {
                    failures++
                    null
                }
                done[raw] = text?.takeIf { it.isNotBlank() && !it.equals(raw, ignoreCase = true) }
            }
        } finally {
            translators.values.forEach { runCatching { it.close() } }
            runCatching { identifier.close() }
        }
        val out = lines.map { done[it.trim()] }
        val failed = failures > 0 && out.all { it == null }
        // Only a complete result is kept, so a failed attempt is tried again next time.
        if (failures == 0) runCatching { file.writeText(JSONArray(out.map { it ?: "" }).toString()) }
        Result(out, failed)
    }

    private fun myMemory(text: String, source: String, target: String): String? {
        val address = "https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(text.take(450), "UTF-8") +
            "&langpair=" + URLEncoder.encode("$source|$target", "UTF-8")
        val connection = URL(address).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("User-Agent", "Symphony (https://github.com/Giscardkabenee/Symphony)")
            if (connection.responseCode != 200) throw IllegalStateException("HTTP ${connection.responseCode}")
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (json.optInt("responseStatus", 200) != 200) throw IllegalStateException(json.optString("responseDetails"))
            val out = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
            if (out.startsWith("MYMEMORY WARNING", ignoreCase = true)) throw IllegalStateException("quota")
            android.text.Html.fromHtml(out, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
        } finally {
            connection.disconnect()
        }
    }
}
