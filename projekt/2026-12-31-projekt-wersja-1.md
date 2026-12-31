# Moje Opłaty: projekt wersji 1

Stan: **do zatwierdzenia przez właściciela**. Kod powstaje dopiero po zatwierdzeniu.

Wszystkie kwoty w tym dokumencie są zmyślone. Repozytorium jest publiczne, więc prawdziwe rachunki, kopie i plik z historią nigdy do niego nie trafiają.

## 1. Po co

Właściciel od 13 lat prowadzi domowe opłaty w arkuszu. Arkusz jest nieczytelny i nie pokazuje, czy rachunek wzrósł przez cenę, czy przez zużycie. Aplikacja ma:

1. pokazać, co i kiedy trzeba zapłacić,
2. pokazać rok miesiąc po miesiącu,
3. wyjaśnić, skąd wzięła się zmiana rachunku.

**Miernik sukcesu:** do 30.04.2027 w aplikacji są wszystkie rachunki od stycznia, a dane udało się raz odtworzyć z kopii.
**Porzucamy, gdy:** przez 2 miesiące z rzędu nie są wpisywane rachunki.

## 2. Zakres

**W wersji 1:** płatności, tabela roku, analiza kategorii, szczegóły rachunku, dodawanie i poprawianie rachunków, stałe opłaty, ceny prądu i wody, przypomnienia, kopia na Dysku Google i odtwarzanie, import historii, aktualizacje, logi, wygląd dzienny i nocny.

**Poza wersją 1:** telefon, komputer, synchronizacja, drugi użytkownik, odczyt PDF i zdjęć, bieżące wydatki (zakupy, paliwo, naprawy), przychody, połączenie z bankiem, widżet.

**Granica:** wpisujemy tylko to, co się powtarza i ma termin.

**Porażką będzie, jeśli:** kopia okaże się nie do odtworzenia, aplikacja pokaże inną sumę niż arkusz albo dodanie rachunku zajmie więcej niż minutę.

## 3. Ograniczenia

- Jedno urządzenie: Galaxy Tab S11, Android 17. `minSdk` 36, `targetSdk` 37, o ile narzędzia budowania go obsługują, inaczej 36.
- `applicationId`: `io.github.marionator5000.rachunki`. Nie zmienia się nigdy.
- Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager, Coroutines i Flow, KSP. Zależności wstrzykiwane ręcznie, bo aplikacja jest mała. Jeden moduł, pakiety według funkcji.
- Dokładne wersje bibliotek ustala plan prac po sprawdzeniu w oficjalnych źródłach. Bez wersji alfa i beta.
- Wszystko poza kopią i aktualizacją działa bez internetu.
- Każde wydanie wymaga zgody właściciela na konkretny numer i zatwierdzenia w środowisku `Moje Opłaty_wydanie`.

## 4. Rozważone podejścia

| Podejście | Dlaczego tak lub nie |
|---|---|
| **Natywna aplikacja, dane w Room (wybrane)** | działa bez internetu, przypomina o terminach, nie potrzebuje serwera |
| Strona WWW działająca offline | taniej, ale bez pewnych przypomnień |
| Aplikacja i strona z Firebase | potrzebne tylko przy kilku urządzeniach, a zostało jedno |

| Kopia zapasowa | Dlaczego tak lub nie |
|---|---|
| **Drive API, zakres `drive.file` (wybrane)** | widoczne pliki, wiele wersji, brak dostępu do reszty Dysku |
| Plik wskazany w systemowym oknie | jeden plik, działanie w tle niepewne |
| Kopia wbudowana w Androida | niewidoczna, tylko ostatnia wersja. Wyłączamy ją, żeby nie odtworzyła starych danych obok naszej kopii |

## 5. Ekrany

Wzorem jest zatwierdzona makieta. Nawigacja: pasek zakładek u góry (Płatności, Rok, Analiza, Stałe i ceny, Ustawienia) i przycisk „Dodaj rachunek” widoczny zawsze. Układ działa w poziomie, w pionie i w podzielonym ekranie. Poniżej 1000 dp panele układają się jeden pod drugim.

