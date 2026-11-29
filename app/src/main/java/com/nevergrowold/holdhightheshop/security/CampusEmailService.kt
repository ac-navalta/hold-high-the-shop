package com.nevergrowold.holdhightheshop.security

import android.util.Log
import com.nevergrowold.holdhightheshop.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Branded HTML Email Builder & Free Spark-Compatible Webhook Dispatcher.
 *
 * Ensures every email sent by Hold High The Shop (6-digit UC Outlook verification codes,
 * account security notices, and transaction/moderation alerts) uses a responsive,
 * Microsoft Outlook-compatible HTML layout styled in Hold High The Shop's UC palette.
 */
object CampusEmailService {

    private const val TAG = "CampusEmailService"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000

    /** Template names the relay knows how to render. Must match TEMPLATES in the relay. */
    const val TEMPLATE_VERIFY_LINK = "verifyLink"
    const val TEMPLATE_VERIFY_CODE = "verifyCode"

    /** Relay actions. [ACTION_PASSWORD_RESET] makes the relay mint and email a branded reset link itself. */
    const val ACTION_SEND = "send"
    const val ACTION_PASSWORD_RESET = "passwordReset"

    /**
     * [template] and [fields] are the only parts that travel over the wire.
     *
     * [subject], [html] and [text] are built locally for in-app previews, the
     * offline/classroom preview mode and unit tests. The relay renders and
     * escapes its own HTML from [template] + [fields] and rejects any payload
     * carrying markup, so nothing composed here can reach a student's inbox as
     * HTML. See docs/EMAIL_RELAY_APPS_SCRIPT.gs for why.
     */
    data class EmailPayload(
        val to: String,
        val subject: String,
        val html: String,
        val text: String,
        val template: String = "",
        val fields: Map<String, String> = emptyMap(),
        val action: String = ACTION_SEND,
    )

    sealed class DeliveryResult {
        data object Sent : DeliveryResult()
        data object WebhookNotConfigured : DeliveryResult()
        data class Failed(val message: String) : DeliveryResult()
    }

    /** Optional hook for deterministic unit/Robolectric tests. */
    @Volatile
    internal var testSender: (suspend (EmailPayload) -> DeliveryResult)? = null

    fun isWebhookConfigured(): Boolean =
        testSender != null || BuildConfig.EMAIL_WEBHOOK_URL.trim().startsWith("https://")

