package com.daddyssafety.core.data.remote

import com.daddyssafety.core.data.BuildConfig
import com.daddyssafety.core.firebase.FirebaseStatusProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Security validator ensuring only public Supabase URL/anon key enter Android builds.
 * Rejects cleartext URLs (outside localhost emulator) and accidentally embedded service_role keys.
 */
object SupabaseConfigValidator {
    fun validate(url: String, anonKey: String): Result<Pair<String, String>> = runCatching {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = anonKey.trim()
        require(cleanUrl.isNotBlank() && cleanKey.isNotBlank()) {
            "Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties (never the service_role key)."
        }
        val isLocalDev = cleanUrl.startsWith("http://127.0.0.1") || cleanUrl.startsWith("http://10.0.2.2")
        require(cleanUrl.startsWith("https://") || isLocalDev) {
            "SUPABASE_URL must use HTTPS."
        }
        require(!looksLikeServiceRoleKey(cleanKey)) {
            "Refusing to use a Supabase service_role/secret key in an Android app. Use the publishable anon key only."
        }
        cleanUrl to cleanKey
    }

    internal fun looksLikeServiceRoleKey(key: String): Boolean {
        if (key.startsWith("sb_secret_")) return true
        val parts = key.split('.')
        if (parts.size != 3) return false
        return runCatching {
            val payload = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
            payload.contains("\"service_role\"")
        }.getOrDefault(false)
    }

    fun extractErrorMessage(body: String, httpCode: Int): String {
        val parsed = runCatching {
            val obj = Json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonPrimitive?.content
                ?: obj["message"]?.jsonPrimitive?.content
                ?: obj["hint"]?.jsonPrimitive?.content
        }.getOrNull()
        return if (!parsed.isNullOrBlank()) parsed else "Request failed (HTTP $httpCode)."
    }
}

/**
 * Lightweight HTTPS client for the Hybrid Architecture:
 * • Reads authorized family data via Supabase PostgREST (RLS-enforced with Firebase JWT)
 * • Executes privileged mutations via Supabase Edge Functions (JWKS-verified with Firebase JWT)
 */
@Singleton
class SupabaseBackendClient @Inject constructor(
    private val firebaseStatusProvider: FirebaseStatusProvider
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun isConfigured(): Boolean =
        SupabaseConfigValidator.validate(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY).isSuccess

    suspend fun callFunction(
        functionName: String,
        payload: JsonObject
    ): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val (baseUrl, anonKey) = SupabaseConfigValidator
                .validate(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
                .getOrThrow()
            val idToken = fetchFirebaseIdToken()

            val request = Request.Builder()
                .url("$baseUrl/functions/v1/$functionName")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        SupabaseConfigValidator.extractErrorMessage(bodyText, response.code)
                    )
                }
                if (bodyText.isBlank()) JsonObject(emptyMap())
                else json.parseToJsonElement(bodyText).jsonObject
            }
        }
    }

    suspend fun queryArray(
        tableWithQuery: String
    ): Result<JsonArray> = withContext(Dispatchers.IO) {
        runCatching {
            val (baseUrl, anonKey) = SupabaseConfigValidator
                .validate(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
                .getOrThrow()
            val idToken = fetchFirebaseIdToken()

            val request = Request.Builder()
                .url("$baseUrl/rest/v1/$tableWithQuery")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("apikey", anonKey)
                .addHeader("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        SupabaseConfigValidator.extractErrorMessage(bodyText, response.code)
                    )
                }
                val parsed: JsonElement = if (bodyText.isBlank()) JsonArray(emptyList())
                else json.parseToJsonElement(bodyText)
                parsed.jsonArray
            }
        }
    }

    private suspend fun fetchFirebaseIdToken(): String {
        val auth = requireNotNull(firebaseStatusProvider.getAuthOrNull()) {
            "Firebase Authentication is not configured."
        }
        val user = requireNotNull(auth.currentUser) {
            "Sign in is required before contacting Supabase."
        }
        val tokenResult = user.getIdToken(false).await()
        return requireNotNull(tokenResult.token) {
            "Could not obtain Firebase ID token."
        }
    }
}
