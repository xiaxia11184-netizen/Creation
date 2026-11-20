package com.pixelquota.widget

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

internal class PhoneQuotaClient(context: Context) : Closeable {
    private val tunnel = PhoneQuotaTunnel()
    private val process = try {
        val home = File(context.noBackupFilesDir, "phone-quota").apply { mkdirs() }
        val trust = writeSystemRoots(home)
        val executable = File(context.applicationInfo.nativeLibraryDir, "libquota_app_server.so")
        ProcessBuilder(executable.absolutePath, "--listen", "stdio://",
            "-c", "cli_auth_credentials_store=\"file\"")
            .directory(home)
            .redirectError(ProcessBuilder.Redirect.to(File("/dev/null")))
            .apply {
                environment().apply {
                    put("HOME", home.absolutePath)
                    put("CODEX_HOME", home.absolutePath)
                    put("TMPDIR", context.cacheDir.absolutePath)
                    put("PATH", "/system/bin")
                    put("HTTPS_PROXY", tunnel.url)
                    put("HTTP_PROXY", tunnel.url)
                    put("NO_PROXY", "localhost,127.0.0.1")
                    put("CODEX_CA_CERTIFICATE", trust.absolutePath)
                }
            }.start()
    } catch (error: Exception) {
        tunnel.close()
        throw error
    }
    private val input = process.outputStream.bufferedWriter(Charsets.UTF_8)
    private val messages = LinkedBlockingQueue<JSONObject>(64)
    private val endOfStream = JSONObject()
    private var nextId = 1
    private var deferredLogin: JSONObject? = null

    init {
        Thread({
            try {
                process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    for (line in lines) {
                        val message = runCatching { JSONObject(line) }.getOrNull() ?: continue
                        if (message.has("id") || message.optString("method") == "account/login/completed") {
                            if (!messages.offer(message)) break
                        }
                    }
                }
            } catch (_: IOException) {
                // Android can interrupt a pipe read when another thread closes the process.
                // Wake the pending RPC without crashing the app.
            } finally {
                messages.offer(endOfStream)
            }
        }, "quota-app-server").start()
    }

    fun initialize() {
        request("initialize", JSONObject().put("clientInfo", JSONObject()
            .put("name", "pixel_quota").put("title", "Pixel Quota").put("version", "1.5.0")))
        send(JSONObject().put("method", "initialized"))
    }

    fun login(showCode: (String) -> Unit) {
        val result = request("account/login/start", JSONObject().put("type", "chatgptDeviceCode"))
        check(result.optString("verificationUrl") == "https://auth.openai.com/codex/device")
        val code = result.getString("userCode")
        check(code.matches(Regex("[A-Z0-9-]{4,20}")))
        val id = result.getString("loginId")
        showCode(code)
        val deadline = SystemClock.elapsedRealtime() + TimeUnit.MINUTES.toMillis(10)
        var message = deferredLogin
        while (true) {
            val params = message?.optJSONObject("params")
            if (params?.optString("loginId") == id) {
                check(params.optBoolean("success"))
                return
            }
            message = receive(deadline)
            if (message.optString("method") != "account/login/completed") message = null
        }
    }

    fun snapshot(): JSONObject {
        val account = request("account/read", JSONObject().put("refreshToken", false))
            .optJSONObject("account")
        check(account?.optString("type") == "chatgpt")
        val response = request("account/rateLimits/read")
        val bucket = response.optJSONObject("rateLimitsByLimitId")?.optJSONObject("codex")
            ?: response.optJSONObject("rateLimits")?.takeIf { it.optString("limitId") == "codex" }
            ?: error("Missing account quota")
        val windows = listOfNotNull(bucket.optJSONObject("primary"), bucket.optJSONObject("secondary"))
        fun window(minutes: Int): JSONObject? {
            val value = windows.singleOrNull { it.opt("windowDurationMins") == minutes } ?: return null
            val used = value.opt("usedPercent") as? Int ?: return null
            if (used !in 0..100) return null
            val reset = value.optLong("resetsAt").takeIf { it in 1..253402300799L }
            return JSONObject().put("remaining", 100 - used).put("resetsAt", reset ?: JSONObject.NULL)
        }
        val weekly = window(10_080)
        val fiveHours = window(300)
        check(weekly != null || fiveHours != null)
        return JSONObject().put("version", 1).put("source", "codex").put("sampledAt", nowSeconds())
            .put("weekly", weekly ?: JSONObject.NULL).put("fiveHours", fiveHours ?: JSONObject.NULL)
    }

    fun logout() {
        request("account/logout")
    }

    private fun request(method: String, params: JSONObject? = null): JSONObject {
        val id = nextId++
        val message = JSONObject().put("id", id).put("method", method)
        if (params != null) message.put("params", params)
        send(message)
        val deadline = SystemClock.elapsedRealtime() + 25_000
        while (true) {
            val reply = receive(deadline)
            if (reply.optString("method") == "account/login/completed") deferredLogin = reply
            if (reply.optInt("id") == id) return reply.getJSONObject("result")
        }
    }

    private fun receive(deadline: Long): JSONObject {
        val timeLeft = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        val message = messages.poll(timeLeft, TimeUnit.MILLISECONDS) ?: error("Account request timed out")
        check(message !== endOfStream) { "App Server exited" }
        return message
    }

    private fun send(message: JSONObject) {
        input.write(message.toString())
        input.newLine()
        input.flush()
    }

    override fun close() {
        runCatching { input.close() }
        if (process.isAlive) process.destroyForcibly()
        tunnel.close()
    }

    private fun writeSystemRoots(home: File): File {
        val store = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
        val roots = store.aliases().toList().filter { it.startsWith("system:") }
        check(roots.isNotEmpty())
        return File(home, "system-ca.pem").apply {
            bufferedWriter(Charsets.US_ASCII).use { output ->
                for (alias in roots) {
                    val certificate = store.getCertificate(alias) ?: continue
                    output.appendLine("-----BEGIN CERTIFICATE-----")
                    val encoded = Base64.encodeToString(certificate.encoded, Base64.NO_WRAP)
                    for (line in encoded.chunked(64)) output.appendLine(line)
                    output.appendLine("-----END CERTIFICATE-----")
                }
            }
        }
    }
}
