# AI_RULES.md – Fitnesscoach (Android, nativ)

Verbindliche Regeln für jede KI (Claude, ChatGPT, …) und jeden Menschen, der an diesem Repo arbeitet.
Diese Datei hat Vorrang vor Gewohnheiten, „Best Practices“ aus dem Netz und eigenen Interpretationen.
Die fachliche Beschreibung aller Funktionen steht in `docs/SPEC.md`. Bei Widerspruch: **nachfragen**, nicht raten.

---

## 0. Grundprinzipien

1. **Nicht interpretieren – nachfragen.** Ist eine Anforderung mehrdeutig, unvollständig oder widerspricht sie SPEC/AI_RULES, wird vor dem Umsetzen gefragt. Lieber eine Frage zu viel.
2. **Eine Logik für die ganze App.** Gleiche Aktion = gleiche Geste, gleiches Icon, gleicher Ort, gleiche Bestätigung – in jedem Screen. Keine Sonderlösungen pro Reiter.
3. **Funktionsparität.** Wird eine Funktion an einer Stelle geändert (z. B. Sortieren, Löschen, Notiz), wird sie überall dort gleich geändert, wo es dieselbe Funktion gibt.
4. **Funktionen bleiben in ihrem Reiter.** Keine Funktion taucht „mal eben“ in einem fremden Reiter auf. Neue Funktionen bekommen ihren festen Platz gemäß Abschnitt 3 (Navigation).
5. **Bild vor Text.** Große Knöpfe, Icons, Bilder, Farben. Text nur, wo er unverzichtbar ist. Erklärtext gehört ins Aktionsmenü („Info“), nicht in die Grundansicht.
6. **Alles Optionale ist abschaltbar.** Jede Komfort-/Vorschlags-/Statistikfunktion hat einen Schalter im Optionen-Reiter (Feature-Flag-System, Abschnitt 5).
7. **Local-first, nichts geht verloren.** Jede Eingabe wird sofort lokal gespeichert. Sync, Backup und Update dürfen niemals Daten löschen oder überschreiben, ohne dass das in SPEC so definiert ist.
8. **Ehrlicher Status.** Nie behaupten, etwas sei gebaut/getestet/funktioniert, wenn es nicht verifiziert wurde. Build-Status, offene Punkte und bekannte Fehler werden klar benannt.

---

## 1. Arbeitsweise & Lieferung

- **Lieferung von Änderungen:** Nur die geänderten/neuen Dateien, als ZIP mit korrekten Ordnerpfaden relativ zum Repo-Root. Nicht jedes Mal das ganze Projekt. Gelöschte Dateien werden in der Antwort explizit aufgelistet.
- **Dateien vollständig liefern**, keine Teil-Diffs oder „… Rest unverändert …“.
- **Jede Änderung, die in eine Version geht, bekommt einen Eintrag in `CHANGELOG.md`** (Deutsch, kurz, nutzerverständlich; Abschnitt „Intern“ für technische Notizen erlaubt).
- **Versionsschema:** `1.0, 1.1, … 1.9, 2.0, 2.1, …` (eine Nachkommastelle, nach x.9 kommt (x+1).0).
  - Quelle der Wahrheit: `version.properties` (`VERSION_NAME=1.3`).
  - `versionCode = major * 10 + minor` (1.0 → 10, 1.9 → 19, 2.0 → 20). Muss streng steigen.
  - Die Version wird nur erhöht, wenn ein Release gebaut werden soll – zusammen mit dem CHANGELOG-Eintrag.
- **Kein neues Third-Party-Paket ohne Begründung** in der Antwort (Zweck, Lizenz, Größe).
- **Bekannte Grenzen sofort melden** (z. B. Android-Einschränkungen), statt sie still zu umgehen oder wegzulassen.

---

## 2. Tech-Stack (fest)

