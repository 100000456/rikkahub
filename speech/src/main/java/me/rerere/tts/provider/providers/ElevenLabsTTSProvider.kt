package me.rerere.tts.provider.providers

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import me.rerere.tts.model.AudioChunk
import me.rerere.tts.model.AudioFormat
import me.rerere.tts.model.TTSRequest
import me.rerere.tts.provider.TTSProvider
import me.rerere.tts.provider.TTSProviderException
import me.rerere.tts.provider.TTSProviderSetting
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "ElevenLabsTTSProvider"

class ElevenLabsTTSProvider : TTSProvider<TTSProviderSetting.ElevenLabs> {
    private val httpClient = OkHttpClient.Builder()
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /**
     * 地址拼接。橘瓣那边填的地址自带 /v1（https://api.elevenlabs.io/v1），
     * 这里再硬拼一个 /v1 就变成 /v1/v1/... 返回 404。
     * 所以地址末尾已经有 /v1 就不再补。
     */
    private fun buildUrl(baseUrl: String, voiceId: String): String {
        val base = baseUrl.trim().trimEnd('/')
        val root = if (base.endsWith("/v1")) base else "$base/v1"
        return "$root/text-to-speech/$voiceId?output_format=mp3_44100_128"
    }

    override fun generateSpeech(
        context: Context,
        providerSetting: TTSProviderSetting.ElevenLabs,
        request: TTSRequest
    ): Flow<AudioChunk> = flow {
        val stability = providerSetting.stability.coerceIn(0f, 1f)
        val similarityBoost = providerSetting.similarityBoost.coerceIn(0f, 1f)

        val requestBody = JSONObject().apply {
            put("text", request.text)
            put("model_id", providerSetting.model)
            put("voice_settings", JSONObject().apply {
                put("stability", stability.toDouble())
                put("similarity_boost", similarityBoost.toDouble())
            })
        }

        val url = buildUrl(providerSetting.baseUrl, providerSetting.voiceId)
        Log.i(TAG, "generateSpeech: url=$url, model=${providerSetting.model}")

        val httpRequest = Request.Builder()
            .url(url)
            .addHeader("xi-api-key", providerSetting.apiKey)
            .addHeader("Content-Type", "application/json")
            .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = httpClient.newCall(httpRequest).execute()

        if (!response.isSuccessful) {
            val errorBody = runCatching { response.body?.string() }.getOrNull()
            Log.e(TAG, "generateSpeech: ${response.code} ${response.message} $errorBody")
            throw TTSProviderException(
                message = "ElevenLabs TTS request failed: ${response.code} ${response.message}",
                statusCode = response.code
            )
        }

        val audioData = response.body.bytes()

        emit(
            AudioChunk(
                data = audioData,
                format = AudioFormat.MP3,
                isLast = true,
                metadata = mapOf(
                    "provider" to "elevenlabs",
                    "model" to providerSetting.model,
                    "voiceId" to providerSetting.voiceId
                )
            )
        )
    }
}