### 5.1 Płatności (ekran startowy)
- Cztery liczby: do końca miesiąca, po terminie, najbliższa, średni miesiąc.
- Oś dwóch miesięcy: słupki pewne wypełnione, prognozy przerywane.
- Lista: data, nazwa, za ile dni, kwota, „Zapłacone”. Zaległe na górze, z tekstem „po terminie”, nie samym kolorem.
- Wykresy: ile pieniędzy potrzeba narastająco, podział na grupy, 13 lat bez kredytu.
- „Zapłacone” działa od razu i daje 6 sekund na „Cofnij”. Datę zapłaty można potem poprawić w szczegółach.
- Pusto: „Wszystko zapłacone. Następna płatność: …”.

### 5.2 Rok
- Wybór roku, wydatki miesięczne według grup, ten rok i poprzedni bez kredytu.
- Tabela: opłaty w wierszach, miesiące w kolumnach, suma, zmiana rok do roku, wykres wielu lat.
- Cieniowanie w wierszu: od najtańszego do najdroższego miesiąca danej opłaty. Stała kwota ma jeden jasny odcień.
- Dotknięcie miesiąca wyróżnia kolumnę. Dotknięcie kwoty otwiera szczegóły.

### 5.3 Analiza
- Wybór kategorii.
- **Prąd:** koszt, zużycie, skąd zmiana, cena kWh, opłaty stałe, każdy rachunek (kWh i zł), składniki w latach.
- **Woda:** koszt, zużycie ciepłej i zimnej, skąd zmiana, poziom cen, każdy rachunek.
- **Pozostałe:** koszt w latach, miesiąc po miesiącu, zmiany kwoty.

### 5.4 Szczegóły rachunku
- Kwota, zużycie, okres, zmiana wobec rachunku sprzed roku, pozycje, wykres przyczyn, przejście do sąsiednich rachunków.
- „Edytuj” i „Usuń”. Usunięcie można cofnąć przez 6 sekund.
- Przy pozycjach zawsze widać źródło: „z faktury” albo „wyliczone ze stawek”.

### 5.5 Dodaj rachunek
- U góry kategorie, których brakuje w tym miesiącu.
- **Prąd:** kWh, okres od (dzień po poprzednim), okres do, kwota, termin.
- **Woda:** stan licznika ciepłej i zimnej z podpowiedzią poprzedniego, kwota, termin. Po wymianie licznika można wpisać zużycie zamiast stanu.
- **Pozostałe:** kwota i termin.
- Obok na żywo: wyliczenie i wynik „kwota się zgadza” albo „różnica”. Różnica **nie blokuje** zapisu.
- Szkic przetrwa obrót, wyjście i zabicie procesu.

### 5.6 Stałe i ceny
- Lista stałych opłat: średnio na miesiąc, rocznie, do uzupełnienia.
- Opłata: nazwa, kategoria, kwota, co ile miesięcy, dzień, przypomnienie, ostatnia płatność.
- Podwyżka to nowa kwota z datą. Wcześniejsze miesiące się nie zmieniają.
- Ceny: data obowiązywania i tylko te stawki, które się zmieniły. Obok widać skutek w złotych i procentach.

### 5.7 Ustawienia
- Kopia: konto, data ostatniej, „Zrób kopię teraz”, lista kopii, „Odtwórz”.
- Wygląd: jak w tablecie, dzień, noc. Przypomnienia. Aktualizacja. Logi.

Każdy ekran obsługuje cztery stany: ładowanie, dane, pusto, błąd.

## 6. Dane

Kwoty w groszach jako liczby całkowite. Ceny jednostkowe w stutysięcznych złotego. Daty bez godziny i strefy. Miesiąc jako `rrrr-mm`.

