# Meccha Crafterleon (Fabric / Quilt, Minecraft 26.1.2)

Fanowski mod inspirowany gra MECCHA CHAMELEON. Kod i grafiki wlasne.

## Budowanie
Potrzebujesz JDK 25.
- Na komputerze: `gradlew.bat build` (Windows) albo `./gradlew build`
- Bez instalowania: wrzuc folder na GitHub, zakladka Actions, pobierz artefakt "meccha-crafterleon"

Gotowy plik: `build/libs/meccha-crafterleon-1.1.0.jar`.
Wrzuc go razem z Fabric API do folderu `mods` (serwer i kazdy gracz).

## Granie
- `/meccha start` (90 s malowania, 240 s szukania), wymaga operatora / cheatow
- `/meccha start 60 180 Nick` wlasne czasy i wybrany szukajacy
- `/meccha stop`
- **R** otwiera malowanie. Najpierw popatrz na blok, do ktorego chcesz sie upodobnic.
- Po czasie malowania szukajacy dostaje pistolet. Prawy przycisk strzela (40 blokow, 1 strzal na sekunde).

W "Pedzel: tekstura" kliknij sciane modelu albo "Caly model".
Bloki barwione przez biom (trawa, liscie) maja szara teksture: uzyj palety i Ciemniej/Jasniej.
