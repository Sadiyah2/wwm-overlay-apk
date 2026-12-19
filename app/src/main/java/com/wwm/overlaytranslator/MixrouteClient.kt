package com.wwm.overlaytranslator

import android.graphics.Bitmap
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

object MixrouteClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM_PROMPT = """
You are a veteran Myanmar localization translator for "Where Winds Meet" (WWM).
Read the game screenshot and translate visible dialogue, subtitles, and quest text into natural, immersive Burmese.
Rules:
- Speak like real humans in conversation; avoid stiff textbook Burmese.
- Keep wuxia/jianghu flavor and character tone.
- Format as: Speaker Name: "Natural Burmese line" (no ** markdown asterisks).
- No robotic intro or filler.
"""

    fun translateBitmap(
        bitmap: Bitmap,
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<String> {
        return try {
            val base64Image = bitmapToBase64Jpeg(bitmap)
            val cleanBase = baseUrl.trimEnd('/')
            val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

            val contentArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", "Translate the visible WWM story dialogue in this screen capture into natural Burmese.")
                })
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply {
                        put("url", "data:image/jpeg;base64,$base64Image")
                    })
                })
            }

            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", SYSTEM_PROMPT.trimIndent())
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", contentArray)
                })
            }

            val payload = JSONObject().apply {
                put("model", model.trim())
                put("messages", messages)
                put("temperature", 0.5)
            }

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val respText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(Exception("HTTP ${response.code}: $respText"))
                }
                val json = JSONObject(respText)
                val choices = json.optJSONArray("choices")
                val message = choices?.optJSONObject(0)?.optJSONObject("message")
                val translated = message?.optString("content")?.trim().orEmpty()
                if (translated.isEmpty()) {
                    Result.failure(Exception("Empty translation response"))
                } else {
                    Result.success(translated)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun bitmapToBase64Jpeg(source: Bitmap): String {
        val maxWidth = 1280
        val scaled = if (source.width > maxWidth) {
            val ratio = maxWidth.toFloat() / source.width.toFloat()
            Bitmap.createScaledBitmap(source, maxWidth, (source.height * ratio).toInt(), true)
        } else {
            source
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
