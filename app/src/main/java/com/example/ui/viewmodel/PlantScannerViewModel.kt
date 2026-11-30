package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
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

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "isPlantOrProduce" to Schema.boolean(
                description = "True ONLY if the main subject in the image is a flower, plant, leaf, tree, fruit, vegetable, crop, or seedling. False for anything else (people, cars, electronics, furniture, animals, screenshots, walls, text, etc.)."
            ),
            "detectedSubject" to Schema.string(
                description = "Short Uzbek name of what is shown in the photo."
            ),
            "category" to Schema.string(
                description = "One of: Gul, O'simlik, Meva, Sabzavot, Daraxt, Boshqa"
            ),
            "healthStatus" to Schema.string(
                description = "Health/disease/pest status in Uzbek if isPlantOrProduce is true; empty string otherwise.",
                nullable = true
            ),
            "careAdvice" to Schema.string(
                description = "If isPlantOrProduce is true: practical Uzbek explanation of what plant/fruit it is, what is wrong if any, and exact care/fertilizer/treatment steps. If false: 'Bu boshqa narsa! Menga gul, o\\'simlik, meva va daraxt rasmini yuboring.'"
            ),
            "recommendedCategory" to Schema.string(
                description = "Optional AgroVet catalog category in Uzbek: O'g'itlar, Urug'lar, Ko'chatlar, Sug'orish, Texnika, Vet dori, or empty",
                nullable = true
            )
        ),
        optionalProperties = listOf("healthStatus", "recommendedCategory")
    )

    private val model by lazy {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = diagnosisSchema
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = config
        )
    }

    private val _uiState = MutableStateFlow<PlantScannerUiState>(PlantScannerUiState.Idle)
    val uiState: StateFlow<PlantScannerUiState> = _uiState.asStateFlow()

    fun resetResult() {
        _uiState.value = PlantScannerUiState.Idle
    }

    fun analyzeImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.value = PlantScannerUiState.Loading
            try {
                val preparedBitmap = withContext(Dispatchers.Default) {
                    scaleDownBitmap(bitmap, maxDim = 1024)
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

                val response = withTimeout(60_000L) {
                    model.generateContent(
                        content {
                            image(preparedBitmap)
                            text(promptText)
                        }
                    )
                }

                val jsonString = response.text
                if (jsonString.isNullOrBlank()) {
                    _uiState.value = PlantScannerUiState.Error("AI javobi bo'sh qaytdi. Qayta urinib ko'ring.")
                    return@launch
                }

                val json = JSONObject(jsonString)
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
                Log.e(TAG, "Firebase AI plant analysis failed", e)
                _uiState.value = PlantScannerUiState.Error(
                    e.localizedMessage ?: "Rasmni tahlil qilishda xatolik yuz berdi."
                )
            }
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
