package com.pixelquota.widget

import android.content.Context
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate

internal data class Pairing(val url: URL, val pin: String, val token: String) {
    fun encode() = "$url|$pin|$token"

    companion object {
        fun parse(value: String): Pairing {
            val (urlText, pin, token) = value.trim().split('|').also { require(it.size == 3) }
            val url = URL(urlText)
            require(url.protocol == "https" && url.host.isNotEmpty() && url.userInfo == null &&
                url.path == "/quota" && url.ref == null && url.query == null)
            require(pin.matches(Regex("[0-9a-f]{64}")) && token.matches(Regex("[0-9a-f]{64}")))
            return Pairing(url, pin, token)
        }
    }
}

internal fun nowSeconds() = System.currentTimeMillis() / 1000

internal class QuotaRepository(context: Context) {
    val prefs = context.getSharedPreferences("quota", Context.MODE_PRIVATE)
    val demo get() = prefs.getBoolean("demo_selected", false)
    val paired get() = prefs.contains("pairing")
    val phoneMode get() = prefs.getBoolean("phone_mode", !paired)
    val phoneConnected get() = prefs.getBoolean("phone_connected", false)
    val ready get() = if (phoneMode) phoneConnected else paired
    val status get() = prefs.getString(if (phoneMode) "phone_status" else "status", null)
    private val app = context.applicationContext

    fun snapshot(): Snapshot = synchronized(lock) {
        if (demo) {
            Snapshot(Window(prefs.getInt("week", 68)), Window(prefs.getInt("five", 42)))
        } else {
            prefs.getString(if (phoneMode) "phone_snapshot" else "snapshot", null)
                ?.let { decode(JSONObject(it)) } ?: Snapshot()
        }
    }

    fun face(now: Long) = synchronized(lock) { snapshot().face(now, demo) }

    fun setDemo(enabled: Boolean) = synchronized(lock) {
        prefs.edit().putBoolean("demo_selected", enabled).apply()
    }

    fun setPhoneMode(enabled: Boolean) = synchronized(lock) {
        prefs.edit().putBoolean("phone_mode", enabled).apply()
    }

    fun setDemoValue(weekly: Boolean, value: Int) {
        prefs.edit().putInt(if (weekly) "week" else "five", value).apply()
    }

    fun pair(pairing: Pairing) = synchronized(lock) {
        val next = pairing.encode()
        val edit = prefs.edit().putString("pairing", next).putBoolean("demo_selected", false)
            .putBoolean("phone_mode", false)
        if (prefs.getString("pairing", null) != next) edit.remove("snapshot").remove("status")
        edit.apply()
    }

    fun sync(): Boolean {
        if (phoneMode) return syncPhone()
        val initial = synchronized(lock) {
            if (demo || phoneMode) return true
            prefs.getString("pairing", null) ?: return true
        }
        val result = runCatching { fetch(Pairing.parse(initial)) }
        synchronized(lock) {
            if (demo || phoneMode || initial != prefs.getString("pairing", null)) return true
            val latest = result.getOrNull()
            val edit = prefs.edit()
            if (latest != null && latest.second >= (snapshot().sampledAt ?: 0)) {
                edit.putString("snapshot", latest.first).putString("status", "ok")
            } else {
                edit.putString("status", "failed")
            }
            edit.apply()
            return latest != null
        }
    }

    fun loginPhone(showCode: (String) -> Unit) = synchronized(phoneLock) {
        PhoneQuotaClient(app).use {
            it.initialize()
            it.login(showCode)
        }
        prefs.edit().putBoolean("phone_connected", true).remove("phone_snapshot")
            .remove("phone_status").apply()
    }

    fun logoutPhone() = synchronized(phoneLock) {
        PhoneQuotaClient(app).use {
            it.initialize()
            it.logout()
        }
        prefs.edit().remove("phone_connected").remove("phone_snapshot").remove("phone_status").apply()
    }

    private fun syncPhone(): Boolean = synchronized(phoneLock) {
        if (demo || !phoneMode || !phoneConnected) return true
        val data = runCatching {
            PhoneQuotaClient(app).use {
                it.initialize()
                it.snapshot().also(::decode).toString()
            }
        }.getOrNull()
        synchronized(lock) {
            if (demo || !phoneMode) return true
            val edit = prefs.edit().putString("phone_status", if (data == null) "failed" else "ok")
            if (data != null) edit.putString("phone_snapshot", data)
            edit.apply()
        }
        data != null
    }

    private fun fetch(pairing: Pairing): Pair<String, Long> {
        val trust = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) {
                throw CertificateException("Client certificate unexpected")
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
                val cert = chain.firstOrNull() ?: throw CertificateException("Missing bridge certificate")
                val seen = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
                val expected = pairing.pin.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                if (!MessageDigest.isEqual(seen, expected)) throw CertificateException("Bridge pin mismatch")
                cert.checkValidity()
            }
        }
        val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }
        val connection = pairing.url.openConnection() as HttpsURLConnection
        try {
            connection.sslSocketFactory = tls.socketFactory
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 6000
            connection.readTimeout = 20000
            connection.setRequestProperty("Authorization", "Bearer ${pairing.token}")
            require(connection.responseCode == 200)
            val bytes = connection.inputStream.use { stream ->
                val buffer = ByteArray(4097)
                var total = 0
                while (total < buffer.size) {
                    val size = stream.read(buffer, total, buffer.size - total)
                    if (size < 0) break
                    total += size
                }
                require(total < buffer.size)
                buffer.copyOf(total)
            }
            val body = bytes.toString(Charsets.UTF_8)
            val sample = decode(JSONObject(body)).sampledAt ?: error("Missing sample timestamp")
            require(sample in 1..(nowSeconds() + 300))
            return body to sample
        } finally {
            connection.disconnect()
        }
    }

    private fun decode(json: JSONObject): Snapshot {
        require(json.getInt("version") == 1 && json.getString("source") == "codex")
        fun window(key: String): Window {
            val row = json.optJSONObject(key) ?: return Window()
            fun whole(name: String): Long? = when (val value = row.opt(name)) {
                is Int -> value.toLong()
                is Long -> value
                else -> null
            }
            return Window(whole("remaining")?.takeIf { it in 0..100 }?.toInt(),
                whole("resetsAt")?.takeIf { it in 1..253402300799L })
        }
        val week = window("weekly")
        val five = window("fiveHours")
        require(week.remaining != null || five.remaining != null)
        return Snapshot(week, five, json.getLong("sampledAt"))
    }

    companion object {
        private val lock = Any()
        private val phoneLock = Any()
    }
}
