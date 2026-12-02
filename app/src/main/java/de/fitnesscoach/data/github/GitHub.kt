package de.fitnesscoach.data.github

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/** Token verschlüsselt speichern (Android Keystore). Nie loggen. */
class TokenStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context, "secure_prefs",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var token: String?
        get() = prefs.getString("gh_token", null)
        set(v) {
            prefs.edit().apply { if (v == null) remove("gh_token") else putString("gh_token", v) }.apply()
        }

    fun masked(): String = token?.takeLast(4)?.let { "••••$it" } ?: ""
}

enum class RepoCheck { OK, NOT_PRIVATE, NOT_FOUND, UNAUTHORIZED, NETWORK }

class GitHubClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Prüft, ob das Daten-Repo mit dem Token erreichbar und privat ist. */
    suspend fun checkRepo(repo: String, token: String): RepoCheck = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("https://api.github.com/repos/${repo.trim()}")
                .header("Authorization", "Bearer ${token.trim()}")
                .header("Accept", "application/vnd.github+json")
                .build()
            http.newCall(req).execute().use { r ->
                when (r.code) {
                    200 -> {
                        val obj = json.parseToJsonElement(r.body?.string().orEmpty()) as JsonObject
                        if (obj["private"]?.jsonPrimitive?.booleanOrNull == true) RepoCheck.OK else RepoCheck.NOT_PRIVATE
                    }
                    401, 403 -> RepoCheck.UNAUTHORIZED
                    else -> RepoCheck.NOT_FOUND
                }
            }
        }.getOrDefault(RepoCheck.NETWORK)
    }
}
