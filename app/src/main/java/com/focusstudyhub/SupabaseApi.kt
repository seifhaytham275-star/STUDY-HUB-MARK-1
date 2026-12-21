package com.focusstudyhub

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class UserSession(val accessToken: String, val refreshToken: String, val email: String, val userId: String)

object SupabaseApi {
    private var appContext: Context? = null
    fun init(context: Context) { appContext = context.applicationContext }

    fun readSession(): UserSession? {
        val p = appContext?.getSharedPreferences("focus_session", Context.MODE_PRIVATE) ?: return null
        val token = p.getString("access", null) ?: return null
        return UserSession(token, p.getString("refresh", "").orEmpty(), p.getString("email", "").orEmpty(), p.getString("uid", "").orEmpty())
    }

    private fun saveSession(s: UserSession) {
        appContext?.getSharedPreferences("focus_session", Context.MODE_PRIVATE)?.edit()
            ?.putString("access", s.accessToken)?.putString("refresh", s.refreshToken)
            ?.putString("email", s.email)?.putString("uid", s.userId)?.apply()
    }

    private fun clearSession() {
        appContext?.getSharedPreferences("focus_session", Context.MODE_PRIVATE)?.edit()?.clear()?.apply()
    }

    private fun request(path: String, method: String, body: JSONObject? = null, token: String? = null): JSONObject {
        val c = URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Accept", "application/json")
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token)
            if (body != null) {
                c.doOutput = true
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (c.responseCode !in 200..299) throw IllegalStateException(parseError(raw))
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        } finally { c.disconnect() }
    }

    private fun parseError(raw: String): String = runCatching {
        val j = JSONObject(raw)
        j.optString("msg").ifBlank {
            j.optString("message").ifBlank {
                j.optString("error_description").ifBlank { "تعذر إكمال الطلب." }
            }
        }
    }.getOrDefault("تعذر الاتصال بالخدمة. حاول مرة أخرى.")

    suspend fun signIn(email: String, password: String): Pair<UserSession?, String> = withContext(Dispatchers.IO) {
        try {
            val j = request("/auth/v1/token?grant_type=password", "POST",
                JSONObject().put("email", email).put("password", password))
            val u = j.getJSONObject("user")
            val s = UserSession(j.getString("access_token"), j.optString("refresh_token"), email, u.getString("id"))
            saveSession(s)
            s to "تم تسجيل الدخول."
        } catch (e: Exception) { null to (e.message ?: "فشل تسجيل الدخول.") }
    }

    suspend fun signUp(email: String, password: String): Pair<UserSession?, String> = withContext(Dispatchers.IO) {
        try {
            val j = request("/auth/v1/signup", "POST",
                JSONObject().put("email", email).put("password", password))
            if (!j.has("access_token")) null to "تم إنشاء الحساب. راجع بريدك لتأكيده ثم سجّل الدخول."
            else {
                val u = j.getJSONObject("user")
                val s = UserSession(j.getString("access_token"), j.optString("refresh_token"), email, u.getString("id"))
                saveSession(s)
                s to "تم إنشاء الحساب وتسجيل الدخول."
            }
        } catch (e: Exception) { null to (e.message ?: "فشل إنشاء الحساب.") }
    }

    suspend fun signOut(s: UserSession?) = withContext(Dispatchers.IO) {
        try { if (s != null) request("/auth/v1/logout", "POST", token = s.accessToken) } catch (_: Exception) { }
        clearSession()
    }

    suspend fun saveGoal(s: UserSession, target: Double, current: Double?, date: String, minutes: Int): String =
        withContext(Dispatchers.IO) {
            try {
                val row = JSONObject().put("user_id", s.userId).put("target_percentage", target)
                    .put("exam_date", date).put("daily_study_minutes", minutes)
                if (current != null) row.put("baseline_percentage", current)
                val c = URL(BuildConfig.SUPABASE_URL + "/rest/v1/user_goals").openConnection() as HttpURLConnection
                try {
                    c.requestMethod = "POST"; c.doOutput = true
                    c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
                    c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
                    c.setRequestProperty("Content-Type", "application/json")
                    c.setRequestProperty("Prefer", "return=minimal")
                    c.outputStream.use { it.write(row.toString().toByteArray(Charsets.UTF_8)) }
                    if (c.responseCode !in 200..299) {
                        val raw = c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        throw IllegalStateException(parseError(raw))
                    }
                } finally { c.disconnect() }
                "تم حفظ هدفك في حسابك."
            } catch (e: Exception) { e.message ?: "تعذر حفظ الهدف." }
        }
}