| Tabela | Najważniejsze pola |
|---|---|
| `kategoria` | nazwa, grupa (1 z 5), rodzaj: prąd, woda, zwykła, kolejność |
| `oplata` | kategoria, nazwa, co ile miesięcy, dzień, przypomnienie w dniach, pierwszy i ostatni miesiąc |
| `kwota_oplaty` | opłata, od miesiąca, kwota |
| `rachunek` | kategoria, opłata (jeśli stała), miesiąc, kwota, termin, zapłacony, data zapłaty, źródło, uwaga |
| `odczyt_pradu` | rachunek, okres od i do, kWh |
| `odczyt_wody` | rachunek, zużycie ciepłej i zimnej, stany liczników |
| `pozycja` | rachunek, składnik, od, do, ilość, cena netto, wartość netto, VAT |
| `stawka` | rodzaj, obowiązuje od, składniki, VAT |
| `szkic` | kategoria, treść formularza |

- Miesiąc rachunku to miesiąc terminu płatności. Tak samo liczył arkusz.
- Jedna stała opłata daje najwyżej jeden rachunek na miesiąc. Ubezpieczenia i przeglądy to osobne opłaty w jednej kategorii.
- Rachunki ze stałych opłat powstają na 60 dni naprzód. Ponowne uruchomienie nie tworzy duplikatów.
- W jednym miesiącu może być kilka rachunków tej samej kategorii. Tabela pokazuje sumę, a dotknięcie otwiera listę do wyboru.
- **Prognoza** nie jest zapisywana. To kwota tej samej kategorii sprzed roku, pokazywana, dopóki nie ma prawdziwego rachunku.

### Grupy i kategorie

| Grupa | Kategorie |
|---|---|
| 1. Kredyty | kredyt mieszkaniowy (zakończony), kredyt samochodowy |
| 2. Dom, auta i polisy | czynsz, ubezpieczenia, przeglądy aut, podatek od nieruchomości, użytkowanie wieczyste, śmieci, zwrot za ciepło |
| 3. Prąd, woda, gaz | prąd, woda, gaz |
| 4. Dziecko i zdrowie | przedszkole, zajęcia dodatkowe, opieka zdrowotna |
| 5. Internet i abonamenty | internet z HBO Max, telefon, Netflix, Amazon Prime, Disney+, PS Plus |

Nową kategorię można dodać przy tworzeniu stałej opłaty. Wybiera się wtedy grupę. Grup nie można dodawać, bo każda ma swój kolor.

## 7. Obliczenia

### 7.1 Prąd ze stawek
1. Okres rachunku dzielimy na odcinki, w których obowiązuje jedna stawka.
2. kWh rozdzielamy proporcjonalnie do liczby dni, z zaokrągleniem do pełnych kWh. Ostatni odcinek dostaje resztę.
3. Opłaty stałe naliczamy raz za każdy pierwszy dzień miesiąca w okresie, po stawce z tego dnia.
4. Każdy składnik zaokrąglamy do grosza netto, sumujemy osobno dla każdej stawki VAT i dopiero wtedy doliczamy VAT.

**Przykład:** okres 25.11–25.01 (62 dni), 310 kWh, nowa cena od 1.01. Do końca roku jest 37 dni, więc 310 × 37 / 62 = 185 kWh po starej cenie i 125 kWh po nowej. Opłaty stałe: grudzień po starej stawce, styczeń po nowej.

**Sprawdzenie:** na 29 prawdziwych fakturach z lat 2014–2026 wynik różni się o najwyżej 10 groszy w 24 przypadkach, w tym we wszystkich od 2024 roku. Pięć wyjątków (różnice od 0,24 zł do 6,57 zł):

- opłaty stałe naliczone za niepełne miesiące (2 faktury),
- opłata stała po starej stawce mimo zmiany w okresie (1),
- okres zaczynający się drugiego dnia miesiąca (1),
- wymiana licznika w trakcie okresu (1).

Dlatego różnica nigdy nie blokuje zapisu. Test sprawdza sposób podziału, a nie same ceny: stawki pochodzą z tych samych faktur. Po podwyżce aplikacja policzy dobrze dopiero po wpisaniu nowych cen.

### 7.2 Woda ze stawek
`zimna × (woda + ścieki) + ciepła × (woda + ścieki + podgrzanie)`, ceny z dnia końca okresu.

