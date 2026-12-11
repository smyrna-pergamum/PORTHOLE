package com.davidsakbulut.porthole

import android.content.Context
import java.io.File

/**
 * Keeps the last crash on the phone and shows it at the next start, so a
 * crash can be reported without a computer and adb.
 */
object CrashLog {
    private const val FILE = "last-crash.txt"
    private const val MAX_CHARS = 4000

    fun install(context: Context) {
        val file = File(context.filesDir, FILE)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val text = buildString {
                    append("PORTHOLE ").append(BuildConfig.VERSION_NAME)
                    append(" · Android ").append(android.os.Build.VERSION.RELEASE)
                    append(" · ").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL)
                    append("\nthread ").append(thread.name).append('\n')
                    append(error.stackTraceToString())
                }
                file.writeText(text.take(MAX_CHARS))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The crash recorded last time, removed once read. */
    fun takeLast(context: Context): String? {
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return null
        return runCatching { file.readText() }.getOrNull().also { file.delete() }
    }
}
