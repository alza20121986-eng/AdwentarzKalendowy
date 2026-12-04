ADVENTCALENDAR 1.0.0
Paper 1.18.2 / Java 17

BUDOWANIE:
1. Zainstaluj JDK 17 oraz Maven.
2. Otworz terminal w folderze projektu (tam, gdzie jest pom.xml).
3. Uruchom: mvn clean package
4. Gotowy plik znajdziesz w target/AdventCalendar-1.0.0.jar

INSTALACJA:
1. Zatrzymaj serwer.
2. Skopiuj JAR do folderu plugins.
3. Uruchom serwer.
4. Edytuj plugins/AdventCalendar/config.yml i wykonaj restart.

KOMENDY:
 /kalendarz                         - otwiera kalendarz
 /edytujkalendarz                   - otwiera edytor (OP / adventcalendar.admin)
 /wybierzmiejscenakalendarza        - stawia niewidzialny, klikalny armor stand w miejscu gracza
 /usunietynpc                       - usuwa NPC

EDYCJA:
W /edytujkalendarz trzymaj przedmiot w głównej ręce i kliknij dzień, aby zmienić jego ikonę.
Komendy nagrody edytuj w config.yml w rewards.<dzień>.commands.
Komendy wykonywane są przez konsolę; {player} oznacza nick odbierającego.

UWAGI:
- NPC jest własnym, prostym NPC opartym o niewidzialny ArmorStand; nie wymaga Citizens.
- Odbieranie jest dostępne w grudniu od danego dnia (np. 4 grudnia można odebrać dni 1-4).
- Każdy dzień można odebrać raz na rok.
- To projekt źródłowy Maven. Plik JAR buduje się poleceniem z sekcji BUDOWANIE.
