# Moje Opłaty: projekt wersji 1

Stan: **zatwierdzony przez właściciela 31.12.2026**. Zmiany zakresu wymagają nowej zgody.

Wszystkie kwoty w tym dokumencie są zmyślone. Repozytorium jest publiczne, więc prawdziwe rachunki, kopie i plik z historią nigdy do niego nie trafiają.

## 1. Po co

Właściciel od 13 lat prowadzi domowe opłaty w arkuszu. Arkusz jest nieczytelny i nie pokazuje, czy rachunek wzrósł przez cenę, czy przez zużycie. Aplikacja ma:

1. pokazać, co i kiedy trzeba zapłacić,
2. pokazać rok miesiąc po miesiącu,
3. wyjaśnić, skąd wzięła się zmiana rachunku.

**Miernik sukcesu:** do 30.04.2027 w aplikacji są wszystkie rachunki od stycznia, a dane udało się raz odtworzyć z kopii.
**Porzucamy, gdy:** przez 2 miesiące z rzędu nie są wpisywane rachunki.

## 2. Zakres

**W wersji 1:** płatności, tabela roku, analiza kategorii, szczegóły rachunku, dodawanie i poprawianie rachunków z pozycjami jak na fakturze, własne kategorie i opłaty, przypomnienia, kopia na Dysku Google i odtwarzanie, import historii, aktualizacje, logi, wygląd dzienny i nocny.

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

**Skąd biorą się ceny prądu i wody**

| Podejście | Dlaczego tak lub nie |
|---|---|
| **Pozycje na rachunku z cenami z poprzedniego (wybrane przez właściciela)** | formularz wygląda jak faktura, poprawia się tylko to, co inne, nowe ceny zapamiętują się same |
| Osobny ekran cen i automatyczny podział rachunku | trzeba pamiętać o drugim ekranie, a wynik zgadzał się na 24 z 29 faktur zamiast na 28 |

## 5. Ekrany

Wzorem jest zatwierdzona makieta. Nawigacja: pasek zakładek u góry (Płatności, Rok, Analiza, Opłaty, Ustawienia) i przycisk „Dodaj rachunek” widoczny zawsze. Układ działa w poziomie, w pionie i w podzielonym ekranie. Poniżej 1000 dp panele układają się jeden pod drugim.

### 5.1 Płatności (ekran startowy)
- Cztery liczby: do końca miesiąca, po terminie, najbliższa, średni miesiąc.
- Oś dwóch miesięcy: słupki pewne wypełnione, prognozy przerywane.
- Lista: data, nazwa, za ile dni, kwota, „Zapłacone”. Zaległe na górze, z tekstem „po terminie”, nie samym kolorem.
- Wykresy: ile pieniędzy potrzeba narastająco, podział na kategorie, 13 lat bez kredytu.
- „Zapłacone” działa od razu i daje 6 sekund na „Cofnij”. Datę zapłaty można potem poprawić w szczegółach.
- Pusto: „Wszystko zapłacone. Następna płatność: …”.

### 5.2 Rok
- Wybór roku, wydatki miesięczne według kategorii, ten rok i poprzedni bez kredytu.
- Tabela: kategorie i ich opłaty w wierszach, miesiące w kolumnach, suma, zmiana rok do roku, wykres wielu lat.
- Kategoria ma własną sumę w każdym miesiącu. Można ją zwinąć, osobno albo wszystkie naraz. Kategoria z jedną opłatą jest na początku zwinięta.
- Cieniowanie w wierszu: od najtańszego do najdroższego miesiąca danej opłaty. Stała kwota ma jeden jasny odcień.
- Dotknięcie miesiąca wyróżnia kolumnę. Dotknięcie kwoty otwiera szczegóły.

### 5.3 Analiza
- Wybór opłaty albo całej kategorii („Razem”).
- **Prąd:** koszt, zużycie, skąd zmiana, cena kWh, opłaty stałe, każdy rachunek (kWh i zł), składniki w latach.
- **Woda:** koszt, zużycie ciepłej i zimnej, skąd zmiana, poziom cen, każdy rachunek.
- **Inne opłaty z pozycjami i zużyciem** (np. gaz po przestawieniu): koszt, zużycie, skąd zmiana.
- **Pozostałe:** koszt w latach, miesiąc po miesiącu, zmiany kwoty.

