package com.chronoflip.app.phase3

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URI
import java.util.Base64

/** Minimal Supabase PostgREST adapter. Pass a current user access token; never pass service-role keys. */
class SupabaseBackupGateway(
    projectUrl: String,
    private val anonKey: String,
    private val accessToken: () -> String?,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000
) : CloudBackupGateway {
    private val baseUrl = projectUrl.trim().also { raw ->
        require(anonKey.isNotBlank() && anonKey.none(Char::isWhitespace)) { "A valid Supabase publishable/anon key is required" }
        val parsed = runCatching { URI(raw) }.getOrElse { throw IllegalArgumentException("Invalid Supabase project URL") }
        require(parsed.scheme.equals("https", ignoreCase = true)) { "Supabase URL must use HTTPS" }
        require(!parsed.host.isNullOrBlank() && parsed.userInfo == null) { "Supabase URL must contain a host and no embedded credentials" }
        require(parsed.rawPath.isNullOrEmpty() || parsed.rawPath == "/") { "Use the Supabase project root URL, without a path" }
        require(parsed.rawQuery == null && parsed.rawFragment == null) { "Supabase URL must not contain query or fragment data" }
    }.trimEnd('/')

    override suspend fun upload(encryptedPayload: ByteArray): CloudBackupResult = withContext(Dispatchers.IO) {
        if (!EncryptedBackup.isEncryptedEnvelope(encryptedPayload)) {
            return@withContext CloudBackupResult.Failure(FailureReason.REMOTE_REJECTED)
        }
        request("POST", "?on_conflict=user_id", encryptedPayload, upsert = true)
    }

    override suspend fun download(): ByteArray? = withContext(Dispatchers.IO) {
        val token = accessToken()?.takeIf { it.isNotBlank() }
            ?: throw BackupGatewayException(FailureReason.AUTH_REQUIRED, "Sign in is required")
        val uid = fetchUserId(token)
        val connection = open("GET", "?select=payload&user_id=eq.$uid&limit=1", token)
        try {
            val status = connection.responseCode
            if (status == 404) return@withContext null
            val body = readBody(connection, status)
            if (status !in 200..299) throw BackupGatewayException(mapFailure(status), "Backup download failed ($status)")
            val rows = org.json.JSONArray(body)
            if (rows.length() == 0) null else {
                val envelope = Base64.getDecoder().decode(rows.getJSONObject(0).getString("payload"))
                if (!EncryptedBackup.isEncryptedEnvelope(envelope)) {
                    throw BackupGatewayException(FailureReason.REMOTE_REJECTED, "Remote backup is not a valid encrypted ChronoFlip archive")
                }
                envelope
            }
        } finally { connection.disconnect() }
    }

    private suspend fun request(method: String, query: String, payload: ByteArray, upsert: Boolean): CloudBackupResult {
        val token = accessToken()?.takeIf { it.isNotBlank() }
            ?: return CloudBackupResult.Failure(FailureReason.AUTH_REQUIRED)
        return try {
            val uid = fetchUserId(token)
            val json = JSONObject().put("user_id", uid)
                .put("payload", Base64.getEncoder().encodeToString(payload))
                .put("updated_at", java.time.Instant.now().toString())
            val connection = open(method, query, token).apply {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (upsert) setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            }
            try {
                connection.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                if (status !in 200..299) { readBody(connection, status); CloudBackupResult.Failure(mapFailure(status)) }
                else CloudBackupResult.Success(System.currentTimeMillis().toString())
            } finally { connection.disconnect() }
        } catch (e: BackupGatewayException) {
            CloudBackupResult.Failure(e.reason)
        } catch (_: Exception) {
            CloudBackupResult.Failure(FailureReason.NETWORK_UNAVAILABLE)
        }
    }

    private fun fetchUserId(token: String): String {
        val c = open("GET", "/auth/v1/user", token)
        try {
            val status = c.responseCode
            val body = readBody(c, status)
            if (status !in 200..299) throw BackupGatewayException(mapFailure(status), "Authentication check failed")
            return JSONObject(body).getString("id")
        } finally { c.disconnect() }
    }

    private fun open(method: String, path: String, token: String): HttpURLConnection =
        (URL(baseUrl + if (path.startsWith("/auth")) path else "/rest/v1/user_backups$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }

    private fun readBody(c: HttpURLConnection, status: Int): String {
        val stream = if (status in 200..299) c.inputStream else c.errorStream
        if (stream == null) return ""
        return stream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > 120L * 1024 * 1024) throw BackupGatewayException(FailureReason.REMOTE_REJECTED, "Remote response exceeds the backup size limit")
                out.write(buffer, 0, count)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    private fun mapFailure(status: Int): FailureReason = when (status) {
        401, 403 -> FailureReason.AUTH_REQUIRED
        400, 404, 409, 413, 422 -> FailureReason.REMOTE_REJECTED
        else -> FailureReason.NETWORK_UNAVAILABLE
    }
}

class BackupGatewayException(val reason: FailureReason, message: String) : Exception(message)
