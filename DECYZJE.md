# Decyzje

| Data | Decyzja | Powód | Odrzucona alternatywa |
|---|---|---|---|
| 2026-12-31 | Tylko tablet, Android 16 lub nowszy | Jedno urządzenie, brak synchronizacji i mniej wersji do testowania | Telefon i strona na komputer |
| 2026-12-31 | Dane lokalnie w Room, bez logowania i serwera | Działa bez internetu, nie trzeba utrzymywać serwera | Firebase |
| 2026-12-31 | Kopia na Dysku Google przez Drive API, zakres `drive.file` | Widoczne pliki, wiele wersji, dostęp tylko do własnych plików | Kopia wbudowana w Androida, plik wskazany ręcznie |
| 2026-12-31 | Wydania przez GitHub, wariant `github` | Bez opłat za konto w Google Play | Test wewnętrzny w Google Play |
| 2026-12-31 | Repozytorium publiczne | Darmowe budowanie i strona | Repozytorium prywatne i osobne `-releases` |
| 2026-12-31 | Odczyt PDF i zdjęć poza wersją 1 | Około 3 wpisy miesięcznie, duże ryzyko, mały zysk | Automatyczny odczyt faktur |
| 2026-12-31 | `applicationId` = `io.github.marionator5000.rachunki` | Neutralny, nie zależy od nazwy aplikacji | Identyfikator z nazwą |
| 2026-12-31 | Klucz podpisu ma tylko właściciel, a do wydań służy środowisko GitHub `Moje Opłaty_wydanie` z ręcznym zatwierdzaniem | Żadne wydanie nie wyjdzie bez zgody właściciela | Klucz w sekretach całego repozytorium |
| 2026-12-31 | Wygląd: „Konsola”, Biały na dzień i Popiół na noc | Wybór właściciela spośród makiet | Style Siatka i Kafle, 13 innych wersji nocnych |
| 2026-12-31 | Opłaty w kategoriach, m.in. Mieszkanie i Media. Na start 5, właściciel dodaje własne kategorie i opłaty | Wybór właściciela | Stała liczba kategorii |
| 2026-12-31 | Rachunek za prąd i wodę ma pozycje jak faktura, a ceny przechodzą na następny, gdy kwota się zgadza | Pomysł właściciela. Zgadza się na 28 z 29 faktur | Osobny ekran cen i automatyczny podział (24 z 29) |
| 2026-12-31 | Zależności składane ręcznie, bez Hilta | Jedna aktywność i kilka klas. Zasady dopuszczają to w prostej aplikacji | Hilt |
| 2026-12-31 | Jeden wariant bez „product flavors”, w logach `github` | Aplikacja nie trafi do Google Play, więc drugi wariant byłby martwy | Wariant `github` i `play` |
| 2026-12-31 | R8 usuwa i optymalizuje kod, ale nie zaciemnia nazw. `mapping.txt` jest przy wydaniu | Kod jest publiczny, więc mapowanie niczego nie ujawnia, a ślad błędu z tabletu od razu wskazuje klasę | Zaciemnianie i `mapping.txt` w prywatnym miejscu |
| 2026-12-31 | Pobieranie przez `HttpURLConnection`, wykresy i sieć bez dodatkowych bibliotek | Dwa zapytania do GitHuba nie uzasadniają zależności | OkHttp, Ktor |
| 2026-12-31 | Build testowy ma dopisek `.test` i wyłączone aktualizacje | Stoi obok wydania i nie miesza danych ani podpisów | Ten sam pakiet |
| 2026-12-31 | Biblioteki `play-services-auth` i `kotlinx-serialization-json` | Zgoda Google na Dysk nie ma innej wspieranej drogi, a plik kopii ma pilnować typów | Własne okno logowania, ręczny zapis JSON |
| 2026-12-31 | Room 3 z `AndroidSQLiteDriver` | Następca Room 2, bez dokładania własnego SQLite do APK | Room 2.8, `BundledSQLiteDriver` |
| 2026-12-31 | Uprawnienia `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` | Kopia w tle czeka na internet i przeżywa restart tabletu | Kopia tylko przy otwartej aplikacji |
| 2026-12-31 | Zostaje 18 najnowszych kopii i po jednej z 12 wcześniejszych miesięcy | Błąd zauważony po kilku miesiącach nadal ma dobrą kopię | 30 najnowszych |
| 2026-12-31 | Klucz testowy ma kopię na prywatnym Dysku właściciela i własnego klienta OAuth | Kopię na Dysku trzeba sprawdzić przed wydaniem | Próba dopiero w wydaniu |
| 2026-12-31 | Powiadomienie o zaległej kopii dopiero w 0.005 | O zgodę na powiadomienia pytamy raz, razem z przypomnieniami | Zgoda już w 0.003 |

## Klucz podpisu

Odcisk certyfikatu (SHA-256, jawny):

```
8B:A5:CC:31:4C:E1:D6:19:D8:17:8A:02:00:24:0D:F7:7F:C3:D3:68:1C:A6:D1:DB:3B:4B:1C:B9:9B:22:74:F5
```

Każde wydanie musi mieć ten odcisk. Inny oznacza, że aplikacji nie da się zaktualizować bez odinstalowania.