| Bereich | Festlegung |
|---|---|
| Sprache | Kotlin |
| UI | Jetpack Compose, Material 3 als technische Basis, **eigenes Design-System** darüber (Abschnitt 4) |
| Architektur | Single-Activity, Compose Navigation, MVVM / Unidirectional Data Flow (ViewModel + StateFlow) |
| Lokale DB | Room (SQLite); Schema-Migrationen sind Pflicht, niemals `fallbackToDestructiveMigration` |
| Einstellungen | DataStore (Preferences) |
| Hintergrund | WorkManager (Sync, Backup, Update-Check), Foreground-Service für laufendes Training/Pausentimer |
| Netzwerk | OkHttp + kotlinx.serialization (GitHub REST API) |
| Bilder | Coil |
| Diagramme | Eigene Canvas-Komponente in `core/designsystem` – einheitlich in der ganzen App |
| DI | Manuell über einen `AppContainer` (keine DI-Bibliothek, weniger Build-Risiko) |
| minSdk / targetSdk | 26 / aktuelles stabiles SDK |
| Build | Gradle (Kotlin DSL), GitHub Actions baut signierte Release-APK |

Paketstruktur (feature-orientiert):
```
app/src/main/java/<pkg>/
  core/        design system, ui-components, util (Zahlen-Parsing, Einheiten), feature flags
  data/        room (entities, dao), repository, sync (github), backup, exercisedb
  domain/      Algorithmen: progression, e1rm, rest, comeback, generator, streak, records
  feature/
    home/ studio/ plan/ workout/ summary/ exercises/ progress/ bodyweight/ settings/ setup/ update/
```
- Algorithmen (`domain/`) sind **reine Kotlin-Funktionen ohne Android-Abhängigkeit** und haben Unit-Tests.
- Keine Geschäftslogik in Composables.

---

## 3. Navigation (fest – neue Funktionen nur hier einordnen)

Untere Leiste mit **4 Hauptreitern**, große Icons, kurzes Label:

| Reiter | Inhalt (und nur das) |
|---|---|
| **Training** (Start) | Studio-Auswahl, Trainingspläne des Studios, „Training fortsetzen“, Vorschlagskarten, Plan-Generator, Studio-/Plan-Verwaltung |
| **Übungen** | Übungsdatenbank: Suche, Filter, Übungsdetail, eigene Übungen |
| **Fortschritt** | Auswertung: Plots je Übung, Rekorde, Trainingshistorie, Wochenübersicht, Körpergewicht |
| **Optionen** | Alle Einstellungen, Sync/Repo, Backups, Sprache, Theme, Updates & Changelog, App-Version |

Fester Kopfbereich in allen Hauptreitern:
- links: **Streak-Flamme** mit Zahl (Wochen)
- rechts: **Sync-Indikator** (Abschnitt 7)

Weitere feste Regeln:
- Das **aktive Training** ist ein Vollbild-Screen über den Reitern; solange ein Training läuft oder pausiert ist, zeigt der Training-Reiter oben eine große „Fortsetzen“-Karte.
- **Rückweg zum Ursprung:** „Zurück“ führt immer dorthin, wo der Nutzer herkam (auch nach Deep-Links aus Benachrichtigungen, Vorschlagskarten, Fortschritt → Übung).
- Die **App-Version** steht klein im Optionen-Reiter unten und klein im Ersteinrichtungs-Screen.
- **Entwickler-/Debug-Menüs** sind Englisch und nur über 7× Tippen auf die Versionsnummer erreichbar.

---

## 4. UI- & Bedienregeln

### 4.1 Größen & Stil
- Visuelle Richtung, Farben und Bausteine: **`docs/DESIGN.md`** ist verbindlich. Neue Screens werden aus den dort definierten Bausteinen gebaut.
- Touch-Ziele **mind. 56 dp**, Hauptaktionen (Training starten, Satz abhaken, Training beenden) **mind. 64 dp hoch**, volle Breite.
- Karten statt Listenzeilen, wo Bilder sinnvoll sind (Studios, Pläne, Übungen mit Bild).
- Maximal **eine Zeile Text** pro Element in der Grundansicht (Name). Details → Aktionsmenü.
- Abstände, Farben, Typografie, Eckenradien kommen ausschließlich aus `core/designsystem` (Tokens). Keine Hardcode-Farben/-Größen in Features.
- Themes: Hell, Dunkel, System, plus optionale Fitness-Hintergrundbilder (siehe SPEC). Alle Screens müssen in allen Themes lesbar sein (Kontrast prüfen).
- Animationen kurz (150–300 ms), nie blockierend.