### 5.4 Szczegóły rachunku
- Kwota, zużycie, okres, zmiana wobec rachunku sprzed roku, pozycje w tym samym układzie co w formularzu, wykres przyczyn, przejście do sąsiednich rachunków.
- „Edytuj” i „Usuń”. Usunięcie można cofnąć przez 6 sekund.
- Przy pozycjach zawsze widać źródło: „z faktury” albo „wyliczone ze stawek”.

### 5.5 Dodaj rachunek
Wybór opłaty, pogrupowany w kategorie, i „Nowa opłata”. Brakujące w tym miesiącu są oznaczone.

**Opłaty z pozycjami (prąd, woda i każda, którą właściciel tak ustawi): formularz jak faktura**
1. **Góra:** zużycie, kwota do zapłaty, okres, termin. Przy wodzie zamiast zużycia stany liczników z podpowiedzią poprzednich.
2. **Pozycje:** wszystkie opłaty z poprzedniego rachunku z wypełnionymi cenami. Kolumny: pozycja, ilość, cena, wartość, zmiana wobec poprzedniego. Ilości i wartości liczą się same, poprawia się tylko ceny.
3. **Sprawdzenie:** netto, VAT, suma pozycji, kwota z rachunku i wynik „kwota się zgadza” albo „różnica”.

Zasady:
- Zmieniona cena jest wyróżniona i ma opis, np. „+3,7%, było 0,5000”.
- **Po zapisaniu rachunku, który się zgadza, jego ceny podpowiadają się na następnym.** Aplikacja mówi, które zapamiętała.
- Gdy jest różnica, rachunek można zapisać, ale zmienione ceny **nie przechodzą dalej**. Dzięki temu literówka nie psuje kolejnych rachunków.
- „Cena zmieniła się w trakcie okresu” dodaje datę i drugą kolumnę cen. kWh i miesiące przed zmianą są wyliczone z dni i można je poprawić według faktury. Zmian w jednym okresie może być kilka. Na następny rachunek przechodzą ceny z ostatniej kolumny.
- „Dodaj pozycję”: nazwa, cena i sposób liczenia: za kWh lub m³, za miesiąc albo jednorazowo. Jednorazowa (ulga, korekta) nie przechodzi dalej. Pozycja dodana po zmianie cen liczy się od daty zmiany.
- Pozycja z ceną 0 znika z następnego rachunku.
- Liczbę miesięcy opłat stałych i VAT można zmienić.

**Pozostałe:** kwota i termin, obok poprzednie kwoty. Gaz zaczyna w ten sposób, a właściciel może go przestawić na rachunek z pozycjami.

Szkic przetrwa obrót, wyjście i zabicie procesu.

### 5.6 Opłaty i kategorie
Lista opłat w kategoriach: średnio na miesiąc dla każdej, razem rocznie, ile opłat nie ma kwoty. Obok, tylko do odczytu: ceny prądu i wody z ostatniego rachunku i historia zmian.

**Dodanie lub zmiana opłaty:** nazwa, kategoria (albo „Nowa kategoria” od razu w tym samym formularzu) i skąd kwota:

| Skąd kwota | Dla czego | Co się wypełnia |
|---|---|---|
| Stała kwota | czynsz, abonament | kwota, pierwsza płatność, jak często, przypomnienie, ostatnia płatność |
| Kwota z rachunku | gaz, przedszkole | jak często, przypomnienie. Kwota dopiero z rachunkiem |
| Rachunek z pozycjami | prąd, gaz | jednostka zużycia, VAT, lista pozycji: nazwa, jak liczyć (za jednostkę albo za miesiąc), cena |

- Rodzaj można zmienić później. Wcześniejsze rachunki zostają bez zmian.
- Prąd i woda są ustawione na stałe jako rachunki z pozycjami, bo opierają się na nich wykresy zużycia i cen.
- Podwyżka stałej kwoty to nowa kwota z datą. Wcześniejsze miesiące się nie zmieniają.
- Nowa stała opłata od razu pojawia się w Płatnościach.

**Dodanie lub zmiana kategorii:** nazwa i kolejność. Kolor dobiera aplikacja. Kategorii może być dowolnie dużo.

