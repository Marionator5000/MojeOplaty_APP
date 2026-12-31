package io.github.marionator5000.rachunki.logi

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class InfoOAplikacji(
    val nazwa: String,
    val wersja: String,
    val kod: Int,
    val wariant: String,
    val model: String,
    val android: String,
)

/** Początek każdej kopii logu: bez niego nie wiadomo, której wersji i urządzenia dotyczy. */
fun naglowek(info: InfoOAplikacji, teraz: ZonedDateTime): String = buildString {
    appendLine("${info.nazwa} ${info.wersja} (versionCode ${info.kod}), wariant ${info.wariant}")
    appendLine("${info.model}, Android ${info.android}")
    appendLine("${DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(teraz)}, strefa ${teraz.zone.id}")
    appendLine("----")
}
