package com.example.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

object GeminiImageClient {

    private const val MODEL_NAME = "gemini-2.5-flash-image"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateOrEditImage(
        prompt: String,
        baseImage: Bitmap? = null,
        aspectRatio: String = "1:1"
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isNullOrBlank() || apiKey == "MY_GEMINI_API_KEY") {
                throw IllegalStateException("Gemini API key is not configured. Please set GEMINI_API_KEY in the AI Studio Secrets panel.")
            }

            val partsArray = JSONArray()

            // If editing an existing image, pass the base image as inlineData
            if (baseImage != null) {
                val stream = ByteArrayOutputStream()
                baseImage.compress(Bitmap.CompressFormat.PNG, 95, stream)
                val base64Data = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

                val imagePart = JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/png")
                        put("data", base64Data)
                    })
                }
                partsArray.put(imagePart)
            }

            // Text prompt instruction
            partsArray.put(JSONObject().put("text", prompt))

            val contentObj = JSONObject().apply {
                put("parts", partsArray)
            }

            val contentsArray = JSONArray().apply {
                put(contentObj)
            }

            val imageConfig = JSONObject().apply {
                put("aspectRatio", aspectRatio)
            }

            val generationConfig = JSONObject().apply {
                put("imageConfig", imageConfig)
                val modalities = JSONArray().apply {
                    put("TEXT")
                    put("IMAGE")
                }
                put("responseModalities", modalities)
            }

            val requestJson = JSONObject().apply {
                put("contents", contentsArray)
                put("generationConfig", generationConfig)
            }

            val url = "$BASE_URL/$MODEL_NAME:generateContent?key=$apiKey"
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestJson.toString().toRequestBody(mediaType)

            val httpRequest = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val response = client.newCall(httpRequest).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errMsg = try {
                    val errorJson = JSONObject(responseBody)
                    errorJson.optJSONObject("error")?.optString("message") ?: "HTTP ${response.code}"
                } catch (e: Exception) {
                    "HTTP ${response.code}: $responseBody"
                }
                throw RuntimeException("Gemini generation failed: $errMsg")
            }

            val parsedResponse = JSONObject(responseBody)
            val candidates = parsedResponse.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                throw RuntimeException("No candidate returned from Gemini model")
            }

            val firstCandidate = candidates.getJSONObject(0)
            val content = firstCandidate.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
                ?: throw RuntimeException("No parts returned in Gemini response")

            var resultBitmap: Bitmap? = null
            var responseText = ""

            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                if (part.has("inlineData")) {
                    val inlineData = part.getJSONObject("inlineData")
                    val data = inlineData.getString("data")
                    val imageBytes = Base64.decode(data, Base64.DEFAULT)
                    resultBitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                    break
                } else if (part.has("text")) {
                    responseText = part.getString("text")
                }
            }

            resultBitmap ?: throw RuntimeException(
                if (responseText.isNotBlank()) "Model returned text instead of image: $responseText"
                else "No image data found in response"
            )
        }
    }
}
