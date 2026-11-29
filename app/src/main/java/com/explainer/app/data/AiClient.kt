package com.explainer.app.data

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.NotFoundException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.explainer.app.i18n.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.future.await
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.putJsonArray
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.CompletionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Supported AI providers. The user picks one and enters their own API key. */
enum class Provider(
    val id: String,
    val title: String,
    /** Short name for error messages. */
    val brand: String,
    val host: String,
    val keyUrl: String,
    val keyHint: String,
    val defaultModel: String,
    val models: List<String>,
) {
    OPENAI(
        "openai", "OpenAI (ChatGPT)", "OpenAI", "api.openai.com", "platform.openai.com/api-keys", "sk-…",
        "gpt-4o-mini", listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o"),
    ),
    ANTHROPIC(
        "anthropic", "Anthropic (Claude)", "Anthropic", "api.anthropic.com", "console.anthropic.com/settings/keys", "sk-ant-…",
        "claude-opus-5-5", listOf("claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"),
    ),
    GEMINI(
        "gemini", "Google (Gemini)", "Google Gemini", "generativelanguage.googleapis.com", "aistudio.google.com/apikey", "AIza…",
        "gemini-2.5-flash", listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro"),
    ),
    DEEPSEEK(
        "deepseek", "DeepSeek", "DeepSeek", "api.deepseek.com", "platform.deepseek.com/api_keys", "sk-…",
        "deepseek-chat", listOf("deepseek-chat"),
    );

    companion object {
        fun byId(id: String?): Provider = entries.firstOrNull { it.id == id } ?: OPENAI
    }
}

data class AiConfig(val provider: Provider, val apiKey: String, val model: String)

class AiException(message: String) : Exception(message)

/**
 * One entry point for all providers.
 * messages: (role, text) pairs; the first one may be "system". Returns the model's text
 * (a JSON object when [schema] is given).
 */
class AiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun complete(
        cfg: AiConfig,
        messages: List<Pair<String, String>>,
        schema: OutputSchema?,
        s: Strings,
    ): String = when (cfg.provider) {
        Provider.ANTHROPIC -> anthropic(cfg, messages, schema, s)
        else -> openAiCompatible(cfg, messages, schema, s)
    }

    // ---------------- OpenAI, Gemini, DeepSeek (OpenAI-compatible Chat Completions) ----------------

    private fun endpoint(p: Provider) = when (p) {
        Provider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
        Provider.DEEPSEEK -> "https://api.deepseek.com/chat/completions"
        else -> "https://api.openai.com/v1/chat/completions"
    }

    /** DeepSeek only supports JSON mode; others accept a strict JSON schema. */
    private fun supportsSchema(p: Provider) = p != Provider.DEEPSEEK

    private suspend fun openAiCompatible(
        cfg: AiConfig,
        messages: List<Pair<String, String>>,
        schema: OutputSchema?,
        s: Strings,
    ): String {
        if (schema == null) return chatCompletions(cfg, messages, null, s)
        if (!supportsSchema(cfg.provider)) return chatCompletions(cfg, withJsonInstruction(messages, schema), jsonMode(), s)
        return try {
            chatCompletions(cfg, messages, strictSchema(schema), s)
        } catch (e: BadRequest) {
            // The model/provider rejected the strict schema — retry in plain JSON mode with the schema in the prompt.
            chatCompletions(cfg, withJsonInstruction(messages, schema), jsonMode(), s)
        }
    }

    private class BadRequest(message: String) : Exception(message)

    private fun strictSchema(schema: OutputSchema) = buildJsonObject {
        put("type", "json_schema")
        putJsonObject("json_schema") {
            put("name", schema.name)
            put("strict", true)
            put("schema", schema.schema)
        }
    }

    private fun jsonMode() = buildJsonObject { put("type", "json_object") }

    private fun withJsonInstruction(messages: List<Pair<String, String>>, schema: OutputSchema): List<Pair<String, String>> {
        val i = messages.indexOfFirst { it.first == "system" }
        if (i < 0) return listOf("system" to Prompts.jsonInstruction(schema).trim()) + messages
        return messages.toMutableList().also { it[i] = "system" to it[i].second + Prompts.jsonInstruction(schema) }
    }

    private suspend fun chatCompletions(
        cfg: AiConfig,
        messages: List<Pair<String, String>>,
        responseFormat: JsonObject?,
        s: Strings,
    ): String {
        val p = cfg.provider
        val body = buildJsonObject {
            put("model", cfg.model)
            putJsonArray("messages") {
                messages.forEach { (role, content) ->
                    addJsonObject {
                        put("role", role)
                        put("content", content)
                    }
                }
            }
            if (responseFormat != null) put("response_format", responseFormat)
            // deepseek-chat stops at 4K output tokens by default — the explanation needs more
            if (p == Provider.DEEPSEEK) put("max_tokens", 8192)
        }
        val request = Request.Builder()
            .url(endpoint(p))
            .header("Authorization", "Bearer ${cfg.apiKey}")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val (code, text) = execute(request, p, s)
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull()
            ?.let { if (it is JsonArray) it.firstOrNull() else it }
            ?.let { runCatching { it.jsonObject }.getOrNull() }

        if (code !in 200..299) {
            val apiMsg = root?.get("error")?.let { err ->
                runCatching { err.jsonObject["message"]?.jsonPrimitive?.contentOrNull }.getOrNull()
            } ?: text.take(300)
            if (code == 400 && responseFormat?.get("type")?.jsonPrimitive?.contentOrNull == "json_schema") {
                throw BadRequest(apiMsg)
            }
            throw AiException(
                when (code) {
                    401, 403 -> s.errBadKey(p.brand) + if (code == 403) "\n$apiMsg" else ""
                    429 -> s.errRateLimit(p.brand) + "\n" + apiMsg
                    404 -> s.errModelNotFound + "\n" + apiMsg
                    else -> s.errServer(p.brand, code, apiMsg)
                }.trim()
            )
        }

        val choice = root?.get("choices")?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw AiException(s.errEmpty)
        val message = choice["message"]?.jsonObject
        val content = message?.get("content")?.jsonPrimitive?.contentOrNull
        val refusal = message?.get("refusal")?.jsonPrimitive?.contentOrNull
        val finish = choice["finish_reason"]?.jsonPrimitive?.contentOrNull

        if (finish == "length") throw AiException(s.errTooLong)
        if (content.isNullOrBlank()) throw AiException(refusal ?: s.errEmpty)
        return stripFences(content)
    }

    private suspend fun execute(request: Request, p: Provider, s: Strings): Pair<Int, String> =
        suspendCancellableCoroutine { cont ->
            val call = http.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        cont.resumeWithException(AiException(s.errNoConnection(p.brand, e.message ?: e.javaClass.simpleName)))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use { it.code to (it.body?.string() ?: "") }
                    } catch (e: IOException) {
                        if (cont.isActive) cont.resumeWithException(AiException("${s.errConnectionLost}: ${e.message}"))
                        return
                    }
                    if (cont.isActive) cont.resume(result)
                }
            })
        }

    // ---------------- Anthropic (official Java SDK) ----------------

    private var anthropicClient: Pair<String, AnthropicClient>? = null

    @Synchronized
    private fun anthropicFor(key: String): AnthropicClient {
        anthropicClient?.let { (k, c) -> if (k == key) return c }
        val c = AnthropicOkHttpClient.builder()
            .apiKey(key)
            .timeout(java.time.Duration.ofMinutes(5))
            .build()
        anthropicClient = key to c
        return c
    }

    private suspend fun anthropic(
        cfg: AiConfig,
        messages: List<Pair<String, String>>,
        schema: OutputSchema?,
        s: Strings,
    ): String {
        val builder = MessageCreateParams.builder()
            .model(cfg.model)
            .maxTokens(16000L)
        messages.filter { it.first == "system" }.joinToString("\n\n") { it.second }
            .takeIf { it.isNotBlank() }?.let { builder.system(it) }
        messages.filter { it.first != "system" }.forEach { (role, text) ->
            if (role == "assistant") builder.addAssistantMessage(text) else builder.addUserMessage(text)
        }
        if (schema != null) {
            builder.outputConfig(
                OutputConfig.builder()
                    .format(
                        JsonOutputFormat.builder()
                            .schema(
                                JsonOutputFormat.Schema.builder()
                                    .putAllAdditionalProperties(schema.schema.mapValues { toJsonValue(it.value) })
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
        }
        // Server-side fallback on refusal for the models that support it.
        if (cfg.model in FALLBACK_MODELS) {
            builder.putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
            builder.putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
        }

        val message = try {
            anthropicFor(cfg.apiKey).async().messages().create(builder.build()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw anthropicError(if (e is CompletionException) e.cause ?: e else e, s)
        }

        when (message.stopReason().map { it.toString() }.orElse("")) {
            "refusal" -> throw AiException(s.errRefused)
            "max_tokens" -> throw AiException(s.errTooLong)
        }
        val text = message.content().mapNotNull { block -> block.text().map { it.text() }.orElse(null) }.joinToString("")
        if (text.isBlank()) throw AiException(s.errEmpty)
        return stripFences(text)
    }

    private fun anthropicError(e: Throwable, s: Strings): AiException {
        val p = Provider.ANTHROPIC
        return when (e) {
            is UnauthorizedException -> AiException(s.errBadKey(p.brand))
            is RateLimitException -> AiException(s.errRateLimit(p.brand))
            is NotFoundException -> AiException(s.errModelNotFound)
            is AnthropicServiceException -> AiException(s.errServer(p.brand, e.statusCode(), e.message ?: ""))
            is AnthropicIoException -> AiException(s.errNoConnection(p.brand, e.message ?: e.javaClass.simpleName))
            else -> AiException(e.message ?: s.unknownError)
        }
    }

    private fun toJsonValue(e: JsonElement): JsonValue = JsonValue.from(toPlain(e))

    private fun toPlain(e: JsonElement): Any? = when (e) {
        is JsonNull -> null
        is JsonObject -> e.mapValues { toPlain(it.value) }
        is JsonArray -> e.map { toPlain(it) }
        is JsonPrimitive -> when {
            e.isString -> e.content
            e.booleanOrNull != null -> e.booleanOrNull
            e.longOrNull != null -> e.longOrNull
            else -> e.doubleOrNull
        }
    }

    /** Some models wrap JSON into ```json fences in JSON mode. */
    private fun stripFences(text: String): String {
        val t = text.trim()
        if (!t.startsWith("```")) return t
        return t.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }

    companion object {
        private val FALLBACK_MODELS = setOf("claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5", "claude-fable-5-2", "claude-fable-5-1")
    }
}