    /**
     * Builds a proper table-layouted HTML email that renders crisply inside
     * University of the Cordilleras Microsoft 365 Outlook (desktop, web, and mobile).
     */
    fun buildBrandedHtmlLayout(
        preheader: String,
        kicker: String,
        title: String,
        greeting: String,
        paragraphs: List<String>,
        actionButtonLabel: String? = null,
        actionButtonUrl: String? = null,
        actionButtonCaption: String = "Expires in 24 hours • One-time verification link",
        verificationCode: String? = null,
        codeCaption: String = "Expires in 15 minutes • One-time use",
        calloutLabel: String? = null,
        calloutValue: String? = null,
        footerNote: String = "Sent to your official @students.uc-bcf.edu.ph Microsoft Outlook inbox.",
    ): String {
        val bodyHtml = paragraphs.joinToString("\n") { p ->
            """<p style="margin:0 0 14px 0;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:15px;line-height:24px;color:#2C352E;">${escapeHtml(p)}</p>"""
        }

        val actionButtonHtml = if (!actionButtonLabel.isNullOrBlank() && !actionButtonUrl.isNullOrBlank()) {
            val safeUrl = escapeHtml(actionButtonUrl.trim())
            val safeLabel = escapeHtml(actionButtonLabel.trim())
            """
            <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="margin:24px 0 18px 0;">
              <tr>
                <td align="center" style="background-color:#E4EFEA;border:1px solid #C7DED3;border-radius:16px;padding:24px 20px;">
                  <table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:0 auto;">
                    <tr>
                      <td align="center" bgcolor="#07683B" style="border-radius:12px;">
                        <a href="$safeUrl" target="_blank" rel="noopener noreferrer" style="display:inline-block;padding:15px 30px;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:15px;font-weight:700;color:#FFFFFF;text-decoration:none;border-radius:12px;background-color:#07683B;border:1px solid #07683B;">
                          $safeLabel
                        </a>
                      </td>
                    </tr>
                  </table>
                  <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:12px;color:#4B5950;margin-top:12px;">
                    ${escapeHtml(actionButtonCaption)}
                  </div>
                </td>
              </tr>
            </table>
            <p style="margin:0 0 6px 0;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:12px;line-height:18px;color:#5F6B62;">
              Button not opening? Copy and paste this secure link into your browser:
            </p>
            <p style="margin:0 0 14px 0;font-family:'Consolas','Courier New',monospace;font-size:11px;line-height:17px;color:#07683B;word-break:break-all;">
              <a href="$safeUrl" target="_blank" rel="noopener noreferrer" style="color:#07683B;text-decoration:underline;">$safeUrl</a>
            </p>
            """.trimIndent()
        } else {
            ""
        }

        val codeBoxHtml = if (!verificationCode.isNullOrBlank()) {
            val spacedCode = verificationCode.trim()
            """
            <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="margin:22px 0;">
              <tr>
                <td align="center" style="background-color:#E4EFEA;border:2px dashed #07683B;border-radius:16px;padding:22px 18px;">
                  <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:11px;font-weight:700;letter-spacing:1.4px;text-transform:uppercase;color:#07683B;margin-bottom:8px;">
                    YOUR 6-DIGIT VERIFICATION CODE
                  </div>
                  <div style="font-family:'Consolas','Courier New',monospace;font-size:34px;font-weight:700;letter-spacing:8px;color:#07683B;line-height:40px;">
                    ${escapeHtml(spacedCode)}
                  </div>
                  <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:12px;color:#4B5950;margin-top:8px;">
                    ${escapeHtml(codeCaption)}
                  </div>
                </td>
              </tr>
            </table>
            """.trimIndent()
        } else {
            ""
        }

        val calloutHtml = if (!calloutLabel.isNullOrBlank() && !calloutValue.isNullOrBlank()) {
            """
            <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="margin:20px 0;">
              <tr>
                <td style="background-color:#E4EFEA;border-left:4px solid #07683B;border-radius:12px;padding:16px 18px;">
                  <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:11px;font-weight:700;letter-spacing:1px;text-transform:uppercase;color:#07683B;margin-bottom:4px;">
                    ${escapeHtml(calloutLabel)}
                  </div>
                  <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:14px;line-height:21px;font-weight:600;color:#1A1A1A;">
                    ${escapeHtml(calloutValue)}
                  </div>
                </td>
              </tr>
            </table>
            """.trimIndent()
        } else {
            ""
        }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>${escapeHtml(title)}</title>
            </head>
            <body style="margin:0;padding:0;background-color:#F9F6E7;font-family:'Segoe UI',Helvetica,Arial,sans-serif;-webkit-font-smoothing:antialiased;">
              <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">
                ${escapeHtml(preheader)}
              </div>
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="background-color:#F9F6E7;padding:32px 16px;">
                <tr>
                  <td align="center">
                    <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="max-width:560px;background-color:#FFFFFF;border:1px solid #E5E0CE;border-radius:20px;overflow:hidden;">
                      <tr>
                        <td style="background-color:#07683B;padding:24px 28px;">
                          <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0">
                            <tr>
                              <td width="44" valign="middle">
                                <div style="width:40px;height:40px;line-height:40px;text-align:center;background-color:rgba(255,255,255,0.16);border-radius:12px;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:14px;font-weight:700;color:#FFFFFF;">
                                  UC
                                </div>
                              </td>
                              <td valign="middle" style="padding-left:12px;">
                                <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:17px;font-weight:700;color:#FFFFFF;line-height:22px;">
                                  Hold High The Shop
                                </div>
                                <div style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:11px;color:#C9DCD1;letter-spacing:0.4px;">
                                  University of the Cordilleras • Campus Marketplace
                                </div>
                              </td>
                            </tr>
                          </table>
                        </td>
                      </tr>
                      <tr>
                        <td style="padding:30px 28px 24px 28px;">
                          <div style="display:inline-block;padding:4px 10px;border-radius:999px;background-color:#E4EFEA;color:#07683B;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:11px;font-weight:700;letter-spacing:0.9px;text-transform:uppercase;margin-bottom:12px;">
                            ${escapeHtml(kicker)}
                          </div>
                          <h1 style="margin:0 0 14px 0;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:22px;line-height:28px;font-weight:700;color:#141A16;">
                            ${escapeHtml(title)}
                          </h1>
                          <p style="margin:0 0 14px 0;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:15px;font-weight:600;color:#141A16;">
                            ${escapeHtml(greeting)}
                          </p>
                          $bodyHtml
                          $actionButtonHtml
                          $codeBoxHtml
                          $calloutHtml
                        </td>
                      </tr>
                      <tr>
                        <td style="background-color:#FAF8EE;border-top:1px solid #ECE7D5;padding:18px 28px;">
                          <p style="margin:0 0 4px 0;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:12px;line-height:18px;color:#5F6B62;">
                            ${escapeHtml(footerNote)}
                          </p>
                          <p style="margin:0;font-family:'Segoe UI',Helvetica,Arial,sans-serif;font-size:11px;color:#8A8575;">
                            Hold High The Shop • Gov. Pack Rd., Baguio City • Pass it on. Make campus greener.
                          </p>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildVerificationButtonEmail(
        recipientEmail: String,
        studentName: String,
        verificationUrl: String,
    ): EmailPayload {
        val first = studentName.trim().substringBefore(' ').ifBlank { "UCian" }
        val subject = "Verify your UC email — Hold High The Shop"
        val html = buildBrandedHtmlLayout(
            preheader = "Tap Verify My UC Email to activate your Hold High The Shop student account.",
            kicker = "VERIFY YOUR UC EMAIL",
            title = "Confirm your student account",
            greeting = "Kumusta, $first!",
            paragraphs = listOf(
                "Welcome to Hold High The Shop, the University of the Cordilleras campus marketplace! Tap the green button below to verify your official UC student email and unlock buying, selling, lending, and swapping on campus.",
                "If you didn't create a Hold High The Shop account, you can safely ignore this email.",
            ),
            actionButtonLabel = "Verify My UC Email",
            actionButtonUrl = verificationUrl,
            actionButtonCaption = "Expires in 24 hours • One-time verification link",
        )
        val text = buildString {
            appendLine("Kumusta, $first!")
            appendLine()
            appendLine("Verify your University of the Cordilleras student account for Hold High The Shop by opening this link:")
            appendLine(verificationUrl)
            appendLine()
            appendLine("This single-use link expires in 24 hours. If you did not sign up, you can safely ignore this message.")
        }
        return EmailPayload(
            to = UcEmailValidator.normalize(recipientEmail),
            subject = subject,
            html = html,
            text = text,
            template = TEMPLATE_VERIFY_LINK,
            fields = mapOf(
                "studentName" to studentName.trim(),
                "verificationUrl" to verificationUrl.trim(),
            ),
        )
    }

    suspend fun sendVerificationLink(
        recipientEmail: String,
        studentName: String,
        verificationUrl: String,
    ): DeliveryResult {
        val payload = buildVerificationButtonEmail(recipientEmail, studentName, verificationUrl)
        return sendEmail(payload)
    }

    fun buildVerificationCodeEmail(
        recipientEmail: String,
        studentName: String,
        code: String,
    ): EmailPayload {
        val first = studentName.trim().substringBefore(' ').ifBlank { "UCian" }
        val subject = "$code is your Hold High The Shop verification code"
        val html = buildBrandedHtmlLayout(
            preheader = "Your UC verification code is $code (valid for 15 minutes).",
            kicker = "VERIFY YOUR UC EMAIL",
            title = "Confirm your student account",
            greeting = "Kumusta, $first!",
            paragraphs = listOf(
                "Enter the 6-digit verification code below in the Hold High The Shop app to activate your verified University of the Cordilleras student profile.",
                "For your security, never share this code with anyone. Campus moderators will never ask for your verification code.",
            ),
            verificationCode = code,
            codeCaption = "Expires in 15 minutes • One-time use",
        )
        val text = buildString {
            appendLine("Kumusta, $first!")
            appendLine()
            appendLine("Your Hold High The Shop verification code is: $code")
            appendLine()
            appendLine("Enter this 6-digit code in the app within 15 minutes to activate your verified UC student account.")
        }
        return EmailPayload(
            to = UcEmailValidator.normalize(recipientEmail),
            subject = subject,
            html = html,
            text = text,
            template = TEMPLATE_VERIFY_CODE,
            fields = mapOf(
                "studentName" to studentName.trim(),
                "code" to code.filter { it.isDigit() },
            ),
        )
    }

    suspend fun sendVerificationCode(
        recipientEmail: String,
        studentName: String,
        code: String,
    ): DeliveryResult {
        val payload = buildVerificationCodeEmail(recipientEmail, studentName, code)
        return sendEmail(payload)
    }

    /**
     * Branded password reset. The relay asks Firebase Auth for the reset code itself and
     * emails a button to our `/auth/action` page, so it works even though Firebase won't
     * let this project customise its own reset template. Nothing here carries the link:
     * only the recipient travels over the wire.
     */
    suspend fun sendPasswordResetLink(recipientEmail: String): DeliveryResult =
        sendEmail(
            EmailPayload(
                to = UcEmailValidator.normalize(recipientEmail),
                subject = "Reset your password — Hold High The Shop",
                html = "",
                text = "",
                action = ACTION_PASSWORD_RESET,
            ),
        )

    suspend fun sendEmail(payload: EmailPayload): DeliveryResult = withContext(Dispatchers.IO) {
        testSender?.let { return@withContext it(payload) }

        val webhookUrl = BuildConfig.EMAIL_WEBHOOK_URL.trim()
        if (!webhookUrl.startsWith("https://")) {
            return@withContext DeliveryResult.WebhookNotConfigured
        }

        if (payload.action == ACTION_SEND && payload.template.isEmpty()) {
            Log.w(TAG, "Refusing to dispatch an email payload with no relay template")
            return@withContext DeliveryResult.Failed("This notice has no email template configured.")
        }

        // Only the template name and plain-text fields are sent. The locally built
        // HTML stays on the device; the relay renders and escapes its own markup.
        val bodyJson = JSONObject().apply {
            put("action", payload.action)
            put("to", payload.to)
            if (payload.action == ACTION_SEND) {
                put("template", payload.template)
                put("fields", JSONObject(payload.fields))
            }
            put("secret", BuildConfig.EMAIL_RELAY_CLIENT_TOKEN.trim())
        }.toString()

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(webhookUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false // Handle cross-host 302 from Google Apps Script manually
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
                writer.flush()
            }

            val status = conn.responseCode
            val responseText = when {
                status in 200..299 -> conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                status in listOf(301, 302, 303, 307, 308) -> {
                    val redirectUrl = conn.getHeaderField("Location")
                    if (!redirectUrl.isNullOrBlank() && redirectUrl.startsWith("https://")) {
                        followRedirectGet(redirectUrl)
                    } else {
                        """{"ok":true}"""
                    }
                }
                else -> {
                    Log.w(TAG, "Email webhook HTTP $status")
                    return@withContext DeliveryResult.Failed("Email relay returned HTTP $status.")
                }
            }

            val parsedOk = runCatching {
                val obj = JSONObject(responseText)
                if (obj.has("ok")) obj.optBoolean("ok", false) else true
            }.getOrDefault(true)

            if (parsedOk) {
                DeliveryResult.Sent
            } else {
                val errMsg = runCatching { JSONObject(responseText).optString("error") }.getOrDefault("")
                DeliveryResult.Failed(errMsg.ifBlank { "Email relay rejected the request." })
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to dispatch HTML email via webhook", e)
            DeliveryResult.Failed("Could not reach email service. Check your internet connection.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun followRedirectGet(url: String): String {
        var redirectConn: HttpURLConnection? = null
        return try {
            redirectConn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            if (redirectConn.responseCode in 200..299) {
                redirectConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                """{"ok":true}"""
            }
        } finally {
            redirectConn?.disconnect()
        }
    }

    internal fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
