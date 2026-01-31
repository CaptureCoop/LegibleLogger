package org.capturecoop.legiblelogger

import org.apache.commons.lang3.exception.ExceptionUtils
import org.apache.commons.text.StringEscapeUtils
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import java.time.LocalDateTime

class LegibleLogger {
    companion object {
        val tabSpaces = 4
        var enabled = false
        var paused = false
            set(value) {
                field = value
                updatePaused()
            }
        var logFile: File? = null
            set(value) {
                value?.createNewFile()
                field = value
                refreshPreFileMessages()
            }
        private val MAX_LEVEL_LENGTH = LegibleLogLevel.WARNING.toString().length
        private val preFileMessages = ArrayList<String>() //These are printed but not written right away
        private val pausedMessages = ArrayList<LegibleLogMessage>() //These need to be constructed once ready
        var logFormat = "[%hour%:%minute%:%second%:%ms%] [%level%]%levelspace% [%filename%.%method%:%line%]: %message%"
        var htmlLog = ""
        var gitHubCodePathURL: String? = null //Example: https://github.com/CaptureCoop/SnipSniper/tree/<HASH HERE>/src/main/java/"
        var gitHubCodeClassPath: String? = null //Example: org.snipsniper -> If set only messages that contain this classpath get the @ link
        private var console: LegibleConsole? = null
        private const val THIS_CLASSPATH = "org.capturecoop.legiblelogger.LegibleLogger"

        var filter = LegibleLogFilter.INFO

        fun info(message: Any?) = log(message, LegibleLogLevel.INFO)
        fun warn(message: Any?) = log(message, LegibleLogLevel.WARNING)
        fun error(message: Any?) = log(message, LegibleLogLevel.ERROR)
        fun debug(message: Any?) = log(message, LegibleLogLevel.DEBUG)

        fun log(message: Any?, level: LegibleLogLevel) {
            if(!enabled) return
            if(paused) {
                pausedMessages.add(LegibleLogMessage(level, message.toString(), LocalDateTime.now(), getStackTrace(), false))
                return
            }
            logInternal(message.toString(), level, LocalDateTime.now(), getStackTrace())
        }

        //The reason for this is that this way we can take index 3 of stack trace at all times
        private fun logInternal(message: String, level: LegibleLogLevel, time: LocalDateTime, currentStackTrace: StackTraceElement) {
            if(!enabled || filter == LegibleLogFilter.NONE) return
            when(filter) {
                LegibleLogFilter.ERRORS -> if(level.isNot(LegibleLogLevel.ERROR)) return
                LegibleLogFilter.WARNINGS -> if(level.isNot(LegibleLogLevel.ERROR, LegibleLogLevel.WARNING)) return
                LegibleLogFilter.INFO -> if(level.isNot(LegibleLogLevel.ERROR, LegibleLogLevel.WARNING, LegibleLogLevel.INFO)) return
                else -> {}
            }

            var msg = DateTimeFormatter.format(logFormat, time)

            //Handle %level% and %levelspace%
            level.toString().also {
                var levelString = it
                if(levelString.length <= MAX_LEVEL_LENGTH) {
                    msg = msg.replace("%levelspace%", " ".repeat(MAX_LEVEL_LENGTH - levelString.length))
                } else {
                    levelString = levelString.substring(0, MAX_LEVEL_LENGTH)
                    msg = msg.replace("%levelspace%", "")
                }
                msg = msg.replace("%level%", levelString)
            }

            //Handle %filename% and %fileext%
            File(currentStackTrace.fileName ?: "null").also {
                msg = msg.replace("%filename%", it.nameWithoutExtension)
                msg = msg.replace("%fileext%", it.extension)
            }

            //Handle %method%, %line%, %message% and %newline%
            msg = msg.replace("%method%", currentStackTrace.methodName)
            msg = msg.replace("%line%", currentStackTrace.lineNumber.toString())
            msg = msg.replace("%message%", message)
            msg = msg.replace("%newline%", "\n")

            println(level.ansiColor + msg + LegibleLogLevel.ANSI_RESET)

            var finalMsg = StringEscapeUtils.escapeHtml4(msg).replace(" ", "&nbsp;")
            finalMsg = finalMsg.replace("%newline%", "<br>")
            if(gitHubCodePathURL != null && (gitHubCodeClassPath == null || gitHubCodeClassPath.isNullOrEmpty() || currentStackTrace.className.contains(
                    gitHubCodeClassPath!!))) {
                //TODO: check that this works once the kotlin port of SnipSniper is complete
                val extension = File(currentStackTrace.fileName).extension
                val lineNr = currentStackTrace.lineNumber
                val link = gitHubCodePathURL + currentStackTrace.className.replace("\\.", "/") + ".$extension#L$lineNr"
                finalMsg = finalMsg.replace(":$lineNr]", ":$lineNr <a href='$link'>@</a>]")
            }
            htmlLog += "<p style='margin-top:0 white-space: nowrap'><font color='${level.htmlColor}'>${finalMsg}</font></p>"
            console?.update()
            msg += "\n"
            writeToFile(msg)
        }

        fun logStacktrace(throwable: Exception, level: LegibleLogLevel) = logStacktrace(message = null, throwable = throwable, level = level)
        fun logStacktrace(throwable: Throwable, level: LegibleLogLevel) = logStacktrace(message = null, throwable = throwable, level = level)
        fun logStacktrace(message: String? = null, exception: Exception, level: LegibleLogLevel) = logStacktrace(message, throwable = exception, level)
        fun logStacktrace(message: String? = null, throwable: Throwable, level: LegibleLogLevel) = logStacktraceInternal(message ?: throwable.message ?: "No message", ExceptionUtils.getStackTrace(throwable), level)

        private fun logStacktraceInternal(message: String?, stackTraceString: String, level: LegibleLogLevel) {
            if(!enabled) return

            if(message != null) log(message, level)
            if(paused) {
                pausedMessages.add(LegibleLogMessage(level, stackTraceString, LocalDateTime.now(), null, true))
                return
            }

            println(level.ansiColor + stackTraceString + LegibleLogLevel.ANSI_RESET)
            writeToFile(stackTraceString)
            val htmlEscaped = StringEscapeUtils.escapeHtml4(stackTraceString).replace("\n", "<br>").replace("\t", "&nbsp;".repeat(
                tabSpaces
            ))
            htmlLog += "<p style='margin-top:0 white-space: nowrap'><font color='${level.htmlColor}'>${htmlEscaped}</font></p>"
            htmlLog += "<br>"
        }

        private fun updatePaused() {
            if(!paused) {
                pausedMessages.forEach { msg ->
                    if(!msg.isException) {
                        logInternal(msg.message, msg.level, msg.time, msg.stackTraceElement ?: throw Exception("Oops! CCLogger 169 issue, stackTraceElement is null!!"))
                    } else {
                        logStacktraceInternal(message = null, stackTraceString = msg.message, level = msg.level)
                    }
                }
                pausedMessages.clear()
            }
        }

        private fun refreshPreFileMessages() {
            preFileMessages.forEach { writeToFile(it) }
            preFileMessages.clear()
        }

        private fun writeToFile(message: String) {
            if(logFile != null) {
                try {
                    Files.write(Paths.get(logFile!!.absolutePath), message.toByteArray(), StandardOpenOption.APPEND)
                } catch (ioException: IOException) {
                    val path = logFile!!.absolutePath
                    logFile = null
                    log("Could not write to logfile at \"$path\". Disabling logFile & Printing to console as well just in case!", LegibleLogLevel.ERROR)
                    logStacktrace(ioException, LegibleLogLevel.ERROR)
                }
            } else {
                preFileMessages.add(message)
            }
        }

        private fun getStackTrace(): StackTraceElement {
            //We loop through the stacktrace till we get to whoever called the logger. We skip the first element as its java.lang.Thread
            val stackTrace = Thread.currentThread().stackTrace
            var startIndex = 1
            for(i in 1 until stackTrace.size) {
                if(stackTrace[startIndex].className.startsWith(THIS_CLASSPATH)) startIndex++
                else break
            }
            return stackTrace[startIndex]
        }

        fun enableConsole(enabled: Boolean) {
            if(enabled) {
                if(console == null) console = LegibleConsole()
                console?.update()
            } else {
                console?.isVisible = false
                console?.dispose()
                console = null
            }
        }
    }
}