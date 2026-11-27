package com.explainer.app.data

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OpenAiException(message: String) : Exception(message)

class OpenAiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    /** messages: пары (role, content). Возвращает текст ответа модели. */
    suspend fun complete(
        apiKey: String,
        model: String,
        messages: List<Pair<String, String>>,
        responseFormat: JsonObject? = null,
    ): String {
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                messages.forEach { (role, content) ->
                    addJsonObject {
                        put("role", role)
                        put("content", content)
                    }
                }
            }
            if (responseFormat != null) put("response_format", responseFormat)
        }
        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val (code, text) = execute(request)
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()

        if (code !in 200..299) {
            val apiMsg = root?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            throw OpenAiException(
                when (code) {
                    401 -> "Неверный API-ключ (401). Проверьте ключ в настройках."
                    429 -> "Лимит запросов или закончились средства на счёте OpenAI (429).\n${apiMsg ?: ""}".trim()
                    404 -> "Модель не найдена (404). Проверьте название модели в настройках.\n${apiMsg ?: ""}".trim()
                    else -> "Ошибка OpenAI ($code): ${apiMsg ?: text.take(300)}"
                }
            )
        }

        val choice = root?.get("choices")?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw OpenAiException("Пустой ответ от OpenAI")
        val message = choice["message"]?.jsonObject
        val content = message?.get("content")?.jsonPrimitive?.contentOrNull
        val refusal = message?.get("refusal")?.jsonPrimitive?.contentOrNull
        val finish = choice["finish_reason"]?.jsonPrimitive?.contentOrNull

        if (content.isNullOrBlank()) throw OpenAiException(refusal ?: "Модель вернула пустой ответ")
        if (finish == "length") throw OpenAiException("Ответ получился слишком длинным и обрезан. Попробуйте фразу покороче.")
        return content
    }

    private suspend fun execute(request: Request): Pair<Int, String> =
        suspendCancellableCoroutine { cont ->
            val call = http.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        cont.resumeWithException(
                            OpenAiException("Нет связи с сервером OpenAI: ${e.message ?: e.javaClass.simpleName}")
                        )
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use { it.code to (it.body?.string() ?: "") }
                    } catch (e: IOException) {
                        if (cont.isActive) cont.resumeWithException(OpenAiException("Обрыв соединения: ${e.message}"))
                        return
                    }
                    if (cont.isActive) cont.resume(result)
                }
            })
        }
}