### 7.3 Kiedy kwota się zgadza
Różnica do 10 groszy to „zgadza się”. Większa pokazuje ostrzeżenie, a różnica zapisuje się jako „ulgi i korekty”.

### 7.4 Skąd zmiana
Dla dwóch okresów, gdzie `c` to średni koszt jednostki bez opłat stałych, a `u` to zużycie:

- cena = (c₂ − c₁) × (u₁ + u₂) / 2
- zużycie = (u₂ − u₁) × (c₁ + c₂) / 2
- opłaty stałe = różnica sum opłat stałych
- ulgi i korekty = reszta

Składniki zawsze sumują się do całej zmiany. Przy wodzie zużycie liczymy po stałych cenach, bo ciepły m³ jest droższy. Bieżący rok porównujemy tylko z tymi samymi miesiącami.

**Przykład:** 100 kWh po 1,00 zł, potem 120 kWh po 1,10 zł. Zmiana 32 zł = cena 11 zł + zużycie 21 zł.

Zaokrąglenie do złotych na ekranie nie może zepsuć sumy. Resztę dostaje składnik z największą ułamkową częścią.

## 8. Kopia i odtwarzanie

- Folder „Moje Opłaty – kopie” na Dysku. Pliki `moje-oplaty-rrrr-mm-dd-ggmm.json` i jeden `moje-oplaty.csv` do otwarcia na komputerze.
- Pliki nie są szyfrowane. Chroni je logowanie do konta Google właściciela.
- JSON zawiera numer wersji formatu, datę, wersję aplikacji, wszystkie tabele i sumę kontrolną.
- Kopia rusza 5 minut po ostatniej zmianie, gdy jest internet. Bez internetu czeka. Przy błędzie ponawia coraz rzadziej.
- Zostaje 30 najnowszych kopii. Starsze usuwamy dopiero po udanym zapisie nowej.
- Gdy ostatnia kopia ma ponad 7 dni, pojawia się powiadomienie i ostrzeżenie w Ustawieniach.
- Gdy zgoda Google wygaśnie, aplikacja prosi o ponowne połączenie i działa dalej lokalnie.

**Odtwarzanie:** pobranie, sprawdzenie sumy i wersji, pokazanie daty i liczby wpisów, potwierdzenie, zapis obecnych danych do osobnego pliku, podmiana w jednej transakcji. Błąd na dowolnym etapie zostawia obecne dane bez zmian. Kopia z nowszej wersji aplikacji jest odrzucana z komunikatem, żeby najpierw zaktualizować aplikację.

## 9. Import historii

Import używa **tego samego formatu i kodu co odtwarzanie**. Plik startowy z arkusza i faktur powstaje poza repozytorium, a właściciel wskazuje go w systemowym oknie wyboru pliku przy pierwszym uruchomieniu.

Po imporcie aplikacja pokazuje sumy lat. Muszą zgadzać się z arkuszem co do grosza. Wątpliwe wpisy trafiają do aplikacji bez zmian, z uwagą.

## 10. Przypomnienia

Raz dziennie rano aplikacja sprawdza terminy. Domyślnie przypomina 3 dni wcześniej i w dniu płatności, a o ubezpieczeniach i przeglądach 30 dni wcześniej. Trzy kanały powiadomień: terminy, kopia, aktualizacje. O zgodę prosimy przy pierwszej opłacie z terminem. Bez zgody aplikacja działa normalnie.

## 11. Aktualizacje i logi

Zgodnie z punktem 10 zasad właściciela.

- Sprawdzenie najwyżej raz na dobę i na żądanie. Plik `latest.json` w wydaniach GitHuba: numer, opis zmian, adres, SHA-256.
- Przed instalacją sprawdzamy SHA-256, nazwę pakietu i odcisk certyfikatu z `DECYZJE.md`.
- Jeśli system zablokuje instalację, aplikacja tłumaczy, jak na chwilę wyłączyć „Automatyczną blokadę” Samsunga.
- Logi: 5 plików po 1 MB, bez kwot, nazw opłat i adresów. Awaria zapisuje się przed zamknięciem, a następny start proponuje ekran logów.

