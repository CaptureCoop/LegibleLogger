package org.capturecoop.legiblelogger

import java.time.LocalDateTime

object DateTimeFormatter {
    fun format(string: String, time: LocalDateTime = LocalDateTime.now()): String {
        var returnVal = string
        returnVal = returnVal.replace("%hour%", getDateWithProperZero(time.hour))
        returnVal = returnVal.replace("%minute%", getDateWithProperZero(time.minute))
        returnVal = returnVal.replace("%second%", getDateWithProperZero(time.second))
        returnVal = returnVal.replace("%ms%", getDateWithProperZero(time.nano / 10000000))
        returnVal = returnVal.replace("%day%", getDateWithProperZero(time.dayOfMonth))
        returnVal = returnVal.replace("%month%", getDateWithProperZero(time.monthValue))
        returnVal = returnVal.replace("%year%", time.year.toString())
        return returnVal
    }

    private fun getDateWithProperZero(date: Int): String {
        date.toString().also { return if(date < 10) "0$it" else it }
    }
}