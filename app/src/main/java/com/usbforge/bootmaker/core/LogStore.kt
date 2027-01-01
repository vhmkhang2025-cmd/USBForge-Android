package com.usbforge.bootmaker.core

import com.usbforge.bootmaker.model.FlashSessionSummary
import com.usbforge.bootmaker.model.LogEntry
import com.usbforge.bootmaker.model.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class LogStore(private val maxEntries: Int = AppConfig.MAX_LOG_ENTRIES) {

    private val sequence = AtomicLong(1L)
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    private val _lastSummary = MutableStateFlow<FlashSessionSummary?>(null)
    val lastSummary: StateFlow<FlashSessionSummary?> = _lastSummary.asStateFlow()

    fun info(source: String, message: String) = append(LogLevel.INFO, source, message)
    fun warn(source: String, message: String) = append(LogLevel.WARN, source, message)
    fun error(source: String, message: String) = append(LogLevel.ERR, source, message)

    fun append(level: LogLevel, source: String, message: String) {
        val entry = LogEntry(
            id = sequence.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = level,
            source = source,
            message = message
        )
        _entries.update { current ->
            val next = current + entry
            if (next.size > maxEntries) next.takeLast(maxEntries) else next
        }
    }

    fun recordSummary(summary: FlashSessionSummary) {
        _lastSummary.value = summary
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun filter(levelFilter: LogLevel? = null, query: String = ""): List<LogEntry> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        return _entries.value.filter { entry ->
            val levelOk = levelFilter == null || entry.level == levelFilter
            val queryOk = normalizedQuery.isEmpty() ||
                entry.message.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                entry.source.lowercase(Locale.ROOT).contains(normalizedQuery)
            levelOk && queryOk
        }
    }

    fun formatAsPlainText(items: List<LogEntry> = _entries.value): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("USB Forge / BootMaker Android — Diagnostic Log")
        sb.appendLine("Entries: ${items.size}")
        sb.appendLine("------------------------------------------------------------")
        items.forEach { entry ->
            val ts = formatter.format(Date(entry.timestampMs))
            sb.appendLine("[$ts] [${entry.level.tag}] [${entry.source}] ${entry.message}")
        }
        return sb.toString()
    }

    fun exportToFile(targetDir: File, filePrefix: String = "usbforge_log"): File {
        if (!targetDir.exists()) targetDir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(targetDir, "${filePrefix}_$stamp.txt")
        outFile.writeText(formatAsPlainText())
        info("LogStore", "Exported ${entries.value.size} log entries to ${outFile.name}")
        return outFile
    }
}