## 12. Wygląd

Pismo: IBM Plex Sans, liczby IBM Plex Mono, dołączone do aplikacji. Narożniki 4 dp, cienkie obramowania, bez cieni.

| Rola | Dzień (Biały) | Noc (Popiół) |
|---|---|---|
| tło | `#F4F6F9` | `#232322` |
| panel | `#FFFFFF` | `#2F2F2D` |
| tekst | `#14181F` | `#F2F1EE` |
| tekst przygaszony | `#5A6473` | `#B5B3AD` |
| akcent | `#1765C1` | `#E8E3D6` |
| ostrzeżenie | `#B3261E` | `#FF8F87` |
| grupy 1–5 | `#257DE0` `#F47230` `#00B894` `#F2A600` `#EE7FAC` | `#338CED` `#E76624` `#00A888` `#D28E05` `#E24D8B` |

- Kolor grupy jest wszędzie ten sam. Czerwień oznacza tylko problem.
- Wykresy rysujemy sami w Compose, bez dodatkowej biblioteki. Oś zaczyna się od zera, a dotknięcie pokazuje dokładną wartość.
- Bez drugiej skali na jednym wykresie. Pola dotyku co najmniej 48 dp. Działa przy czcionce 200% i z TalkBack, który odczytuje podsumowanie wykresu.

## 13. Testy

**Automatyczne:** podział okresu i VAT, miesiące opłat stałych, skąd zmiana, zaokrąglenia, powstawanie rachunków bez duplikatów, przełom roku i luty, migracje bazy, kopia i odtworzenie w obie strony, uszkodzona kopia, ViewModele oraz główna ścieżka: dodaj rachunek, sprawdź kwotę, zapłać.

**Na prawdziwych danych, poza repozytorium:** sumy lat jak w arkuszu, 29 faktur za prąd z wynikiem jak w punkcie 7.1.

**Ręcznie na tablecie przed wydaniem:** lista z punktu 7 zasad.

**Odbiór wersji 1:**
1. Aktualizacja 0.001 → 0.002 zachowuje dane.
2. Celowa awaria zostawia log, z którego widać miejsce błędu.
3. Odinstalowanie, instalacja i odtworzenie z Dysku przywracają wszystkie wpisy.
4. Sumy lat zgadzają się z arkuszem co do grosza.
5. Dodanie rachunku za prąd trwa mniej niż minutę.

## 14. Kolejność prac

| Wersja | Zawartość |
|---|---|
| 0.001 | szkielet, wygląd dzień i noc, logi, aktualizacje |
| 0.002 | próba aktualizacji na tablecie |
| 0.003 | baza, import historii, kopia i odtwarzanie |
| 0.004 | Rok, Analiza, szczegóły rachunku |
| 0.005 | Płatności, stałe opłaty, przypomnienia |
| 0.006 | dodawanie rachunków, ceny, sprawdzanie kwoty |

Po każdej wersji właściciel sprawdza ją na tablecie i dopiero wtedy akceptuje wydanie. Kopia powstaje **przed** funkcjami, które pozwalają zmieniać dane.

## 15. Ryzyka

| Ryzyko | Co robimy |
|---|---|
| Google cofnie zgodę albo zablokuje dostęp do Dysku | dane są lokalnie, jest eksport do pliku przez systemowe okno |
| Samsung blokuje instalację spoza sklepu | instrukcja w aplikacji |
| W 2027 Google wymaga weryfikacji aplikacji spoza sklepu | rejestracja pakietu na koncie z ograniczoną dystrybucją po pierwszym buildzie |
| Zgubiony klucz podpisu | nowa instalacja i odtworzenie z kopii |
| Dostawca zmieni sposób rozliczania | pozycje można poprawić ręcznie, a różnica nie blokuje zapisu |

## 16. Zostawione wykonawcy

Nazwy klas i pakietów, podział na funkcje Compose, dokładny czas ponowień kopii, sposób rysowania wykresów, treść drobnych komunikatów zgodna z punktem 5 zasad.
