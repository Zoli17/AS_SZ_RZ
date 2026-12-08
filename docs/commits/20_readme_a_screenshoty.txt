KROK 20 - README, ARCHITEKTÚRA, DATABÁZA A SCREENSHOTY
==================================================

1. ČO PRIBUDLO

README.md v koreňovom priečinku je technická dokumentácia projektu.
Opisuje funkcie, rozdelenie zodpovedností v MVVM, tok jednej hry,
Room databázu, notifikácie, spustenie, build a stav overenia.
docs/screenshots obsahuje šesť snímok aktuálnej aplikácie: domov,
profil, nastavenia kvízu, otázku, históriu a rozbor odpovedí v detaile.
docs/kontrola_zadania.txt zachytáva kontrolu implementácie a obmedzenia overenia.

2. AKO README FUNGUJE

Markdown je textový formát. Znak # vytvorí nadpis, pomlčka položku
zoznamu a zápis [názov](cesta) odkaz na súbor alebo web.
Relatívna cesta sa vyhodnocuje od umiestnenia README v repozitári,
preto funguje aj na inom počítači a na GitHube po pushnutí súborov.
Screenshoty sú vložené cez HTML img s pevnou šírkou náhľadu;
ich pôvodné PNG zostávajú v docs/screenshots.

3. DIAGRAMY

Blok mermaid opisuje diagram pomocou textu, ktorý GitHub vykreslí.
flowchart zobrazuje komunikáciu medzi Compose UI, ViewModelmi,
repository, API, Room a WorkManagerom. Šípky ukazujú tok akcií a dát.
ER diagram zobrazuje tabuľky quiz_results a quiz_answers a väzbu 1:N.
PK je primárny kľúč, FK cudzí kľúč; nullable označuje možnú hodnotu null.
Diagram bol porovnaný s exportovanou Room schémou verzie 2.
README ďalej vysvetľuje unikátny index (quizId, position), prevod
zoznamu možností na JSON a migráciu 1 -> 2 bez vymazania histórie.

4. OVERENIE A ROZSAH

Všetky lokálne odkazy existujú, všetkých šesť screenshotov sa vizuálne
skontrolovalo a aktuálne assembleDebug prešlo. Úplná testovacia sada
sa pri písaní dokumentácie neopakovala; README rozlišuje predchádzajúce
automatické výsledky od používateľom potvrdenej kontroly na tablete.
Tento krok mení dokumentáciu a obrázky, nie správanie aplikácie.
Pri vytváraní snímok sa neuložil výsledok novej hry a nastavenie
otáčania emulátora sa obnovilo. Tablet sa týmto krokom nemenil.

5. SCHVÁLENIE

Používateľ schválil vytvorenie commitu 20 s aktuálnym časom.
Push ani publikovanie finálneho APK týmto pokynom neboli vyžiadané.