**Zasady, które chronią historię:**
- Opłaty z rachunkami nie da się usunąć. Wpisuje się ostatnią płatność i znika z terminów, a historia zostaje.
- Opłatę bez rachunków można usunąć, z „Cofnij”.
- Usunąć można tylko pustą kategorię. Najpierw trzeba przenieść jej opłaty.
- Przeniesienie opłaty przenosi całą jej historię, więc zmienia sumy obu kategorii także w poprzednich latach. Sumy lat się nie zmieniają.
- Dwie opłaty albo dwie kategorie nie mogą mieć tej samej nazwy.

### 5.7 Ustawienia
- Kopia: konto, data ostatniej, „Zrób kopię teraz”, lista kopii, „Odtwórz”.
- Wygląd: jak w tablecie, dzień, noc. Przypomnienia. Aktualizacja. Logi.

Każdy ekran obsługuje cztery stany: ładowanie, dane, pusto, błąd.

## 6. Dane

Kwoty w groszach jako liczby całkowite. Ceny jednostkowe w stutysięcznych złotego. Daty bez godziny i strefy. Miesiąc jako `rrrr-mm`.

| Tabela | Najważniejsze pola |
|---|---|
| `kategoria` | nazwa, kolejność, numer koloru |
| `oplata` | kategoria, nazwa, skąd kwota: stała, z rachunku, z pozycjami; czy zwrot, czy stany liczników, jednostka zużycia, VAT, co ile miesięcy, dzień, przypomnienie w dniach, pierwszy i ostatni miesiąc |
| `kwota_oplaty` | opłata, od miesiąca, kwota |
| `rachunek` | opłata, miesiąc, kwota, termin, zapłacony, data zapłaty, czy pozycje się zgadzają, uwaga |
| `zuzycie` | rachunek, okres od i do, ilość w jednostce opłaty |
| `odczyt_wody` | rachunek, zużycie ciepłej i zimnej, stany liczników |
| `pozycja` | rachunek, nazwa, rodzaj składnika, sposób liczenia, od, do, ilość, cena, wartość, VAT, źródło: z faktury lub wyliczona |
| `szkic` | opłata, treść formularza |
| `wzor_pozycji` | opłata, nazwa, jak liczyć, cena: tylko do pierwszego rachunku |

- Nie ma osobnej tabeli cen. Podpowiadane ceny to pozycje z ostatniego rachunku tej opłaty, który się zgadza, a przy pierwszym rachunku wzór z formularza opłaty. Poprawienie starego rachunku nie zmienia nowszych.
- Miesiąc rachunku to miesiąc terminu płatności. Tak samo liczył arkusz.
- Jedna stała opłata daje najwyżej jeden rachunek na miesiąc. Każde ubezpieczenie i każdy przegląd to osobna opłata. Historia ubezpieczeń jest w arkuszu w jednej kolumnie, więc trafia do osobnej, zakończonej opłaty.
- Rachunki ze stałych opłat powstają na 60 dni naprzód. Ponowne uruchomienie nie tworzy duplikatów.
- W jednym miesiącu może być kilka rachunków tej samej opłaty. Tabela pokazuje sumę, a dotknięcie otwiera listę do wyboru.
- **Prognoza** nie jest zapisywana. To kwota tej samej opłaty sprzed roku, pokazywana, dopóki nie ma prawdziwego rachunku.

### Kategorie

| Kategoria | Opłaty |
|---|---|
| 1. Mieszkanie | czynsz, woda, prąd, gaz, zwrot za ogrzewanie, podatek od nieruchomości, użytkowanie wieczyste, śmieci |
| 2. Media | internet, telefon, Netflix, Disney+, Amazon Prime, PS Plus |
| 3. Kredyty | kredyt samochodowy, kredyt mieszkaniowy (zakończony) |
| 4. Ubezpieczenia i auta | ubezpieczenia, przeglądy |
| 5. Dziecko i zdrowie | przedszkole, zajęcia dodatkowe, opieka zdrowotna |

Kategorie 1 i 2 określił właściciel, 3–5 to propozycja na start. Wszystkie można zmienić, a nowe dodać (punkt 5.6).

**Kolory:** pierwszych 8 kategorii ma własny kolor, sprawdzony na jasnym i ciemnym tle, także pod kątem ślepoty barw. Od dziewiątej wszystkie są szare i odróżnia je nazwa. Kategoria zachowuje kolor po zmianie nazwy i kolejności. Na wykresach kategorie układają się według numeru koloru, a w tabelach według kolejności właściciela.

## 7. Obliczenia

