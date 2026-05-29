package com.example.api

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class OptimizationResponse(
    val match_score: Int,
    val ats_matched_skills: List<String>,
    val missing_skills: List<String>,
    val optimized_resume: String,
    val optimized_cover_letter: String
)

object GeminiClient {
    private const val TAG = "GeminiClient"
    private val CONTENT_TYPE = "application/json; charset=utf-8".toMediaType()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun optimizeResume(
        apiKey: String,
        baseResume: String,
        jobTitle: String,
        company: String,
        jobDesc: String
    ): OptimizationResponse? {
        val model = "gemini-3.5-flash"
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val prompt = """
            You are a senior ATS-compliant career coach and optimization engine. 
            Review the user's base resume and the target job description for:
            Company: $company
            Role: $jobTitle
            Target Job Description:
            $jobDesc
            
            Perform optimization based on the following strict constraints:
            Constraint 1 (Zero Hallucination): You must rewrite bullet points using ONLY the factual text, metrics, dates, and project backgrounds provided in the user's base resume. If a tool or keyword is requested in the JD but missing from the resume, DO NOT invent experience for it. Log it inside the "missing_skills" list and match existing skills inside the "ats_matched_skills" list.
            Constraint 2 (1-Page Plain Text Layout): Format the output resume strictly for ATS parsers. It must use a single-column linear layout, standard plain-text spacing anchors, and clear capital labels: PROFESSIONAL SUMMARY, TECHNICAL SKILLS, EXPERIENCE, PROJECTS, EDUCATION, CERTIFICATIONS. Contact blocks must be body text, not margins.
            Constraint 3 (Cover Letter): Generate a matching corporate business-style text block cover letter following standard executive layouts (Date, Company name, Subject, Dear Hiring Team, clean concise body focus, Sincerely).
            
            Base Resume:
            $baseResume
        """.trimIndent()

        // Create the JSON payload requesting structured output
        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("responseSchema", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject().apply {
                        put("match_score", JSONObject().apply {
                            put("type", "INTEGER")
                            put("description", "An integer Match Score between 0 and 100 based on keyword alignment.")
                        })
                        put("ats_matched_skills", JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().apply { put("type", "STRING") })
                            put("description", "List of critical tools/skills requested in the JD that are found in the resume.")
                        })
                        put("missing_skills", JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().apply { put("type", "STRING") })
                            put("description", "List of tools/skills requested in the JD that are missing from the resume. Strictly do not hallucinate experience for these.")
                        })
                        put("optimized_resume", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "A perfectly optimized plain-text ATS resume using only the factual experiences from base resume.")
                        })
                        put("optimized_cover_letter", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "A matching corporate cover letter.")
                        })
                    })
                    put("required", JSONArray().apply {
                        put("match_score")
                        put("ats_matched_skills")
                        put("missing_skills")
                        put("optimized_resume")
                        put("optimized_cover_letter")
                    })
                })
            })
        }

        val body = requestJson.toString().toRequestBody(CONTENT_TYPE)
        val request = Request.Builder()
            .url(endpoint)
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string() ?: ""
                    Log.e(TAG, "Request failed: Code: ${response.code} Msg: $err")
                    return null
                }
                val respStr = response.body?.string() ?: return null
                Log.d(TAG, "Received response: $respStr")
                val rootObj = JSONObject(respStr)
                val candidates = rootObj.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    if (content != null) {
                        val parts = content.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) {
                            val textPart = parts.getJSONObject(0).optString("text", "")
                            if (textPart.isNotEmpty()) {
                                return moshi.adapter(OptimizationResponse::class.java).fromJson(textPart)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Optimization call encountered an error", e)
        }
        return null
    }

    // Direct parser to extract key skills and experience from a raw file content
    suspend fun parseResumeContent(apiKey: String, rawContent: String): String? {
        val model = "gemini-3.5-flash"
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val prompt = """
            You are an expert resume parsing tool. Systematically extract key skills, experiences, projects, and education from the raw text provided below.
            Format it EXACTLY according to this clean plain text structure:
            
            PROFESSIONAL SUMMARY
            [Generate a clean summary based on findings]
            
            SKILLS
            [A structured categorised bullet list of skills found]
            
            EXPERIENCE
            [Company, Role, Dates, and Bullet achievements verbatim]
            
            PROJECTS
            [Project Titles, Technologies, and Bullet achievements verbatim]
            
            EDUCATION
            [College, Degree, CGPA or Dates]
            
            CERTIFICATIONS
            [Bullet list of certifications]
            
            Original Text to Parse:
            $rawContent
        """.trimIndent()

        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
        }

        val body = requestJson.toString().toRequestBody(CONTENT_TYPE)
        val request = Request.Builder()
            .url(endpoint)
            .post(body)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val respStr = response.body?.string() ?: return null
                val rootObj = JSONObject(respStr)
                val candidates = rootObj.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        parts.getJSONObject(0).optString("text", "")
                    } else null
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Parsing resume failed", e)
            null
        }
    }
}
