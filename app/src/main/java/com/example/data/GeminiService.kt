package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val BASE_URL = "https://generativelanguage.googleapis.com"
    private const val MODEL_NAME = "gemini-3.5-flash"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun getWeatherAdvice(
        cityName: String,
        temp: Float,
        condition: String,
        humidity: Int,
        windSpeed: Float
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "💡 Tip: Set your GEMINI_API_KEY in the AI Studio Secrets panel to enable real-time atmospheric styling & travel packing suggestions directly from Gemini."
        }

        val prompt = """
            Provide a short, incredibly creative, and visual weather advisor review for the city of $cityName ($temp°C, $condition, $humidity% Humidity, $windSpeed km/h Wind).
            
            Write EXACTLY three paragraphs formatted beautifully without headers or listing bullets:
            
            Paragraph 1: Atmospheric mood & visual description of the sky (e.g. "Tokyo wears a silver drape of clouds today...").
            Paragraph 2: Practical activities & outfits advisor (e.g. "We recommend matching a structured light-grey trench coat and heading to a quiet bookstore...").
            Paragraph 3: An artistic weather analogy or fun local advice.
            
            Important: Absolute rule - DO NOT use markdown characters like asterisks (**), dashes, hashtags, or bullet lists! Keep it pure, flowy prose that renders elegantly on glassmorphic card overlays. Keep total text under 4-5 sentences across 3 brief parts.
        """.trimIndent()

        val jsonBody = JSONObject().apply {
            val contentsArr = JSONArray().apply {
                val contentObj = JSONObject().apply {
                    val partsArr = JSONArray().apply {
                        val partObj = JSONObject().apply {
                            put("text", prompt)
                        }
                        put(partObj)
                    }
                    put("parts", partsArr)
                }
                put(contentObj)
            }
            put("contents", contentsArr)
        }.toString()

        val requestBody = jsonBody.toRequestBody("application/json".toMediaType())
        val url = "$BASE_URL/v1beta/models/$MODEL_NAME:generateContent?key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext "Weather successfully loaded!\n\nNote: Gemini suggestions unavailable (Code ${response.code}). Check your API Key configuration in the AI Studio Secrets panel."
                }
                val bodyStr = response.body?.string() ?: return@withContext "Empty response answer."
                val responseJson = JSONObject(bodyStr)
                val candidates = responseJson.getJSONArray("candidates")
                val firstCandidate = candidates.getJSONObject(0)
                val responseContent = firstCandidate.getJSONObject("content")
                val parts = responseContent.getJSONArray("parts")
                val outcome = parts.getJSONObject(0).getString("text")
                outcome.trim()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            "⚠️ Weather details updated offline.\n\nAI organizer tips are currently offline. Make sure your internet connection and AI Studio Secrets environment are set up."
        }
    }
}
