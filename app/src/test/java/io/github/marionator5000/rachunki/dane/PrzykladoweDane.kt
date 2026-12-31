package io.github.marionator5000.rachunki.dane

/** Zmyślone dane, używane w wielu testach. */
val PRZYKLAD = Dane(
    kategorie = listOf(Kategoria(1, "Mieszkanie", 1, 1), Kategoria(2, "Media", 2, 2)),
    oplaty = listOf(
        oplata(1, "Prąd", kategoria = 1).copy(skadKwota = SkadKwota.Z_POZYCJAMI, jednostka = "kWh", vat = 23),
        oplata(2, "Zwrot za ogrzewanie", kategoria = 1).copy(zwrot = true),
        oplata(3, "Internet", kategoria = 2).copy(skadKwota = SkadKwota.STALA, coIleMiesiecy = 1, dzien = 10),
        oplata(4, "Woda", kategoria = 1).copy(stanyLicznikow = true, jednostka = "m³"),
    ),
    kwotyOplat = listOf(KwotaOplaty(1, 3, "2024-01", 5050)),
    rachunki = listOf(
        rachunek(1, oplata = 1, "2024-02", 20910).copy(pozycjeZgodne = true, uwaga = "Zażółć \"gęślą\"; jaźń\ndrugi wiersz"),
        rachunek(2, oplata = 2, "2024-04", -2025),
        rachunek(3, oplata = 3, "2024-12", 5050),
        rachunek(4, oplata = 3, "2025-01", 5050).copy(termin = "2025-01-10", zaplacony = false, dataZaplaty = null),
        rachunek(5, oplata = 4, "2025-01", 3000),
    ),
    zuzycia = listOf(Zuzycie(1, "2023-12-01", "2024-01-31", 300_000)),
    odczytyWody = listOf(OdczytWody(5, 1_000, 2_500)),
    pozycje = listOf(
        Pozycja(1, 1, 1, "Energia czynna", RodzajPozycji.ENERGIA, SposobLiczenia.ZA_JEDNOSTKE, "2023-12-01", "2024-01-31", 300_000, 50_000, 15_000, 23, Zrodlo.Z_FAKTURY),
        Pozycja(2, 1, 2, "Abonamentowa", RodzajPozycji.ABONAMENTOWA, SposobLiczenia.ZA_MIESIAC, null, null, 2_000, 1_000_000, 2_000, 23, Zrodlo.WYLICZONA),
    ),
)

fun oplata(id: Long, nazwa: String, kategoria: Long = 1) = Oplata(id, kategoria, nazwa, SkadKwota.Z_RACHUNKU)

fun rachunek(id: Long, oplata: Long, miesiac: String, kwota: Long) = Rachunek(id, oplata, miesiac, kwota, zaplacony = true)
