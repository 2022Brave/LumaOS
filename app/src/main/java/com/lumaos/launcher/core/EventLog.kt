package com.lumaos.launcher.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Redacted local diagnostic event entry; never stores coordinates, addresses, track names, or notification bodies. */
data class DiagnosticEvent(val timestampMs: Long, val tag: String, val message: String)

/** Bounded, thread-safe in-memory ring buffer for local head-unit troubleshooting without adb. */
class EventRingBuffer(private val capacity: Int = 50) {
    init { require(capacity > 0) }
    private val entries = ArrayDeque<DiagnosticEvent>(capacity)

    @Synchronized
    fun record(tag: String, message: String, nowMs: Long = System.currentTimeMillis()) {
        val cleanTag = tag.trim().uppercase(Locale.ROOT).take(12).ifBlank { "APP" }
        val cleanMsg = message.replace(Regex("[\r\n]+"), " ").trim().take(120)
        if (cleanMsg.isBlank()) return
        if (entries.size >= capacity) entries.removeFirst()
        entries.addLast(DiagnosticEvent(nowMs, cleanTag, cleanMsg))
    }

    @Synchronized
    fun snapshot(): List<DiagnosticEvent> = entries.toList().asReversed()

    @Synchronized
    fun clear() { entries.clear() }
}

object EventLog {
    private val buffer = EventRingBuffer(capacity = 50)

    fun record(tag: String, message: String, nowMs: Long = System.currentTimeMillis()) {
        buffer.record(tag, message, nowMs)
    }

    fun snapshot(): List<DiagnosticEvent> = buffer.snapshot()

    fun clear() { buffer.clear() }

    fun format(events: List<DiagnosticEvent> = snapshot(), timeZone: TimeZone = TimeZone.getDefault()): String {
        if (events.isEmpty()) return "No diagnostic events recorded yet."
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.ROOT).apply { this.timeZone = timeZone }
        return events.joinToString("\n") { e -> "${fmt.format(Date(e.timestampMs))} [${e.tag}] ${e.message}" }
    }
}
