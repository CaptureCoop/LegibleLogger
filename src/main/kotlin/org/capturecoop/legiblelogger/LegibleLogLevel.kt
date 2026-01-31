package org.capturecoop.legiblelogger

import java.awt.Color

enum class LegibleLogLevel(
    private val color: Color
) {
    DEBUG(Color.CYAN.darker()),
    INFO(Color.WHITE),
    WARNING(Color.YELLOW),
    ERROR(Color.RED);

    val ansiColor = "\u001B[38;2;${color.red};${color.green};${color.blue}m"
    val htmlColor = "rgb(${color.red}, ${color.green}, ${color.blue})"

    fun isNot(vararg levels: LegibleLogLevel): Boolean {
        //levels.forEach { if(it == this) return false } //TODO: Check if this is working
        //return true
        return !levels.any { it == this }
    }

    companion object {
        const val ANSI_RESET = "\u001B[0m"
    }
}