### 4.2 Gesten – eine Belegung für die ganze App (vom Nutzer bestätigt)
| Geste | Bedeutung (überall gleich) |
|---|---|
| Tippen | Öffnen / Auswählen |
| Wischen nach **links** auf Element | **Entfernen** (aus Plan/Liste) – sofort, mit „Rückgängig“-Leiste (5 s). Endgültiges Löschen aus der Datenbank nie per Wischen. |
| Wischen nach **rechts** auf Element | **Aktionsmenü** öffnen |
| Lange drücken + ziehen | **Sortieren** (Reihenfolge ändern), mit Haptik beim Anheben und Ablegen |
| „⋯“-Knopf am Element | **Aktionsmenü** (gleiches Menü wie Wischen rechts) |

- **Ausnahme Satz-Tabelle im Übungs-Screen:** dort kein Wisch-Löschen – horizontales Wischen wechselt nur die Übung. Abgehakte Sätze sind gesperrt und werden von unten nach oben gelöst.
- Wischgesten an Elementen werden nur ausgelöst, wenn die Bewegung **eindeutig horizontal** ist (Winkel < 30° zur Horizontalen, Mindestweg 48 dp).
- Endgültig löschen (Datenbank, Studio, Plan, Training aus Historie) **nur über das Aktionsmenü mit Bestätigungsdialog**.

### 4.3 Scrollen & Scroll-Sperre
- Lange Listen haben eine **gut greifbare Scrollbar** (ziehbarer Griff, mind. 24 dp breit beim Anfassen), bei alphabetischen Listen mit Buchstaben-Blase, bei Datumslisten mit Monats-Blase.
- **Scroll-Sperre (wie Spotify):** Solange eine Liste scrollt (inkl. Ausrollen) und **250 ms danach** werden keine Element-Aktionen ausgelöst: kein Tippen, kein Wischen, kein Abhaken, kein +/−. Die erste Berührung während des Ausrollens stoppt nur das Scrollen.
- Umsetzung zentral in einer Komponente (`LockedLazyColumn` o. ä.), die **jede** scrollbare Liste der App verwendet.

### 4.4 Aktionsmenü
- Einheitliches **Bottom-Sheet** mit großen Icon-Knöpfen (Raster), oben Name + Bild des Elements.
- Reihenfolge der Einträge ist pro Elementtyp fest und in SPEC definiert. Destruktive Aktionen immer zuletzt, rot.

### 4.5 Bestätigungen & Feedback
- Destruktive oder endgültige Aktionen: Dialog mit zwei großen Knöpfen, die Aktion steht im Knopf („Training beenden“, „Abbrechen“) – nie nur „Ja/Nein“.
- Haptik: kurz beim Abhaken eines Satzes, beim Sortieren, am Ende des Pausentimers (zusätzlich zur Vibration der Benachrichtigung).
- Fehler werden als verständlicher Satz + Icon gezeigt, nie als Stacktrace.

### 4.6 Stil-Treue bei Erweiterungen (vom Nutzer gefordert, 2.0)
Neue Funktionen sehen aus, als wären sie von Anfang an da gewesen. Vor jedem neuen Element: **Wo gibt es das schon? → genauso bauen.**
- **Erst wiederverwenden:** vorhandene Bausteine nehmen (`ActionSheet`/`SheetAction`, `ConfirmDialog`, `TextInputDialog`, `StepperDialog`, `SegmentTabs`, `FcCard`, `EquipmentGrid`/`EquipmentDialog`, Filter-Pills, `NavRow`). Kein zweiter Dialog-, Karten- oder Knopfstil.
- **Ort:** Einstellungen zu einem Element ins **Aktionsmenü des Elements** (Studio, Plan, Übung). App-weite Schalter in die passende **Optionen-Unterseite**. Nie neue Knöpfe/Texte in die Grundansicht, wenn ein Aktionsmenü existiert.
- **Text sparsam:** Beschriftung = 1–4 Wörter („Muskelgruppen wählen“, „Ausrüstung“, „Archivieren“). **Keine Erklärsätze unter Schaltern, Haken oder Knöpfen in der Grundansicht.** Hinweise höchstens als eine kurze Zeile; Erklärungen gehören in „Info“ oder die Beschreibung in den Optionen.
- **Interne Begriffe nicht in die Oberfläche** (z. B. „Muskel-Männchen“, „Feature“, „Registry“, „Zyklus“). Gleiche Sache = gleiches Wort in der ganzen App.
- **Schalten statt erklären:** Was ein Haken/Schalter verändert, zeigt sich sofort im Layout (aufklappen/zuklappen, ein-/ausblenden), nicht durch Text.
- **Nicht-endgültige Aktionen** (Archivieren, Entfernen aus Liste) ohne Dialog, mit „Rückgängig“. Dialog nur für Endgültiges oder Großes (ganzes Studio).
- **Optionen-Hauptseite bleibt kurz:** nur Zeilen mit Icon + Titel + Kurzbeschreibung; Details auf Unterseiten.
- Im Zweifel: **nachfragen** (§0.1) statt eigenen Stil erfinden.

