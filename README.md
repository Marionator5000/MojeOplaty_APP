# Moje Opłaty

Aplikacja na tablet z Androidem do pilnowania domowych opłat. Pokazuje terminy, rozkłada rachunki na pozycje i oddziela podwyżki cen od zużycia.

**Stan:** w budowie. Wydana wersja 0.003 wczytuje historię, robi jej kopię na Dysku Google i umie ją odtworzyć. Rachunków nie da się jeszcze dodawać. Wydania: https://github.com/Marionator5000/MojeOplaty_APP/releases

- Strona aplikacji: https://marionator5000.github.io/MojeOplaty_APP/
- Polityka prywatności: https://marionator5000.github.io/MojeOplaty_APP/polityka-prywatnosci.html
- Decyzje projektowe: [DECYZJE.md](DECYZJE.md)
- Projekt wersji 1: [projekt/2026-12-31-projekt-wersja-1.md](projekt/2026-12-31-projekt-wersja-1.md)
- Plan wersji 0.001 i 0.002: [projekt/plany/2026-12-31-wersja-0.001.md](projekt/plany/2026-12-31-wersja-0.001.md)
- Plan wersji 0.003: [projekt/plany/2026-12-31-wersja-0.003.md](projekt/plany/2026-12-31-wersja-0.003.md)
- Plan wersji 0.004: [projekt/plany/2026-12-31-wersja-0.004.md](projekt/plany/2026-12-31-wersja-0.004.md)

## Uruchomienie

Potrzebne: JDK 21 i Android SDK (platforma 37), ze ścieżką w `ANDROID_HOME`.

```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest lintRelease
```

Build testowy nazywa się „Moje Opłaty TEST” i instaluje się obok właściwej aplikacji. W systemie bez UTF-8 ustaw `LC_ALL=C.UTF-8`, bo nazwy testów mają polskie litery.

## Wydanie

1. W osobnym commicie: `N` w `version.properties` i opis w `zmiany/NUMER.txt`.
2. Właściciel pisze „akceptuję NUMER”.
3. Actions → Wydanie: numer i pełny identyfikator commita, potem zatwierdzenie w środowisku `Moje Opłaty_wydanie`.

Repozytorium jest publiczne. Nie wolno do niego dodawać prawdziwych rachunków, kopii danych, kluczy podpisu ani haseł.
