package org.capturecoop.legiblelogger

enum class LegibleLogFilter {
    NONE, //Display nothing
    ERRORS, //Display errors
    WARNINGS, //Display warnings and errors
    INFO, //Display info, warnings and errors
    DEBUG //Display everything + debug messages that provide extra info
}