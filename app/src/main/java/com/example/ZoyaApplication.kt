package com.example

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ZoyaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ZoyaCrashHandler.install(this)
    }
}

object ZoyaCrashHandler {
    private const val TAG = "ZoyaCrashHandler"
    private const val CRASH_FILE_NAME = "crash.txt"
    private const val MAX_LOG_BYTES = 256 * 1024L

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installed: Boolean = false

    @Volatile
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        appContext = context.applicationContext
        if (installed) return
        synchronized(this) {
            if (installed) return
            val existing = Thread.getDefaultUncaughtExceptionHandler()
            if (existing !is ZoyaUncaughtExceptionHandler) {
                defaultHandler = existing
                Thread.setDefaultUncaughtExceptionHandler(ZoyaUncaughtExceptionHandler(context.applicationContext, existing))
            }
            installed = true
        }
    }

    fun getCrashLogFile(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: appContext ?: return null
        val baseDir = runCatching { ctx.getExternalFilesDir(null) }.getOrNull() ?: ctx.filesDir
        if (baseDir != null && !baseDir.exists()) {
            runCatching { baseDir.mkdirs() }
        }
        return if (baseDir != null) File(baseDir, CRASH_FILE_NAME) else null
    }

    fun recordError(
        context: Context? = appContext,
        sourceTag: String,
        throwable: Throwable,
        threadName: String = Thread.currentThread().name,
        showToastMessage: String? = null
    ) {
        val ctx = context?.applicationContext ?: appContext
        val stack = runCatching { Log.getStackTraceString(throwable) }.getOrElse { throwable.toString() }
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val entry = buildString {
            append("==================================================\n")
            append("Timestamp: ").append(timestamp).append('\n')
            append("Source: ").append(sourceTag).append('\n')
            append("Thread: ").append(threadName).append('\n')
            append("Message: ").append(throwable.message ?: throwable.javaClass.simpleName).append('\n')
            append(stack)
            if (!stack.endsWith('\n')) append('\n')
        }

        runCatching {
            val file = getCrashLogFile(ctx)
            if (file != null) {
                if (file.exists() && file.length() > MAX_LOG_BYTES) {
                    file.writeText(entry, Charsets.UTF_8)
                } else {
                    file.appendText(entry, Charsets.UTF_8)
                }
            }
        }

        if (!showToastMessage.isNullOrBlank() && ctx != null) {
            showToastSafe(ctx, showToastMessage)
        }
    }

    fun showToastSafe(context: Context? = appContext, message: String) {
        val ctx = context?.applicationContext ?: appContext ?: return
        if (message.isBlank()) return
        runCatching {
            Handler(Looper.getMainLooper()).post {
                runCatching {
                    Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private class ZoyaUncaughtExceptionHandler(
        private val context: Context,
        private val previousHandler: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            runCatching {
                recordError(
                    context = context,
                    sourceTag = "UNCAUGHT_EXCEPTION",
                    throwable = throwable,
                    threadName = thread.name
                )
            }
            if (previousHandler != null && previousHandler !== this) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }
}
