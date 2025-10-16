package com.example.cleverlikekeyboard.ai

import android.content.Context
import android.util.Log
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class AiClient(private val context: Context) {
    private val client: OkHttpClient = OkHttpClient()
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    suspend fun transform(instruction: String, text: String): String = withContext(Dispatchers.IO) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val apiKey = prefs.getString("api_key", null)
        if (apiKey.isNullOrBlank()) {
            // Fallback local transforms if no API key provided
            return@withContext localTransform(instruction, text)
        }

        // Attempt OpenAI-compatible Chat Completions request as a default
        val requestJson = moshi.adapter(OpenAiRequest::class.java).toJson(
            OpenAiRequest(
                model = "gpt-4o-mini",
                messages = listOf(
                    ChatMessage(role = "system", content = "You are an assistant embedded inside a mobile keyboard. Given the user's current text, perform the requested transformation concisely, returning only the transformed text without any preface."),
                    ChatMessage(role = "user", content = "$instruction\n\n---\n$text")
                )
            )
        )
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = requestJson.toRequestBody(mediaType)
        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext localTransform(instruction, text)
                val responseBody = response.body?.string() ?: return@withContext localTransform(instruction, text)
                val parsed = moshi.adapter(OpenAiResponse::class.java).fromJson(responseBody)
                val content = parsed?.choices?.firstOrNull()?.message?.content?.trim()
                return@withContext content ?: localTransform(instruction, text)
            }
        } catch (e: IOException) {
            Log.w("AiClient", "Network error: ${e.message}")
            return@withContext localTransform(instruction, text)
        } catch (e: Exception) {
            Log.w("AiClient", "Error: ${e.message}")
            return@withContext localTransform(instruction, text)
        }
    }

    private fun localTransform(instruction: String, text: String): String {
        val ins = instruction.lowercase()
        return when {
            ins.contains("shorten") -> shorten(text)
            ins.contains("expand") -> expand(text)
            ins.contains("rewrite") -> rewrite(text)
            ins.contains("fix") || ins.contains("grammar") -> fix(text)
            ins.contains("translate") -> translate(text)
            else -> text
        }.trim()
    }

    private fun shorten(text: String): String {
        val words = text.split(Regex("\\s+"))
        if (words.size <= 12) return text
        return words.take(12).joinToString(" ") + "…"
    }

    private fun expand(text: String): String {
        if (text.length < 20) {
            return "$text. In more detail, ${text.trimEnd('.')}."
        }
        return "$text This can be further elaborated to provide clarity."
    }

    private fun rewrite(text: String): String {
        return text.replace(Regex("\\bi\\b", RegexOption.IGNORE_CASE), "I")
            .replace(" u ", " you ")
            .replace(" btw ", " by the way ")
    }

    private fun fix(text: String): String {
        // Very naive fixer: normalize spaces and capitalization
        val normalized = text.trim().replace(Regex("\\s+"), " ")
        return normalized.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    private fun translate(text: String): String {
        // Placeholder: return the same text when offline
        return text
    }
}

// --- OpenAI-compatible payloads ---

data class OpenAiRequest(
    val model: String,
    val messages: List<ChatMessage>
)

data class ChatMessage(
    val role: String,
    val content: String
)

data class OpenAiResponse(
    val choices: List<Choice>
) {
    data class Choice(val index: Int, val message: ChatMessage)
}
