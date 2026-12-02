package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max

private const val TAG = "PlantScannerVM"
private const val AI_MAX_DIM = 1600               // rasmning eng uzun tomoni (px)
private const val AI_MAX_UPLOAD_BYTES = 1_500_000 // yuboriladigan JPEG ~1.5 MB dan oshmasin
private const val AI_TOTAL_TIMEOUT_MS = 180_000L  // butun tahlil uchun 3 daqiqa

data class PlantDiagnosisResult(
    val isPlantOrProduce: Boolean,
    val detectedSubject: String,
    val category: String,
    val healthStatus: String,
    val careAdvice: String,
    val recommendedCategory: String
)

sealed interface PlantScannerUiState {
    data object Idle : PlantScannerUiState
    data object Loading : PlantScannerUiState
    data class Success(val result: PlantDiagnosisResult) : PlantScannerUiState
    data class Error(val message: String) : PlantScannerUiState
}

class PlantScannerViewModel : ViewModel() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    private val _uiState = MutableStateFlow<PlantScannerUiState>(PlantScannerUiState.Idle)
    val uiState: StateFlow<PlantScannerUiState> = _uiState.asStateFlow()

    fun resetResult() {
        _uiState.value = PlantScannerUiState.Idle
    }

    fun analyzeImage(bitmap: Bitmap) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
            .takeUnless { it == "GEMINI_API_KEY_DEFAULT_VALUE" }
            .orEmpty()
        if (apiKey.isEmpty()) {
            _uiState.value = PlantScannerUiState.Error(
                "Gemini API kaliti kiritilmagan. AI Studio Secrets (yoki GitHub Secrets) bo'limida GEMINI_API_KEY ni kiriting."
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = PlantScannerUiState.Loading
            try {
                val base64Jpeg = withContext(Dispatchers.Default) {
                    prepareJpegBase64(bitmap)
                }

                val promptText = """
                    Sen AligarAgroVet ilovasining aqlli agronom va botanik mutaxassisisan.
                    Rasmni diqqat bilan tekshir va faqat JSON obyekt qaytar:
                    1. Agar rasmda gul, o'simlik, barg, ko'chat, daraxt, meva yoki sabzavot bo'lmasa (masalan: odam, mashina, telefon, xona, gilam, kabel, hayvon, kiyim, yozuv yoki boshqa narsa bo'lsa), isPlantOrProduce = false qil, category = "Boshqa", careAdvice = "Bu boshqa narsa! Menga gul, o'simlik, meva va daraxt rasmini yuboring." deb qaytar.
                    2. Agar rasmda gul, o'simlik, meva, sabzavot yoki daraxt bo'lsa, isPlantOrProduce = true qil:
                       - detectedSubject: o'zbek tilida aniq nomi (masalan: "Atirgul", "Pomidor ko'chati", "Olma daraxti bargi").
                       - category: Gul, O'simlik, Meva, Sabzavot yoki Daraxt dan biri.
                       - healthStatus: sog'lommi yoki kasallik/zararkunanda/o'g'it yetishmovchiligi bormi (o'zbek tilida qisqa).
                       - careAdvice: o'zbek tilida tushunarli maslahat — nima ekanligi, qanday parvarish qilish, sug'orish, o'g'itlash yoki kasallikka qarshi nima qilish kerakligi.
                       - recommendedCategory: agar mos kelsa quyidagilardan birini yoz: "O'g'itlar", "Urug'lar", "Ko'chatlar", "Sug'orish", "Texnika", aks holda bo'sh qoldir.
                    JSON maydonlari: isPlantOrProduce (boolean), detectedSubject (string), category (string), healthStatus (string), careAdvice (string), recommendedCategory (string).
                """.trimIndent()

                val responseJsonText = withTimeout(AI_TOTAL_TIMEOUT_MS) {
                    callGeminiVisionApi(apiKey = apiKey, base64Jpeg = base64Jpeg, prompt = promptText)
                }

                val cleanJson = extractJsonObjectString(responseJsonText)
                val json = JSONObject(cleanJson)
                val isPlant = json.optBoolean("isPlantOrProduce", false)
                val detected = json.optString("detectedSubject", "").trim()
                val category = json.optString("category", if (isPlant) "O'simlik" else "Boshqa").trim()
                val health = json.optString("healthStatus", "").trim()
                val rawAdvice = json.optString("careAdvice", "").trim()
                val recCategory = json.optString("recommendedCategory", "").trim()

                val finalAdvice = if (!isPlant) {
                    "Bu boshqa narsa! Menga gul, o'simlik, meva va daraxt rasmini yuboring."
                } else {
                    rawAdvice.ifBlank { "O'simlik aniqlandi. Muntazam sug'orish va parvarish tavsiya etiladi." }
                }

                _uiState.value = PlantScannerUiState.Success(
                    PlantDiagnosisResult(
                        isPlantOrProduce = isPlant,
                        detectedSubject = detected.ifBlank { if (isPlant) "O'simlik" else "Boshqa obyekt" },
                        category = category,
                        healthStatus = health,
                        careAdvice = finalAdvice,
                        recommendedCategory = recCategory
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Plant analysis timed out", e)
                _uiState.value = PlantScannerUiState.Error(
                    "Tahlil vaqti tugadi (3 daqiqa). Internetni tekshirib qayta urinib ko'ring."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini REST plant analysis failed", e)
                _uiState.value = PlantScannerUiState.Error(
                    e.localizedMessage ?: "Rasmni tahlil qilishda xatolik yuz berdi."
                )
            }
        }
    }

    private suspend fun callGeminiVisionApi(
        apiKey: String,
        base64Jpeg: String,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        val candidateQueue = ArrayDeque(
            listOf(
                "gemini-3.8-flash",
                "gemini-2.5-flash",
                "gemini-2.0-flash"
            )
        )
        val attemptedModels = mutableSetOf<String>()
        var lastError: IllegalStateException? = null

        while (candidateQueue.isNotEmpty()) {
            val modelId = candidateQueue.removeFirst().removePrefix("models/").trim()
            if (modelId.isBlank() || !attemptedModels.add(modelId)) continue

            val result = executeGenerateContent(
                modelId = modelId,
                apiKey = apiKey,
                base64Jpeg = base64Jpeg,
                prompt = prompt,
                includeSchema = true
            )
            if (result.isSuccess) {
                return@withContext result.getOrThrow()
            }

            val err = result.exceptionOrNull()
            val errMsg = err?.message.orEmpty()
            Log.w(TAG, "Model $modelId failed: $errMsg")

            // If responseSchema caused a 400 error on this model, retry same model without schema
            if (errMsg.contains("schema", ignoreCase = true) ||
                errMsg.contains("generationConfig", ignoreCase = true)
            ) {
                val retryNoSchema = executeGenerateContent(
                    modelId = modelId,
                    apiKey = apiKey,
                    base64Jpeg = base64Jpeg,
                    prompt = prompt,
                    includeSchema = false
                )
                if (retryNoSchema.isSuccess) {
                    return@withContext retryNoSchema.getOrThrow()
                }
            }

            // If API explicitly suggests a newer model (e.g. "use models/gemini-3.8-flash"), enqueue it next
            val suggested = Regex("""use\s+models/([a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
                .find(errMsg)
                ?.groupValues
                ?.getOrNull(1)
            if (!suggested.isNullOrBlank() && suggested !in attemptedModels) {
                candidateQueue.addFirst(suggested)
            }

            val isModelUnavailable = errMsg.contains("no longer available", ignoreCase = true) ||
                errMsg.contains("not found", ignoreCase = true) ||
                errMsg.contains("not supported", ignoreCase = true) ||
                errMsg.contains("deprecated", ignoreCase = true)

            lastError = IllegalStateException(mapFriendlyErrorMessage(errMsg))
            if (!isModelUnavailable) {
                throw lastError
            }
        }

        throw (lastError ?: IllegalStateException("AI modeliga ulanib bo'lmadi. API kalitini tekshiring."))
    }

    private fun executeGenerateContent(
        modelId: String,
        apiKey: String,
        base64Jpeg: String,
        prompt: String,
        includeSchema: Boolean
    ): Result<String> {
        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("isPlantOrProduce", JSONObject().put("type", "BOOLEAN"))
                    put("detectedSubject", JSONObject().put("type", "STRING"))
                    put("category", JSONObject().put("type", "STRING"))
                    put("healthStatus", JSONObject().put("type", "STRING"))
                    put("careAdvice", JSONObject().put("type", "STRING"))
                    put("recommendedCategory", JSONObject().put("type", "STRING"))
                }
            )
            put(
                "required",
                JSONArray().apply {
                    put("isPlantOrProduce")
                    put("detectedSubject")
                    put("category")
                    put("careAdvice")
                }
            )
        }

        val generationConfig = JSONObject().put("responseMimeType", "application/json").apply {
            if (includeSchema) {
                put("responseSchema", schema)
            }
        }

        val requestPayload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put(
                            "parts",
                            JSONArray()
                                .put(JSONObject().put("text", prompt))
                                .put(
                                    JSONObject().put(
                                        "inline_data",
                                        JSONObject()
                                            .put("mime_type", "image/jpeg")
                                            .put("data", base64Jpeg)
                                    )
                                )
                        )
                    }
                )
            )
            put("generationConfig", generationConfig)
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
        val body = requestPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                    return Result.failure(
                        IllegalStateException(
                            apiMsg ?: "Gemini API xatosi (${response.code})."
                        )
                    )
                }
                val root = JSONObject(rawBody)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("AI javobi bo'sh qaytdi. Qayta urinib ko'ring."))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapFriendlyErrorMessage(raw: String): String {
        return when {
            raw.contains("API key not valid", ignoreCase = true) ||
                raw.contains("API_KEY_INVALID", ignoreCase = true) ||
                raw.contains("403") || raw.contains("401") ->
                "Gemini API kaliti yaroqsiz yoki ruxsati yo'q. Google AI Studio'dan yangi API kalit olib, Secrets bo'limidagi GEMINI_API_KEY ni yangilang."
            raw.contains("429") || raw.contains("quota", ignoreCase = true) || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ->
                "Gemini API so'rov limiti tugagan (429). Biroz kutib qayta urinib ko'ring yoki API kalitingiz limitini tekshiring."
            else -> raw.ifBlank { "Rasmni tahlil qilishda xatolik yuz berdi." }
        }
    }

    private fun extractJsonObjectString(raw: String): String {
        val trimmed = raw.trim()
        val unfenced = trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = unfenced.indexOf('{')
        val end = unfenced.lastIndexOf('}')
        return if (start >= 0 && end > start) unfenced.substring(start, end + 1) else unfenced
    }

    /** Rasmni ~1.5 MB gacha siqadi: avval sifatni, keyin o'lchamni kamaytiradi. */
    private fun prepareJpegBase64(bitmap: Bitmap): String {
        var dim = AI_MAX_DIM
        var quality = 85
        var bytes: ByteArray
        while (true) {
            val prepared = scaleDownBitmap(bitmap, dim)
            val out = ByteArrayOutputStream()
            prepared.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            if (bytes.size <= AI_MAX_UPLOAD_BYTES) break
            if (quality > 60) {
                quality -= 10
            } else if (dim > 800) {
                dim = (dim * 0.8f).toInt()
            } else {
                break
            }
        }
        Log.d(TAG, "AI upload size: ${bytes.size / 1024} KB")
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim || source.width <= 0 || source.height <= 0) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
