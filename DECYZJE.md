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
