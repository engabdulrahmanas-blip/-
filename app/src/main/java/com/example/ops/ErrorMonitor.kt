package com.example.ops

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.TelemetryEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Lightweight Sentry-compatible error & telemetry monitor.
 * - Always captures uncaught exceptions & handled warnings locally into Room (`telemetry_events`)
 * - If a Sentry DSN is provided via Settings or environment, dispatches a Sentry Envelope asynchronously with 5s timeouts
 * - Never ships hardcoded secrets or crashes the app on monitoring errors.
 */
object ErrorMonitor {
    private const val TAG = "ErrorMonitor"
    private const val PREFS = "meezani_ops_prefs"
    private const val KEY_SENTRY_DSN = "sentry_dsn"
    private const val MAX_BREADCRUMBS = 20

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val breadcrumbs = ConcurrentLinkedDeque<String>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installed = false

    fun install(context: Context) {
        appContext = context.applicationContext
        if (installed) return
        synchronized(this) {
            if (installed) return
            val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    captureExceptionBlocking(
                        tag = "UncaughtException:${thread.name}",
                        throwable = throwable,
                        extraMessage = "Fatal uncaught exception on thread ${thread.name}"
                    )
                }
                prevHandler?.uncaughtException(thread, throwable)
            }
            installed = true
        }
    }

    fun addBreadcrumb(message: String) {
        breadcrumbs.addLast("${System.currentTimeMillis()}: ${message.take(160)}")
        while (breadcrumbs.size > MAX_BREADCRUMBS) {
            breadcrumbs.pollFirst()
        }
    }

    fun getSavedSentryDsn(context: Context): String {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SENTRY_DSN, "")
            ?.trim()
            .orEmpty()
        return saved
    }

    fun saveSentryDsn(context: Context, dsn: String): Boolean {
        val clean = dsn.trim()
        if (clean.isNotEmpty() && parseSentryDsn(clean) == null) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SENTRY_DSN, clean)
            .apply()
        return true
    }

    fun isSentryConfigured(context: Context? = appContext): Boolean {
        val dsn = context?.let { getSavedSentryDsn(it) }.orEmpty()
        return parseSentryDsn(dsn) != null
    }

    fun captureWarning(tag: String, message: String) {
        addBreadcrumb("WARN [$tag] $message")
        persistEvent(level = "WARN", tag = tag, message = message, stackTrace = "")
    }

    fun captureException(tag: String, throwable: Throwable, extraMessage: String? = null) {
        val msg = extraMessage?.takeIf { it.isNotBlank() }
            ?: throwable.localizedMessage
            ?: throwable::class.java.simpleName
        addBreadcrumb("ERR [$tag] $msg")
        val trace = throwable.stackTraceToString().take(3500)
        persistEvent(level = "ERROR", tag = tag, message = msg, stackTrace = trace)
        sendToSentryAsync(tag = tag, message = msg, stackTrace = trace)
    }

    private fun captureExceptionBlocking(tag: String, throwable: Throwable, extraMessage: String) {
        val ctx = appContext ?: return
        val trace = throwable.stackTraceToString().take(3500)
        val ev = TelemetryEventEntity(
            id = UUID.randomUUID().toString(),
            level = "ERROR",
            tag = tag,
            message = extraMessage.take(400),
            stackTrace = trace,
            timestampMs = System.currentTimeMillis()
        )
        runCatching {
            val t = Thread {
                runCatching {
                    kotlinx.coroutines.runBlocking {
                        AppDatabase.getInstance(ctx).financeDao().insertTelemetryEvent(ev)
                    }
                    sendToSentrySync(ctx, tag, extraMessage, trace)
                }
            }
            t.start()
            t.join(1200L)
        }
    }

    private fun persistEvent(level: String, tag: String, message: String, stackTrace: String) {
        val ctx = appContext ?: return
        scope.launch {
            runCatching {
                AppDatabase.getInstance(ctx).financeDao().insertTelemetryEvent(
                    TelemetryEventEntity(
                        id = UUID.randomUUID().toString(),
                        level = level,
                        tag = tag.take(80),
                        message = message.take(500),
                        stackTrace = stackTrace,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }.onFailure {
                Log.w(TAG, "Failed persisting telemetry event", it)
            }
        }
    }

    private fun sendToSentryAsync(tag: String, message: String, stackTrace: String) {
        val ctx = appContext ?: return
        scope.launch {
            sendToSentrySync(ctx, tag, message, stackTrace)
        }
    }

    internal data class ParsedDsn(
        val scheme: String,
        val publicKey: String,
        val hostPort: String,
        val projectId: String
    )

    internal fun parseSentryDsn(raw: String): ParsedDsn? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val url = URL(trimmed)
            val userInfo = url.userInfo?.takeIf { it.isNotBlank() } ?: return null
            val publicKey = userInfo.substringBefore(':')
            val projectId = url.path.trim('/').substringAfterLast('/')
            if (publicKey.isBlank() || projectId.isBlank() || url.host.isNullOrBlank()) return null
            val hostPort = if (url.port > 0) "${url.host}:${url.port}" else url.host
            ParsedDsn(url.protocol, publicKey, hostPort, projectId)
        }.getOrNull()
    }

    private fun sendToSentrySync(context: Context, tag: String, message: String, stackTrace: String) {
        val dsn = parseSentryDsn(getSavedSentryDsn(context)) ?: return
        val endpoint = "${dsn.scheme}://${dsn.hostPort}/api/${dsn.projectId}/envelope/"
        val eventId = UUID.randomUUID().toString().replace("-", "")

        val header = JSONObject().apply {
            put("event_id", eventId)
            put("dsn", getSavedSentryDsn(context))
        }
        val itemHeader = JSONObject().apply {
            put("type", "event")
        }
        val payload = JSONObject().apply {
            put("event_id", eventId)
            put("platform", "java")
            put("level", "error")
            put("logger", tag)
            put("release", "${BuildConfig.APPLICATION_ID}@${BuildConfig.VERSION_NAME}")
            put("environment", if (BuildConfig.DEBUG) "debug" else "production")
            put("message", JSONObject().put("formatted", message.take(500)))
            put("extra", JSONObject().apply {
                put("stack_trace", stackTrace.take(2500))
                put("breadcrumbs", JSONArray(breadcrumbs.toList()))
            })
        }
        val envelope = "${header}\n${itemHeader}\n${payload}\n"

        var conn: HttpURLConnection? = null
        runCatching {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 5_000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-sentry-envelope")
                setRequestProperty(
                    "X-Sentry-Auth",
                    "Sentry sentry_version=7, sentry_client=meezani-android/1.0, sentry_key=${dsn.publicKey}"
                )
            }
            OutputStreamWriter(conn!!.outputStream, Charsets.UTF_8).use {
                it.write(envelope)
            }
            conn!!.responseCode
        }.also {
            conn?.disconnect()
        }
    }
}