### 4.7 Zahleneingabe
- **Komma und Punkt werden beide als Dezimaltrenner akzeptiert** (`12,5` = `12.5`). Zentral in `core/util/NumberParser`.
- Zahlenfelder öffnen die Zifferntastatur; +/− Knöpfe neben Wiederholungen und Gewicht.
- Leere Felder gibt es im Training nicht: Jeder Satz ist mit Werten vorbelegt (siehe SPEC).

---

## 5. Optionen- / Feature-Flag-System

- Jede abschaltbare Funktion ist ein Eintrag in **einer** zentralen Registry (`Feature`-Enum in `core/settings/Settings.kt`): Schlüssel, Standardwert, Kategorie, Titel/Beschreibung (i18n).
- Der Optionen-Reiter ist eine **kurze Übersicht mit Unterseiten** (`SettingsSection` in `feature/settings`); die Schalter/Regler einer Unterseite werden **aus dieser Registry generiert**, gruppiert nach Kategorie. Neue Kategorie ⇒ passende Unterseite, nicht die Hauptseite verlängern.
- Code prüft Funktionen ausschließlich über die Registry (`settings.on(Feature.X)`), nie über verstreute Booleans.
- Neue optionale Funktion ⇒ Registry-Eintrag + Standardwert in SPEC-Tabelle „Optionen“ ⇒ erst dann implementieren.

---

## 6. Einheiten & Zahlen

- **Intern immer SI:** Gewicht in **kg** (Double), Distanz in **m**, Zeit in **s**.
- Eingaben in anderen Einheiten (lbs, Gerätestufe) werden **sofort in kg umgerechnet** und gespeichert; zusätzlich werden Roh-Eingabe und Einheit gespeichert (für Anzeige/Nachvollziehbarkeit).
- `1 lb = 0.45359237 kg` (exakt).
- Anzeige: kg groß; optional lbs klein darunter (Feature-Flag).
- Gewichts-Hinweise wie „(inkl. Stange)“ sind **reine Info-Texte**, gehen nie in Berechnungen ein.

---

## 7. Daten, Sync, Backup – harte Regeln

- **IDs:** UUID v4 für alle Entitäten, beim Anlegen vergeben, nie geändert.
- **Zeitstempel:** UTC, ISO-8601; Anzeige in lokaler Zeitzone.
- **Sync-Ziel:** privates GitHub-Repo (nur Daten). Zugriff per **Fine-grained Token**, gespeichert verschlüsselt (Android Keystore / EncryptedSharedPreferences). Token nie loggen, nie im Klartext anzeigen (nur letzte 4 Zeichen).
- **Konfliktfreiheit:** Eine Datei pro Entität (Training, Plan, Studio, …). Löschen = Tombstone (`"deleted": true`), Datei bleibt. **Ausnahme:** „Studio löschen“ (nach Bestätigung, optional mit CSV-Export vorher) entfernt alle Dateien des Studios auch aus dem Daten-Repo; sie bleiben nur in der Git-Historie. Abgeschlossene Trainings werden nur durch explizites Bearbeiten neu geschrieben (`revision` +1, `updatedAt`).
- **Commits gebündelt** über die Git-Data-API (ein Commit pro Sync-Lauf), nicht ein Commit pro Datei.
- Ohne verbundenes Repo läuft die App vollständig lokal.
- **Sync-Indikator** (oben rechts, überall gleich):
  - grüner Punkt = alles synchronisiert
  - roter Punkt = nicht synchronisiert / Fehler / offline mit ausstehenden Änderungen
  - drehender Pfeil über dem Punkt = Sync läuft (Punkt behält Farbe des letzten Zustands)
  - grauer Punkt = kein Repo verbunden (nur lokal)
  - Tippen → Kurzstatus + „Jetzt synchronisieren“.
