# AS_SZ – kvízová aplikácia

Android aplikácia vytvorená pre predmet Mobilné výpočty podľa [zadania](https://android.mpage.sk/zadanie.php). Otázky získava z [Open Trivia DB](https://opentdb.com/), profil a výsledky uchováva lokálne. Používateľ môže hrať klasický kvíz alebo maratón, prezerať históriu a sledovať dennú výzvu.

## Funkcie

- **Profil:** meno a výber z troch obrázkových avatarov, trvalé uloženie cez DataStore a neskoršia úprava.
- **Nastavenia kvízu:** kategórie z API, ľubovoľná/ľahká/stredná/ťažká náročnosť, štyri možnosti alebo pravda/nepravda.
- **Klasický kvíz:** 10 otázok, náhodné poradie odpovedí, vyhodnotenie a výsledná štatistika.
- **Maratón:** hra do prvej chyby, otázky v dávkach po 50. Ďalšia dávka sa pripravuje pri zostávajúcich najviac 10 otázkach; medzi začiatkami požiadaviek je aspoň 5 sekúnd.
- **Čas:** limit 15 sekúnd na otázku, zaznamenanie času odpovede a celkového trvania hry. Vypršanie limitu sa počíta ako chyba.
- **História:** lokálne uložené dokončené hry, filter podľa kategórie, radenie podľa dátumu, počtu správnych odpovedí alebo najkratšieho času.
- **Detail hry:** otázky, všetky ponúkané odpovede, zvolená a správna odpoveď, čas odpovede a informácia o vypršaní limitu. Správna odpoveď je zelená, zvolená nesprávna červená.
- **Výzvy:** séria 7 dní s aspoň jednou hrou denne s úspešnosťou minimálne 80 % a osobný rekord maratónu.
- **Notifikácie:** nový rekord s otvorením detailu hry, večerná pripomienka neodohraného kvízu a pripomienka po troch dňoch nepoužívania.
- **Zdieľanie:** textový výsledok s kategóriou, skóre a časom cez systémovú ponuku Androidu (`Intent.ACTION_SEND`).

Rozhranie je po slovensky, otázky a názvy kategórií prichádzajú z API v angličtine. HTML entity z API sa dekódujú pred zobrazením. Pri chybe načítania aplikácia zobrazí vysvetlenie a možnosť opakovania.

## Ukážky obrazoviek

Snímky pochádzajú zo spustenej aplikácie na emulátore Pixel 7. Zachytávajú lokálny ukážkový profil a odohrané hry; konkrétne otázky sa menia podľa odpovede API.

| Domov a výzvy | Úprava profilu | Nastavenia kvízu |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-domov.png" width="230" alt="Domov, denná výzva a osobný rekord"> | <img src="docs/screenshots/02-profil.png" width="230" alt="Úprava mena a výber obrázkového avatara"> | <img src="docs/screenshots/03-nastavenia-kvizu.png" width="230" alt="Kategórie, náročnosť a herný režim"> |

| Otázka | História hier | Detail uloženej hry |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04-otazka.png" width="230" alt="Otázka s možnosťami a časovým limitom"> | <img src="docs/screenshots/05-historia.png" width="230" alt="Filtre a výsledky odohraných hier"> | <img src="docs/screenshots/06-detail-hry.png" width="230" alt="Rozbor otázok a farebne označených odpovedí"> |

## Architektúra

Aplikácia používa **MVVM s Repository vrstvou** a jednosmerným tokom dát. Compose obrazovky vykresľujú stav a posielajú používateľské akcie do ViewModelov. ViewModely vykonávajú asynchrónne operácie v korutinách a poskytujú `StateFlow`; UI ho sleduje cez `collectAsStateWithLifecycle()`.

```mermaid
flowchart TD
    UI[Jetpack Compose obrazovky] -->|akcie| VM[ViewModely]
    VM -->|StateFlow| UI
    VM --> PROFILE[ProfileRepository]
    VM --> QUIZ[QuizRepository / QuizDataSource]
    VM --> HISTORY[QuizHistoryRepository]
    PROFILE --> DS[DataStore: user_profile]
    QUIZ --> API[TriviaApi / TriviaNetwork]
    API --> NET[Retrofit + OkHttp + Gson]
    NET --> OTDB[Open Trivia DB]
    HISTORY --> DAO[QuizHistoryDao]
    DAO --> ROOM[(Room: quiz_history.db)]
    WORK[DailyReminderWorker] --> HISTORY
    WORK --> REMINDERS[DailyReminderRepository]
    REMINDERS --> RDS[DataStore: reminders]
    WORK --> NOTIFY[Systémové notifikácie]
```

Závislosti sa vytvárajú ručne v `MainActivity` a odovzdávajú cez konštruktory a ViewModel factories. Projekt nepoužíva Hilt ani Koin. `QuizDataSource` a rozhrania pre históriu/výzvy umožňujú v testoch nahradiť reálne zdroje údajov.

| Časť | Hlavné súbory a zodpovednosť |
| --- | --- |
| Vstup a navigácia | [MainActivity.kt](app/src/main/java/com/example/as_sz/MainActivity.kt) – vytvorenie závislostí, profil, domov, lobby a spodná navigácia. |
| Profil | [ProfileViewModel.kt](app/src/main/java/com/example/as_sz/ProfileViewModel.kt), [ProfileRepository.kt](app/src/main/java/com/example/as_sz/ProfileRepository.kt), [ProfileAvatar.kt](app/src/main/java/com/example/as_sz/ProfileAvatar.kt). |
| Sieť | [TriviaApi.kt](app/src/main/java/com/example/as_sz/TriviaApi.kt), [TriviaNetwork.kt](app/src/main/java/com/example/as_sz/TriviaNetwork.kt), [QuizRepository.kt](app/src/main/java/com/example/as_sz/QuizRepository.kt) – HTTP požiadavky, JSON, HTML decoding a premiešanie odpovedí. |
| Hra | [QuizViewModel.kt](app/src/main/java/com/example/as_sz/QuizViewModel.kt), [QuizQuestionScreen.kt](app/src/main/java/com/example/as_sz/QuizQuestionScreen.kt) – stav hry, časovač, ďalšie dávky, vyhodnotenie a uloženie. |
| História | [QuizHistoryRepository.kt](app/src/main/java/com/example/as_sz/QuizHistoryRepository.kt), [HistoryViewModel.kt](app/src/main/java/com/example/as_sz/HistoryViewModel.kt), [HistoryScreen.kt](app/src/main/java/com/example/as_sz/HistoryScreen.kt), [HistoryDetailScreen.kt](app/src/main/java/com/example/as_sz/HistoryDetailScreen.kt). |
| Výzvy a rekord | [DailyChallenge.kt](app/src/main/java/com/example/as_sz/DailyChallenge.kt), [ChallengeViewModel.kt](app/src/main/java/com/example/as_sz/ChallengeViewModel.kt), [MarathonRecordViewModel.kt](app/src/main/java/com/example/as_sz/MarathonRecordViewModel.kt). |
| Pripomienky | [DailyReminderScheduler.kt](app/src/main/java/com/example/as_sz/DailyReminderScheduler.kt), [DailyReminderWorker.kt](app/src/main/java/com/example/as_sz/DailyReminderWorker.kt), [DailyReminderRepository.kt](app/src/main/java/com/example/as_sz/DailyReminderRepository.kt). |
| Natívne funkcie | [AppNotifications.kt](app/src/main/java/com/example/as_sz/AppNotifications.kt), [QuizSharing.kt](app/src/main/java/com/example/as_sz/QuizSharing.kt), [QuizShareSummary.kt](app/src/main/java/com/example/as_sz/QuizShareSummary.kt). |

### Tok jednej hry

1. Lobby načíta kategórie a vytvorí `QuizConfig` podľa výberu používateľa.
2. `QuizViewModel` požiada `QuizRepository` o otázky. Retrofit načíta JSON, repository dekóduje texty a premieša možnosti spolu s informáciou o správnosti.
3. Obrazovka zobrazí jednu otázku. ViewModel spustí časovač; výber alebo vypršanie limitu vytvorí záznam odpovede.
4. Po dokončení sa výsledok a odpovede zapíšu do Room v jednej transakcii. Opakované uloženie rovnakého ID hry nevytvorí druhý výsledok.
5. Room cez `Flow` aktualizuje históriu, dennú výzvu aj rekord. Výsledok sa dá zdieľať a neskôr otvoriť v detaile.

ViewModel uchováva rozbehnutú hru pri otočení zariadenia. Rozpracované polia formulárov používajú `rememberSaveable`. Dokončené hry a profil pretrvávajú po opätovnom spustení; rozbehnutá hra sa priebežne neukladá do databázy pre obnovu po ukončení procesu.

## Room databáza

Databáza `quiz_history.db` má verziu **2**. Jedna dokončená hra v `quiz_results` má viac odpovedí v `quiz_answers` (**1:N**).

```mermaid
erDiagram
    quiz_results ||--o{ quiz_answers : "obsahuje"
    quiz_results {
        TEXT id PK
        INTEGER finishedAtMillis
        INTEGER categoryId "nullable"
        TEXT categoryName
        TEXT difficulty
        TEXT questionType
        TEXT gameMode
        INTEGER durationMillis
        INTEGER totalQuestions
        INTEGER correctAnswers
        INTEGER incorrectAnswers
        INTEGER isMarathonRecord "Boolean, default 0"
    }
    quiz_answers {
        INTEGER id PK "autoGenerate"
        TEXT quizId FK
        INTEGER position
        TEXT category
        TEXT difficulty
        TEXT questionType
        TEXT questionText
        TEXT options "JSON zoznam textov"
        INTEGER selectedOptionIndex "nullable"
        INTEGER correctOptionIndex
        INTEGER durationMillis
        INTEGER timedOut "Boolean"
    }
```

- `quiz_answers.quizId` odkazuje na `quiz_results.id`; pri odstránení rodiča platí `ON DELETE CASCADE`.
- `quiz_results` má indexy nad `finishedAtMillis` a `categoryId`.
- Unikátny zložený index `(quizId, position)` zabraňuje dvom odpovediam na rovnakej pozícii v jednej hre a podporuje vyhľadávanie odpovedí hry.
- `QuizHistoryConverters` pomocou Gson prevádza `List<String>` možností na JSON v stĺpci `TEXT` a späť. Poradie možností aj indexy sa preto v detaile zachovajú.
- DAO používa `@Transaction` na uloženie hry s odpoveďami aj načítanie relácie. Súčasťou zápisu je zistenie nového maratónskeho rekordu.
- Migrácia **1 → 2** pridáva `isMarathonRecord INTEGER NOT NULL DEFAULT 0` bez zmazania existujúcich výsledkov. Exportované schémy sú v [app/schemas](app/schemas).
- Časy sa v databáze ukladajú v **milisekundách**; rozhranie ich formátuje na dátum alebo trvanie. `position` a indexy odpovedí začínajú od nuly.

Profil nie je tabuľkou Room. DataStore `user_profile` uchováva `name` a `avatar_id`; samostatný DataStore `reminders` uchováva dátum poslednej pripomienky a časy používania aplikácie.

## Notifikácie a práca na pozadí

`DailyReminderScheduler` plánuje jednu unikátnu periodickú úlohu cez WorkManager s hodinovým intervalom a počiatočným odkladom jednej hodiny. Existujúca úloha sa pri ďalšom otvorení aplikácie neduplikuje.

Worker kontroluje miestny čas **18:00–21:59**, hotový profil, dnešné dokončené hry a predchádzajúce pripomienky. Po troch dňoch nepoužívania má prednosť pripomienka neaktivity; tá sa opakuje najskôr po ďalších troch dňoch. Denná pripomienka sa potlačí aj po hre s úspešnosťou pod 80 % – samotné splnenie výzvy sa počíta osobitne.

WorkManager nie je presný budík: čas vykonania ovplyvňuje Android a úspora batérie. Notifikácie vyžadujú systémové povolenie `POST_NOTIFICATIONS` a povolený príslušný kanál. Ich zamietnutie neblokuje hranie. Nový maratónsky rekord používa `PendingIntent` s ID hry na otvorenie jej detailu.

## Spustenie projektu

Projekt používa Gradle Wrapper **9.6.0**, Android Gradle Plugin **9.4.1**, Compose Material 3, Navigation Compose, Room, DataStore, Retrofit/Gson a WorkManager. Presné závislosti sú v [app/build.gradle.kts](app/build.gradle.kts) a [gradle/libs.versions.toml](gradle/libs.versions.toml).

1. Otvor koreň projektu v Android Studiu s podporou použitého Android Gradle Pluginu a nechaj dokončiť Gradle Sync.
2. Nainštaluj Android SDK **37**. Projekt má `compileSdk = 37`, `targetSdk = 37` a `minSdk = 33`, teda vyžaduje **Android 13 alebo novší**.
3. Gradle daemon má v [gradle/gradle-daemon-jvm.properties](gradle/gradle-daemon-jvm.properties) nastavený toolchain **JDK 25**; použi príslušné JDK alebo nakonfigurované automatické stiahnutie. Java source/target compatibility aplikácie je 11.
4. Vyber emulátor alebo fyzické zariadenie s povoleným ladením USB a spusti konfiguráciu `app` cez **Run**.
5. Pri prvom spustení vyplň meno, vyber avatara a ulož profil. Na načítanie kategórií a nových otázok potrebuješ internet; API kľúč sa nepoužíva.

História a profil sú dostupné lokálne aj bez internetu. Otázky pre novú hru sa načítavajú zo siete; nejde o aplikáciu s kompletným offline balíkom otázok. API môže pri niektorých kombináciách filtrov vrátiť nedostatočný počet otázok.

### Zostavenie a kontroly

V PowerShelli v koreňovom priečinku:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

Debug APK sa vytvorí v `app/build/outputs/apk/debug/app-debug.apk`. Na Linuxe/macOS sa namiesto `.\gradlew.bat` používa `./gradlew`. Prvé zostavenie potrebuje sieť na stiahnutie nástrojov a závislostí.

Prístrojové testy vyžadujú pripojené zariadenie alebo emulátor:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

Lokálne testy sú v [app/src/test](app/src/test), prístrojové v [app/src/androidTest](app/src/androidTest). Pokrývajú napríklad časovač a vyhodnotenie hry, dočítavanie maratónu, dátumovú logiku výziev, pripomienky, Room reláciu/migráciu a obrazovky.

### Stav overenia (8. 12. 2026)

- Pri predchádzajúcej kontrole projektu prešlo **99 lokálnych testov** a po úprave dizajnu aj lint bez chýb. Pri príprave tejto dokumentácie sa aktuálny projekt znovu úspešne zostavil; úplná testovacia sada sa neopakovala.
- Autor následne potvrdil ručnú kontrolu aplikácie na **Samsung Tab S6 Lite**, vrátane otáčania obrazovky.
- Kompletná automatická prístrojová sada zatiaľ nemá potvrdený úspešný beh: na emulátore s Androidom 17 sa objavilo čakanie na vykresľovacie rámce/ukončenie aktivity a čierny obraz po otočení. Samostatné scenáre rozloženia prešli; na fyzickom tablete používateľ problém s otáčaním nezaznamenal. Podrobnosti sú v [kontrole zadania](docs/kontrola_zadania.txt).

## Ďalšia dokumentácia

- [Kontrola implementácie podľa zadania](docs/kontrola_zadania.txt).
- [Vysvetlenia jednotlivých krokov projektu](docs/commits).
- [Študijné otázky a odpovede](docs/studium/otazky_a_odpovede.txt).

README opisuje aktuálny pracovný stav projektu. Finálne odovzdanie vyžaduje priložiť zostavené APK a sprístupniť vyučujúcemu privátny repozitár s touto dokumentáciou a aktuálnym kódom.
