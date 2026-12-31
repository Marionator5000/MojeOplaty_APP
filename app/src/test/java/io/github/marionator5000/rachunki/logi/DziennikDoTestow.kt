package io.github.marionator5000.rachunki.logi

import java.util.Collections

/** Zbiera wpisy razem z całym śladem błędu, żeby test mógł sprawdzić, czego w nich nie ma. */
class DziennikDoTestow : Dziennik {
    val wpisy: MutableList<String> = Collections.synchronizedList(mutableListOf())
    override fun info(modul: String, tresc: String) { wpisy += "$modul $tresc" }
    override fun ostrzez(modul: String, tresc: String, blad: Throwable?) { wpisy += "$modul $tresc" + blad?.stackTraceToString().orEmpty() }
    override fun blad(modul: String, tresc: String, blad: Throwable?) { wpisy += "$modul $tresc" + blad?.stackTraceToString().orEmpty() }
}
