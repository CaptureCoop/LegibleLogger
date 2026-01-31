package org.capturecoop.legiblelogger

import java.time.LocalDateTime

data class LegibleLogMessage(
    val level: LegibleLogLevel,
    val message: String,
    val time: LocalDateTime,
    val stackTraceElement: StackTraceElement?,
    val isException: Boolean
)