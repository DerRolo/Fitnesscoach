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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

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

class GitHubException(val code: Int, message: String) : IOException(message)

class GitHubClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    // ---------------- Git-Data-API für den Sync ----------------

    private fun call(token: String, method: String, url: String, body: JsonObject? = null): JsonObject? {
        val b = Request.Builder().url("https://api.github.com/$url")
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        val rb = body?.toString()?.toRequestBody(jsonType)
        when (method) {
            "GET" -> b.get()
            "POST" -> b.post(rb!!)
            "PATCH" -> b.patch(rb!!)
            "PUT" -> b.put(rb!!)
        }
        http.newCall(b.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (r.code == 409 || r.code == 404) return null
            if (!r.isSuccessful) throw GitHubException(r.code, "GitHub ${r.code}: ${text.take(200)}")
            return json.parseToJsonElement(text) as? JsonObject
        }
    }

    fun defaultBranch(repo: String, token: String): String =
        call(token, "GET", "repos/$repo")?.get("default_branch")?.jsonPrimitive?.contentOrNull ?: "main"

    /** SHA des Branch-Kopfes oder null bei leerem Repo. */
    fun headSha(repo: String, token: String, branch: String): String? =
        call(token, "GET", "repos/$repo/git/ref/heads/$branch")?.get("object")?.jsonObject?.get("sha")?.jsonPrimitive?.contentOrNull

    /** Leeres Repo initialisieren (erster Commit über die Contents-API). */
    fun initRepo(repo: String, token: String, path: String, content: String) {
        call(token, "PUT", "repos/$repo/contents/$path", buildJsonObject {
            put("message", "Fitnesscoach: Datenbank angelegt")
            put("content", Base64.getEncoder().encodeToString(content.toByteArray()))
        }) ?: throw GitHubException(404, "Repo nicht gefunden")
    }

    /** path → blob-sha des aktuellen Stands. */
    fun tree(repo: String, token: String, commitSha: String): Map<String, String> {
        val commit = call(token, "GET", "repos/$repo/git/commits/$commitSha") ?: return emptyMap()
        val treeSha = commit["tree"]?.jsonObject?.get("sha")?.jsonPrimitive?.contentOrNull ?: return emptyMap()
        val tree = call(token, "GET", "repos/$repo/git/trees/$treeSha?recursive=1") ?: return emptyMap()
        return (tree["tree"] as? JsonArray).orEmpty().mapNotNull { e ->
            val o = e.jsonObject
            if (o["type"]?.jsonPrimitive?.contentOrNull != "blob") null
            else (o["path"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null) to (o["sha"]?.jsonPrimitive?.contentOrNull ?: "")
        }.toMap()
    }

    fun blob(repo: String, token: String, sha: String): String {
        val o = call(token, "GET", "repos/$repo/git/blobs/$sha") ?: throw GitHubException(404, "Blob fehlt")
        val b64 = o["content"]?.jsonPrimitive?.contentOrNull.orEmpty().replace("\n", "").replace("\r", "")
        return String(Base64.getMimeDecoder().decode(b64))
    }

    /** Alle Dateien in einem Commit hochladen; gibt den neuen Commit-SHA zurück. */
    fun commitFiles(repo: String, token: String, branch: String, headSha: String, files: Map<String, String>, message: String, deletions: Collection<String> = emptyList()): String {
        val baseTree = call(token, "GET", "repos/$repo/git/commits/$headSha")?.get("tree")?.jsonObject?.get("sha")?.jsonPrimitive?.contentOrNull
            ?: throw GitHubException(404, "Commit fehlt")
        val newTree = call(token, "POST", "repos/$repo/git/trees", buildJsonObject {
            put("base_tree", baseTree)
            put("tree", buildJsonArray {
                files.forEach { (path, content) ->
                    add(buildJsonObject { put("path", path); put("mode", "100644"); put("type", "blob"); put("content", content) })
                }
                // sha = null entfernt die Datei aus dem Baum (bleibt in der Git-Historie)
                deletions.forEach { path ->
                    add(buildJsonObject { put("path", path); put("mode", "100644"); put("type", "blob"); put("sha", null as String?) })
                }
            })
        })?.get("sha")?.jsonPrimitive?.contentOrNull ?: throw GitHubException(500, "Tree fehlgeschlagen")
        val commit = call(token, "POST", "repos/$repo/git/commits", buildJsonObject {
            put("message", message)
            put("tree", newTree)
            put("parents", buildJsonArray { add(JsonPrimitive(headSha)) })
        })?.get("sha")?.jsonPrimitive?.contentOrNull ?: throw GitHubException(500, "Commit fehlgeschlagen")
        call(token, "PATCH", "repos/$repo/git/refs/heads/$branch", buildJsonObject { put("sha", commit) })
            ?: throw GitHubException(409, "Branch-Update fehlgeschlagen")
        return commit
    }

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
