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
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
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
                    val prepared = scaleDownBitmap(bitmap, maxDim = 1024)
                    val out = ByteArrayOutputStream()
                    prepared.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }

                val promptText = """
                    Sen AligarAgroVet ilovasining aqlli agronom va botanik mutaxassisisan.
                    Rasmni diqqat bilan tekshir:
                    1. Agar rasmda gul, o'simlik, barg, ko'chat, daraxt, meva yoki sabzavot bo'lmasa (masalan: odam, mashina, telefon, xona, hayvon, kiyim, yozuv yoki boshqa narsa bo'lsa), isPlantOrProduce = false qil, category = "Boshqa", careAdvice = "Bu boshqa narsa! Menga gul, o'simlik, meva va daraxt rasmini yuboring." deb qaytar.
                    2. Agar rasmda gul, o'simlik, meva, sabzavot yoki daraxt bo'lsa, isPlantOrProduce = true qil:
                       - detectedSubject: o'zbek tilida aniq nomi (masalan: "Atirgul", "Pomidor ko'chati", "Olma daraxti bargi").
                       - category: Gul, O'simlik, Meva, Sabzavot yoki Daraxt dan biri.
                       - healthStatus: sog'lommi yoki kasallik/zararkunanda/o'g'it yetishmovchiligi bormi (o'zbek tilida qisqa).
                       - careAdvice: o'zbek tilida tushunarli maslahat — nima ekanligi, qanday parvarish qilish, sug'orish, o'g'itlash yoki kasallikka qarshi nima qilish kerakligi.
                       - recommendedCategory: agar mos kelsa quyidagilardan birini yoz: "O'g'itlar", "Urug'lar", "Ko'chatlar", "Sug'orish", "Texnika", aks holda bo'sh qoldir.
                """.trimIndent()

                val responseJsonText = withTimeout(60_000L) {
                    callGeminiVisionApi(apiKey = apiKey, base64Jpeg = base64Jpeg, prompt = promptText)
                }

                val json = JSONObject(responseJsonText)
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
                    "Tahlil vaqti tugadi (60 soniya). Internetni tekshirib qayta urinib ko'ring."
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
            put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", schema)
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val body = requestPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiMsg = runCatching {
                    JSONObject(rawBody).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                throw IllegalStateException(
                    apiMsg ?: "Gemini API xatosi (${response.code}). API kalitini tekshiring."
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
                throw IllegalStateException("AI javobi bo'sh qaytdi. Qayta urinib ko'ring.")
            }
            text
        }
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
