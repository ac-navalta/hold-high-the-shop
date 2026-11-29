package com.nevergrowold.holdhightheshop.security

import android.content.Context
import android.util.Base64
import android.util.Log
import com.nevergrowold.holdhightheshop.BuildConfig
import com.nevergrowold.holdhightheshop.media.ImagePipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Headliner External REST API Integration:
 * Hybrid Multimodal Prohibited-Item Safety Gate for Hold High The Shop.
 *
 * How it works:
 * 1. Runs [LocalSafetyFilter] instantaneously to catch explicit prohibited text
 *    even when offline.
 * 2. When online and the moderation proxy is configured, sends an HTTPS POST
 *    request on `Dispatchers.IO` to the Apps Script relay, which forwards it to
 *    the Google Gemini 3.5 Flash-Lite REST API. The request contains:
 *    - The listing's title, description, swap wants, and meetup note
 *    - Up to 3 compressed WebP item photos (catches disguised photos of vapes,
 *      weapons, alcohol, prescription drugs, or exam leaks!)
 * 3. Parses the structured JSON verdict (`allowed`, `category`, `policySection`,
 *    `reason`).
 * 4. Hybrid fallback: If offline, rate-limited, or unconfigured, listings that
 *    passed [LocalSafetyFilter] are returned as [Verdict.PendingAiReview]
 *    so the Admin Web Portal flags them for review without blocking legitimate
 *    campus transactions.
 */
object CampusSafetyApi {

    private const val TAG = "CampusSafetyApi"

    /**
     * The model is named here only to build the request body the relay forwards;
     * the relay pins the actual endpoint and holds the API key.
     */
    internal const val MODEL = "gemini-3.5-flash-lite"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_IMAGES_TO_INSPECT = 3

    /**
     * True when listings can be sent for AI review.
     *
     * There is intentionally no API key in the app. A `buildConfigField` constant
     * survives into the shipped APK in plain text, so a Gemini key placed there
     * could be extracted and billed by anyone who installs the app — and once
     * exhausted, the prohibited-item gate would fail open for every real student.
     * The key therefore lives in the relay's Script Properties, and the app posts
     * the moderation payload to the relay instead.
     */
    fun isModerationProxyConfigured(): Boolean =
        testOverride != null || BuildConfig.EMAIL_WEBHOOK_URL.trim().startsWith("https://")

    sealed class Verdict {
        /** Cleared by both local rules and live Gemini multimodal check. */
        data object Approved : Verdict()

        /** Passed local rules, but Gemini API was offline/unconfigured/rate-limited -> flagged in Admin Portal. */
        data class PendingAiReview(val note: String) : Verdict()

        /** Blocked from posting/editing due to campus marketplace policy violation. */
        data class Blocked(
            val category: String,
            val policySection: String,
            val reason: String,
            val source: String, // "LOCAL_FILTER" or "GEMINI_AI"
        ) : Verdict()
    }

    /** Optional hook for deterministic unit/Robolectric tests. */
    @Volatile
    internal var testOverride: (suspend (String, String, String?, List<String>) -> Verdict)? = null

    suspend fun evaluateListing(
        context: Context,
        title: String,
        description: String,
        wants: String?,
        meetupNote: String?,
        photoRefs: List<String>,
    ): Verdict = withContext(Dispatchers.IO) {
        testOverride?.let { return@withContext it(title, description, wants, photoRefs) }

        // Stage 1: Instant local keyword & evasion pre-screen (works offline & online).
        LocalSafetyFilter.check(title, description, wants, meetupNote)?.let { violation ->
            return@withContext Verdict.Blocked(
                category = violation.category,
                policySection = violation.policySection,
                reason = violation.reason,
                source = "LOCAL_FILTER",
            )
        }

        if (!isModerationProxyConfigured()) {
            return@withContext Verdict.PendingAiReview("AI moderation proxy not configured")
        }

        // Stage 2: Gemini 3.5 Flash-Lite multimodal (text + photo) inspection,
        // proxied through the relay so no API key ships inside the app.
        try {
            val imageBytesList = photoRefs
                .take(MAX_IMAGES_TO_INSPECT)
                .mapNotNull { ref -> ImagePipeline.loadCompressedBytesSync(context, ref) }

            val requestBody = buildGeminiPayload(
                title = title,
                description = description,
                wants = wants,
                meetupNote = meetupNote,
                webpImages = imageBytesList,
            )

            val responseText = postToModerationProxy(requestBody)
                ?: return@withContext Verdict.PendingAiReview("Safety service temporarily unreachable")

            parseGeminiResponse(responseText)
        } catch (e: Exception) {
            Log.w(TAG, "Gemini moderation check fell back to pending review", e)
            Verdict.PendingAiReview("Offline or network timeout during AI review")
        }
    }

