package io.github.marionator5000.rachunki.narzedzia

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly

/** Tylko w buildzie testowym: celowa awaria do sprawdzenia logów. */
@Composable
fun NarzedziaTestowe() =
    PrzyciskZwykly(stringResource(R.string.test_wywolaj_awarie)) { error("Celowa awaria z przycisku testowego") }