### 7.1 Suma pozycji
1. Wartość pozycji = ilość × cena, zaokrąglona do grosza. Ilość to kWh, m³, miesiące albo 1.
2. Wartości sumujemy osobno dla każdej stawki VAT, doliczamy VAT i zaokrąglamy. Ceny wody są brutto, więc bez doliczania.
3. Po zmianie cen każdy odcinek okresu liczy się osobno, z własnymi cenami i VAT.

**Podpowiedzi, które można poprawić:** miesiące to liczba pierwszych dni miesiąca w okresie. kWh przed zmianą cen to zużycie × dni przed zmianą / wszystkie dni, zaokrąglone do pełnych.

**Przykład:** 300 kWh × 0,5000 zł = 150,00 zł, 2 miesiące × 10,00 zł = 20,00 zł. Netto 170,00 zł, VAT 23% to 39,10 zł, razem 209,10 zł.

**Sprawdzenie:** na 29 prawdziwych fakturach z lat 2014–2026 ten sposób daje kwotę z faktury z dokładnością do 4 groszy w 28 przypadkach. Wyjątek z 2014 roku ma opłaty naliczone za części miesiąca i wymaga dodanej pozycji. W 19 z 29 faktur cena zmieniła się w trakcie okresu, więc druga kolumna cen to częsty przypadek, a nie dodatek.

### 7.2 Woda
Pozycje: woda i ścieki za wszystkie m³, podgrzanie tylko za ciepłą. Zużycie to różnica stanów liczników.

### 7.3 Kiedy kwota się zgadza
Różnica do 10 groszy to „zgadza się”. Większa pokazuje ostrzeżenie i zapisuje się jako „ulgi i korekty”.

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
| kategorie 1–8 | `#257DE0` `#F47230` `#00B894` `#F2A600` `#EE7FAC` `#6A4BD8` `#6FA31A` `#B0479E` | `#338CED` `#E76624` `#00A888` `#D28E05` `#E24D8B` `#8F74F0` `#7A9E22` `#C062B4` |

- Kolor kategorii jest wszędzie ten sam. Czerwień oznacza tylko problem.
- Wykresy rysujemy sami w Compose, bez dodatkowej biblioteki. Oś zaczyna się od zera, a dotknięcie pokazuje dokładną wartość.
- Bez drugiej skali na jednym wykresie. Pola dotyku co najmniej 48 dp. Działa przy czcionce 200% i z TalkBack, który odczytuje podsumowanie wykresu.

## 13. Testy

**Automatyczne:** suma pozycji i VAT, podział okresu przy zmianie cen, przenoszenie cen na następny rachunek (i brak przenoszenia przy różnicy), dodanie i przeniesienie opłaty bez zmiany sum lat, blokada usunięcia opłaty z historią, miesiące opłat stałych, skąd zmiana, zaokrąglenia, powstawanie rachunków bez duplikatów, przełom roku i luty, migracje bazy, kopia i odtworzenie w obie strony, uszkodzona kopia, ViewModele oraz główna ścieżka: dodaj rachunek, sprawdź kwotę, zapłać.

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
| 0.005 | Płatności, opłaty i kategorie, przypomnienia |
| 0.006 | dodawanie rachunków z pozycjami, zapamiętywanie cen, sprawdzanie kwoty |

Po każdej wersji właściciel sprawdza ją na tablecie i dopiero wtedy akceptuje wydanie. Kopia powstaje **przed** funkcjami, które pozwalają zmieniać dane.

## 15. Ryzyka

| Ryzyko | Co robimy |
|---|---|
| Google cofnie zgodę albo zablokuje dostęp do Dysku | dane są lokalnie, jest eksport do pliku przez systemowe okno |
| Samsung blokuje instalację spoza sklepu | instrukcja w aplikacji |
| W 2027 Google wymaga weryfikacji aplikacji spoza sklepu | rejestracja pakietu na koncie z ograniczoną dystrybucją po pierwszym buildzie |
| Zgubiony klucz podpisu | nowa instalacja i odtworzenie z kopii |
| Dostawca zmieni sposób rozliczania | pozycje można dodać, usunąć i poprawić, a różnica nie blokuje zapisu |

## 16. Zostawione wykonawcy

Nazwy klas i pakietów, podział na funkcje Compose, dokładny czas ponowień kopii, sposób rysowania wykresów, treść drobnych komunikatów zgodna z punktem 5 zasad.