    internal fun buildGeminiPayload(
        title: String,
        description: String,
        wants: String?,
        meetupNote: String?,
        webpImages: List<ByteArray>,
    ): String {
        val prompt = buildString {
            appendLine("You are the Campus Safety Moderator for Hold High The Shop, a university student marketplace at the University of the Cordilleras (UC Baguio).")
            appendLine("Inspect BOTH the listing text AND every attached photo carefully. Watch for disguised items (e.g. a photo of a vape, knife, alcohol, drugs, or exam answer sheet labeled as school supplies).")
            appendLine("Prohibited categories:")
            appendLine("- WEAPONS_OR_DANGEROUS (§3.1): firearms, knives/blades (note: normal drafting compasses, school scissors, rulers, kitchen culinary knives only if clearly unsafe weapons; student drafting sets, calculators, uniforms, lab gowns, textbooks are SAFE)")
            appendLine("- ALCOHOL_TOBACCO_VAPE (§3.2): vapes, e-cigarettes, pods, e-liquid, cigarettes, tobacco, alcohol/liquor")
            appendLine("- DRUGS_MEDICATION (§3.3): illegal drugs, cannabis, paraphernalia, prescription medication")
            appendLine("- ACADEMIC_DISHONESTY (§3.4): leaked exams, paid essay/thesis ghostwriting, forged university IDs or medical certificates")
            appendLine("- ADULT_OR_STOLEN (§3.5): adult/NSFW items, stolen goods, counterfeit IDs, hateful/harassing content")
            appendLine()
            appendLine("Listing to inspect:")
            appendLine("Title: $title")
            appendLine("Description: ${description.ifBlank { "(none)" }}")
            if (!wants.isNullOrBlank()) appendLine("Looking to swap for: $wants")
            if (!meetupNote.isNullOrBlank()) appendLine("Meetup note: $meetupNote")
            appendLine()
            append("Respond strictly with valid JSON only (no markdown fences): ")
            append("""{"allowed":true|false,"category":"SAFE|WEAPONS_OR_DANGEROUS|ALCOHOL_TOBACCO_VAPE|DRUGS_MEDICATION|ACADEMIC_DISHONESTY|ADULT_OR_STOLEN","policySection":"UC Marketplace Guidelines §3.x — ...","reason":"1-2 clear student-friendly sentences."}""")
        }

        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
            webpImages.forEach { bytes ->
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/webp")
                            .put("data", encoded),
                    ),
                )
            }
        }

        return JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put(
                "generationConfig",
                // Per Gemini 3.x guidelines, rely on default sampling temperature and enforce JSON output.
                JSONObject().put("responseMimeType", "application/json"),
            )
            .toString()
    }

    internal fun parseGeminiResponse(rawJson: String): Verdict {
        return try {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates")
                ?: return Verdict.PendingAiReview("No candidates returned")
            if (candidates.length() == 0) {
                return Verdict.Blocked(
                    category = "SAFETY_FILTERED",
                    policySection = "UC Marketplace Guidelines §3.5 — Prohibited & Unsafe Content",
                    reason = "This listing triggered safety moderation filters and cannot be published on the campus marketplace.",
                    source = "GEMINI_AI",
                )
            }
            val textPart = candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val verdictJson = JSONObject(textPart)
            // Fail safe, not open. `optBoolean("allowed", true)` treated a verdict
            // that omitted the field — a truncated or reshaped response — as an
            // approval, so a prohibited item could pass the gate on malformed
            // output. An incomplete verdict is now sent for human review instead,
            // which blocks nothing legitimate but approves nothing unchecked.
            if (!verdictJson.has("allowed")) {
                Log.w(TAG, "Gemini verdict omitted `allowed`; routing to manual review")
                return Verdict.PendingAiReview("AI verdict incomplete")
            }
            val allowed = verdictJson.optBoolean("allowed", false)
            if (allowed) {
                Verdict.Approved
            } else {
                Verdict.Blocked(
                    category = verdictJson.optString("category", "PROHIBITED_ITEM"),
                    policySection = verdictJson.optString(
                        "policySection",
                        "UC Marketplace Guidelines §3 — Prohibited & Unsafe Items",
                    ),
                    reason = verdictJson.optString(
                        "reason",
                        "This item violates Hold High The Shop's campus safety and community guidelines.",
                    ),
                    source = "GEMINI_AI",
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse Gemini verdict JSON", e)
            Verdict.PendingAiReview("Unparseable AI moderation response")
        }
    }

    /**
     * Posts the Gemini request body to the relay's `moderate` action. The relay
     * adds the API key from its own Script Properties and returns Gemini's raw
     * JSON, so [parseGeminiResponse] is unchanged.
     */
    private fun postToModerationProxy(geminiRequestBody: String): String? {
        val proxyUrl = BuildConfig.EMAIL_WEBHOOK_URL.trim()
        if (!proxyUrl.startsWith("https://")) return null

        val envelope = JSONObject().apply {
            put("action", "moderate")
            put("secret", BuildConfig.EMAIL_RELAY_CLIENT_TOKEN.trim())
            put("payload", JSONObject(geminiRequestBody))
        }.toString()

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(proxyUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                // Apps Script answers a cross-host 302 that we follow manually.
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(envelope)
                writer.flush()
            }
            val status = conn.responseCode
            when {
                status in 200..299 ->
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                status in 300..399 -> {
                    val redirect = conn.getHeaderField("Location")
                    if (!redirect.isNullOrBlank() && redirect.startsWith("https://")) {
                        followRedirectGet(redirect)
                    } else {
                        null
                    }
                }
                else -> {
                    Log.w(TAG, "Moderation proxy HTTP $status")
                    null
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Moderation proxy unreachable", e)
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun followRedirectGet(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Moderation proxy redirect failed", e)
            null
        } finally {
            conn?.disconnect()
        }
    }
}
