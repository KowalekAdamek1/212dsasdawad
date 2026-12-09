# AutoFarm – Fabric 1.21.11

AFK farmienie upraw i genblocków (GenCash), ładne animowane GUI, wizualizacje 3D i własne animacje machania.

## Sterowanie
| Klawisz | Akcja |
|---|---|
| **Prawy Shift** | Otwórz GUI |
| **R** | Włącz / wyłącz AutoFarm |
| *(brak – ustaw w Sterowaniu)* | Dodaj blok z celownika do listy |

## Funkcje
**AutoFarm**
- Tryby: **Default** (1 blok, normalne tempo), **Fast** (bez przerw między blokami, do 4/tick), **Fastest** (brush – wszystkie bloki w zasięgu NARAZ).
- **Range** 1.0–6.0 (suwak), **Delay** 0–500 ms (suwak), limit bloków/tick dla Fastest (anty-kick).
- Pszenica, marchew, ziemniaki, buraki, brodawka, arbuzy/dynie, trzcina; „tylko dojrzałe” + **auto sadzenie**.
- **Genblocki** (kamień, rudy, bloki rud, obsydian…) + **własna lista bloków** (dodawana z celownika).
- Auto narzędzie, ochrona narzędzia, obracanie głowy, pauza w skrzyniach.

**Visuale 3D**: pulsujący box celu z paskiem postępu, animowany pierścień zasięgu, podgląd brusha, efekt „ghost” po zniszczeniu bloku, tryb przez ściany, HUD ze statystykami (bloki/min).

**Animacje**: Vanilla / Smooth / Spin / Slide / Punch / Swirl, szybkość machania, skala i pozycja przedmiotu w ręce.

**GUI**: 5 zakładek, 6 motywów kolorystycznych, krycie panelu, animacje otwierania, przełączników, suwaków i zakładek.

## Jak działa Fastest (brush)
Wszystkie bloki, które da się zniszczyć **natychmiast** (uprawy, genblocki gdy masz Efficiency/Haste), są kopane w jednym ticku – tyle ile mieści się w zasięgu (max = limit/tick). Bloki wymagające dłuższego kopania serwer pozwala kopać tylko po jednym, więc wtedy mod kopie je kolejno bez przerw.

## Działanie na serwerach
Kopanie idzie przez normalny mechanizm gry (te same pakiety co ręczne kopanie). Wskazówki:
- Range powyżej ~5.0 część serwerów odrzuca (vanilla/Paper sprawdza zasięg).
- Przy Fastest ustaw limit/tick 8–16, żeby nie dostać kicka za spam pakietów.
- Antycheaty mogą to wykryć – używaj tam, gdzie AFK farmienie jest dozwolone.

## Budowanie .jar
**Opcja A – na Windowsie:** zainstaluj JDK 21 (Adoptium Temurin 21), rozpakuj zip, kliknij `ZBUDUJ.bat`. Jar pojawi się w `build\libs\`.

**Opcja B – bez instalowania niczego (GitHub):** wrzuć folder do nowego repo na GitHubie → zakładka **Actions** → „Build AutoFarm” → po ~3 min pobierz `autofarm-jar` z artefaktów.

Do `mods` wrzuć `autofarm-1.0.0.jar` + **Fabric API** (dla 1.21.11). Config: `config/autofarm.json`.