- **Lokale Backups:** max. **5**, rotierend, siehe SPEC. Wiederherstellen nur mit Bestätigung; vor jedem Wiederherstellen wird automatisch ein Backup des aktuellen Stands angelegt.

---

## 8. Updates & Releases

- App-Repo ist **öffentlich**; Releases enthalten die signierte APK + Changelog-Abschnitt.
- Der **Signatur-Schlüssel** liegt als GitHub-Secret und darf **nie** wechseln (sonst schlagen Updates fehl).
- Update-Check gegen die GitHub-Releases-API des öffentlichen Repos (kein Token nötig): beim App-Start (max. 1× pro 6 h) und manuell in Optionen.
- Update-Dialog: Version, Changelog-Auszug, Knöpfe **„Installieren“** / **„Später“**. „Später“ ⇒ beim nächsten App-Start erneut.
- Installation über `PackageInstaller` mit so wenig Klicks wie Android erlaubt; nach Installation Benachrichtigung „Update installiert – Öffnen“.
- Niemals ein Update installieren, während ein Training läuft, ohne Hinweis (Training wird vorher gesichert, Daten sind ohnehin lokal persistiert).

---

## 9. Sprache (i18n)

- App komplett **Deutsch und Englisch**, Standard Deutsch. Umschaltbar in Optionen (per-App-Locale).
- **Kein hartcodierter UI-Text.** Alles in `values/strings.xml` (Englisch) und `values-de/strings.xml` (Deutsch). Fehlende Übersetzung = Build-Fehler (Lint `MissingTranslation` als Error).
- Übungsnamen und -anleitungen: Englisch aus der Übungsdatenbank, Deutsch aus eigenen Übersetzungen (`exercisedb/names_de_*.txt`, Satz-Übersetzungen in `exercisedb/translation/`). Nach Änderungen: `python3 tools/assemble_instructions_de.py <exercises.json> exercisedb/translation` und danach `python3 tools/build_exercisedb.py <exercises.json>` – beide Assets (`exercises_en.json`, `exercises_de.json`) werden eingecheckt. Eigene Übungen haben einen Namen, optional einen zweiten.

---

## 10. Qualität

- Unit-Tests für alle Algorithmen in `domain/` (Progression, e1RM, Pausenzeiten, Wiedereinstieg, Generator, Streak, Rekorde, Zahlen-Parser, Einheiten).
- Room-Migrationstests für jede Schema-Änderung.
- Jede Liste mit 500+ Einträgen muss flüssig scrollen (LazyColumn mit stabilen Keys, Bilder skaliert/gecacht).
- Prozess-Tod während eines Trainings darf keine Eingabe verlieren (sofortiges Speichern jeder Änderung).
- Build in GitHub Actions muss grün sein, bevor eine Version als fertig gemeldet wird.

---

## 11. Verboten

- Daten still löschen, überschreiben oder „aufräumen“.
- Funktionen entfernen oder vereinfachen, ohne dass es verlangt wurde.
- Neue Gesten-Belegungen, neue Reiter oder neue Bestätigungs-Muster ohne Rückfrage.
- Text-Wüsten in der Grundansicht.
- Token, Keystore-Passwörter oder private Daten ins öffentliche Repo committen.
- Übungsbilder aus der externen Datenbank ins öffentliche Repo kopieren (sie werden bei der Einrichtung geladen, siehe SPEC).
- Grafiken, Icons, Bilder oder Texte der Vorbild-App übernehmen. Muskelkarte, Geräte-Icons usw. sind eigene Grafiken oder freie Icon-Sets (Lizenz in `docs/CREDITS.md`).
