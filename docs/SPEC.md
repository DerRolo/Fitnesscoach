# SPEC.md – Fitnesscoach

Fachliche Spezifikation. Regeln zur Umsetzung: `AI_RULES.md`.
Status-Markierung: **[FEST]** = entschieden · **[VORSCHLAG]** = Default, kann geändert werden · **[OFFEN]** = muss vor Umsetzung geklärt werden (aktuell keine).

---

## 1. Ziel

Native Android-App fürs Fitnessstudio: Trainingspläne pro Studio anlegen, Training starten, Sätze schnell per Bild/Knopf erfassen, Pausentimer, realistische Gewichtsvorschläge, Fortschritt als Plots, Streak, Vorschläge aus der Historie. Daten lokal + optional in einem privaten GitHub-Repo. Updates direkt aus dem öffentlichen App-Repo.

Nur Android-Handy. Keine PC-Version. **[FEST]**

**App-Name:** Fitnesscoach. **Icon:** stilisierte halbe Hantel (eine Hälfte voll in Akzentfarbe, eine als Umriss) auf dunklem Grund. **[FEST]**

**Allgemein, nicht personalisiert [FEST]:** Die App enthält keine festen Benutzer- oder Repo-Namen. Jeder Nutzer verbindet bei der Einrichtung sein eigenes privates Daten-Repo. Das App-Repo, in dem nach Updates gesucht wird, setzt der GitHub-Build automatisch ein (das Repo, aus dem gebaut wurde). Wer die App forkt und selbst baut, bekommt automatisch Updates aus seinem Fork.

---

## 2. Repos & Release **[FEST]**

| Repo | Sichtbarkeit | Inhalt |
|---|---|---|
| App-Repo (Name frei) | öffentlich | Quellcode, `AI_RULES.md`, `docs/`, `CHANGELOG.md`, `version.properties`, GitHub-Actions-Workflow, Releases mit APK |
| `fitness-data` (Name frei) | privat | Nur Nutzerdaten (JSON), geschrieben/gelesen von der App per Fine-grained Token |

**Release-Ablauf**
1. `version.properties` erhöhen + `CHANGELOG.md`-Abschnitt `## [1.3] – JJJJ-MM-TT` ergänzen.
2. Push auf `main` → Workflow erkennt neue Version (kein Release mit diesem Tag vorhanden) → baut signierte APK `fitness-1.3.apk` → legt Tag `v1.3` + Release an, Release-Text = Changelog-Abschnitt.
3. App findet das Release beim nächsten Start.

Keystore: einmal erzeugen, Base64 als Secret `KEYSTORE_B64` + `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Nie ändern.

---

## 3. Ersteinrichtung (erster Start)

Wisch-Seiten mit großen Bildern, je eine Entscheidung pro Seite:
1. **Sprache:** Deutsch / English (Default Deutsch).
2. **Speicherort:** „Mit GitHub verbinden“ (Repo-Name `owner/repo` + Fine-grained Token, Test-Knopf mit grün/rot) **oder** „Nur auf dem Handy“. Später in Optionen änderbar.
   - Ist das Repo nicht leer → „Daten aus Repo laden“ (Wiederherstellung nach Neuinstallation).
3. **Übungsdatenbank laden:** Übungen + Bilder herunterladen (Fortschrittsbalken, Hinweis auf WLAN, Größe vorher anzeigen). Ohne Abschluss keine Übungsauswahl, Abbruch/Fortsetzen möglich.
4. **Erstes Studio anlegen:** Name, optional Bild/Farbe.
5. **Theme:** Hell / Dunkel / System (+ Hintergrund).
6. Benachrichtigungs-Berechtigung (für Pausentimer) und „Unbekannte Apps installieren“ (für Updates) – jeweils mit Bild, warum.

---

## 4. Reiter „Training“ (Start)

Aufbau von oben nach unten:
1. Kopf: Streak-Flamme · Sync-Punkt.
2. **„Training fortsetzen“-Karte** (nur wenn eins läuft/pausiert ist): Planname, Fortschritt „7/15 Sätze“, seit wann.
3. **Studio-Leiste:** horizontal wischbare Karten der Studios, aktives Studio hervorgehoben. Das zuletzt genutzte Studio ist beim Öffnen aktiv. „+“ am Ende = neues Studio.
4. **Vorschlagskarten** (Abschnitt 12), max. 2 gleichzeitig, wegwischbar.
5. **Trainingspläne des Studios** als **horizontaler Pager** großer Karten (Nachbarkarten schauen am Rand hervor). Oben rechts eine Punktreihe = Pläne des Studios, Haken = in der aktuellen Runde schon gemacht, heller Punkt = aktuelle Karte. Die App öffnet auf dem Plan, der als nächstes dran ist.
   Inhalt einer Plan-Karte (siehe DESIGN.md):
   - Status-Chip: **Nächstes Training** (grün) · **Zukünftig** (grau) · **Abgeschlossen** (akzent, mit Datum) · **Läuft/Pausiert**
   - Unterzeile „Wiedereinstieg“, falls zutreffend
   - Planname groß, Stift-Symbol = Plan bearbeiten
   - Info-Kacheln: geschätzte Dauer (bei abgeschlossen: echte Dauer) · Sätze (bei laufend: „16/40 Sätze“)
   - Muskel-Männchen vorne/hinten, gefärbt nach Belastung (Sätze je Muskel; Zielmuskel voll, Hilfsmuskel halb)
   - „+ Übung hinzufügen“ links, „0 von 8“ (erledigte Übungen) rechts
   - Übungszeilen: Bild + Muskel-Symbol, Name, Ausrüstung, darunter „3 Sätze • 8–12 Wdh. • 35,0 kg“, „⋯“ = Aktionsmenü. Erledigte Übung: Bild akzent überblendet mit Haken.
   - Abgeschlossen: zusätzlich Zeile „Zusammenfassung ›“
   - Schwebender Haupt-Knopf **„Training starten“** / **„Fortsetzen“**
6. Am Ende des Pagers eine Karte **„+ Plan erstellen / Plan generieren / Plan importieren / Aus dem Archiv (n)“** (Archiv-Knopf nur, wenn etwas archiviert ist).
- Tipp auf **„Trainingswoche n“** (Titel + Punkte) → Trainings pro Woche einstellen (gleicher Dialog wie im Studio-Menü).

Ziel: Vom App-Start bis „Training läuft“ in **1 Tap**, wenn Studio und nächster Plan stimmen (sonst 1× wischen + 1 Tap).

### 4.1 Studio
- Felder: Name, Bild/Farbe, verfügbare Ausrüstung (Mehrfachauswahl, Default: alles), Gewichtsschritte je Ausrüstungstyp (Default siehe 9.4), Gerätestufen-Tabellen.
- **Neues Studio (2.0):** nach dem Namen direkt „Welche Geräte gibt es hier?“ – Raster mit Icons antippen, „Alle wählen“. Nichts gewählt = alles.
- Aktionsmenü Studio: Umbenennen · Trainings pro Woche · Ausrüstung · Studio kopieren · Woche vorzeitig beenden · **Archiv** (öffnet die Archiv-Seite) · **Studio archivieren** (Bestätigung). Echtes Löschen gibt es nicht – Daten gehen nie verloren.

#### 4.1.1 Ausrüstung als Filter **[FEST, 2.0]**
- **Wirksame Ausrüstung** eines Plans = eigene Plan-Ausrüstung, sonst die des Studios. Leer = alles. Körpergewicht passt immer.
- Gilt als **erster Filter** überall, wo Übungen gesucht werden: Plan-Generator, „Plan anpassen“ nach der Woche, Übung hinzufügen/tauschen (Plan und Training) und der Reiter Übungen (aktives Studio). Im Übungs-Browser ist dafür der Filter **„Ausrüstung (n)“** vorbelegt und frei änderbar.
- Plan-Aktionsmenü **„Ausrüstung“**: eigene Auswahl für diesen Plan (z. B. zusätzliche Geräte), Knopf „Wie Studio“ setzt zurück.
- Generator: Zeile „Ausrüstung“ (Wie Studio · n Geräte / Eigene Auswahl); eine eigene Auswahl wird beim Speichern zur Plan-Ausrüstung.
- Wird einem **Plan** eine Übung hinzugefügt bzw. getauscht, deren Gerät nicht zur wirksamen Ausrüstung passt → Dialog „Gerät fehlt im Studio“: **Ausrüstung übernehmen** (Gerät zum Studio und ggf. zur Plan-Auswahl hinzufügen, Übung einfügen) · **Ausrüstung ansehen** (Studio-Ausrüstung öffnen; passt es danach, wird die Übung eingefügt) · **Trotzdem hinzufügen**. Antippen daneben = abbrechen.

#### 4.1.2 Archiv **[FEST, 2.0]**
- Pläne: Aktionsmenü „Archivieren“ → sofort weg aus der Übersicht, Leiste mit „Rückgängig“. Studios: „Studio archivieren“ mit Bestätigung.
- Archiv-Seite (Studio-Menü → Archiv, Optionen → Archiv, letzte Pager-Karte): Pläne mit Studioname, darunter Studios. Antippen = zurückholen (Plan ans Ende seines Studios; ist das Studio archiviert, kommt es mit).
- Archivierte Daten bleiben vollständig erhalten (Sync, Backup, Historie).
- **Plan löschen (2.1):** Plan-Menü → „Löschen“ (rot, zuletzt) → Dialog „Endgültig löschen“ · „Nur archivieren“ · „Abbrechen“. Im Archiv: Mülleimer am Plan → Bestätigung. Gelöscht = Plan-Übungen entfernt, Plan bleibt nur als Markierung `deleted` (Sync holt ihn nicht zurück); erledigte Trainings bleiben in der Historie. Studios werden nur archiviert.

### 4.2 Trainingsplan
- Felder: Name, Symbol/Bild, Studio, Reihenfolge der Übungen, pro Übung die **Plan-Übungs-Einstellungen**:
  - Anzahl Arbeitssätze (Default **3**)
  - Ziel-Wiederholungsbereich (Default je Ziel, siehe 9.2)
  - Pausenzeit (Default aus 9.1, überschreibbar)
  - Eingabeeinheit: kg / lbs / Gerätestufe
  - Aufwärmsätze an/aus (Default **aus**) + Anzahl
  - Notiz zum Plan
- Diese Einstellungen gehören **zur Übung in diesem Plan**. Dieselbe Übung in einem anderen Plan hat ihre eigenen Einstellungen. **[FEST]**
- Änderungen während eines Trainings (Satzanzahl, Reihenfolge, hinzugefügte/entfernte/ersetzte Übungen, Pause, Wdh.-Bereich, Einheit) werden **sofort automatisch in den Plan übernommen** und gelten beim nächsten Mal. **[FEST]**
- Aktionsmenü Plan: Umbenennen · Ziel · **Ausrüstung** · Kopieren · In anderes Studio kopieren · Plan teilen · **Archivieren** (mit „Rückgängig“) · **Löschen** (Dialog: endgültig oder archivieren).

### 4.3 Trainingswoche (Zyklus) **[FEST]**
**Umschalter „Woche je Studio“ / „Alle Studios zusammen“** (unter dem Wochentitel, sobald es mehr als ein Studio gibt; auch in Optionen):
- *Je Studio:* jedes Studio hat seine eigene Trainingswoche und sein eigenes Wochenziel (bisheriges Verhalten).
- *Alle Studios zusammen:* eine gemeinsame Woche (eigenes Wochenziel „Trainings pro Woche (alle Studios)“). Der Plan-Pager enthält die Pläne **aller** Studios hintereinander; beim Wischen wählt sich das Studio des sichtbaren Plans oben automatisch. Antippen eines Studios springt zu dessen erstem Plan. „Trainingswoche beenden“ und „Plan anpassen“ gelten für alle Studios.
- Umschalten ist jederzeit möglich; bereits erledigte Trainings bleiben in der Woche, in der sie gemacht wurden.

- Pro Studio wird eingestellt, **wie viele Trainings eine Trainingswoche hat** (Default = Anzahl Pläne, z. B. 4).
- Die Punktreihe oben rechts zeigt die Trainings der laufenden Trainingswoche: Haken = erledigt.
- Ist ein Plan erledigt, wischt man zum nächsten und startet ihn. Ein Plan kann in einer Woche auch zweimal gemacht werden; gezählt werden abgeschlossene Trainings.
- Sind alle Trainings der Woche erledigt, erscheint auf der Startseite der Knopf **„Trainingswoche beenden“** (Bestätigung).
- **Unabhängig vom Kalender:** Eine Trainingswoche darf auch 2 Wochen dauern. Sie endet erst mit „Trainingswoche beenden“. Vorzeitig beenden geht über das Aktionsmenü des Studios.
- Danach: **Wochen-Zusammenfassung** über alle Trainings der Woche (Anzahl Trainings, Sätze geschafft/geplant, bewegtes Gewicht gesamt und pro Training, Gesamtdauer, Rekorde, Vergleich zur letzten Trainingswoche) und Knöpfe **„Neue Trainingswoche starten“** und **„Plan anpassen“**.
- „Plan anpassen“: Empfehlungen (Übung stagniert → Variante tauschen, Muskelgruppe fehlt → Übung ergänzen, Satzzahl anpassen), jede einzeln übernehmen oder ablehnen. Ab 1.0 öffnet der Knopf die Plan-Bearbeitung; die automatischen Empfehlungen kommen mit dem Vorschlagssystem.
- Der **Streak** (Kalenderwoche Mo–So) läuft unabhängig davon weiter.

### 4.4 Testsätze bei neuen Übungen **[FEST]**
- Hat eine Übung noch **keine abgeschlossenen Sätze** in der Historie, ist sie im Training als **„Testsätze“** markiert (Chip in Akzentfarbe, Hinweis „Gewicht austesten“).
- In Testsätzen gibt es **keine Gewichtsvorschläge**; die Werte werden nur erfasst. Vorbelegung: Wdh. = Mitte des Bereichs, Gewicht = 0 bzw. letzter eingetippter Satz.
- Erst ab dem nächsten Training mit dieser Übung berechnet die App Vorschläge (9.3). Testsätze zählen nicht als Rekord.

---

## 5. Aktives Training

### 5.1 Aufbau – zwei Ebenen **[FEST]**
**Ebene 1 – Trainings-Übersicht** = die Plan-Karte im laufenden Zustand (Abschnitt 4): scrollbare Liste aller Übungen (Scroll-Sperre aktiv), Reihenfolge per Lange-drücken-ziehen änderbar, „+ Übung hinzufügen“, Übungen entfernen/ersetzen. Man muss die Reihenfolge nicht einhalten. Nach links wischen = Übung entfernen (mit „Rückgängig“), nach rechts = Aktionsmenü. **Ganz unten** (auf Ebene 1 und 2) eine farbige Leiste, die man hochzieht oder antippt: „Training pausieren“ / „Training beenden“ (5.5).

**Ebene 2 – Übungs-Screen** (Tippen auf eine Übung):
- Kopfleiste: ← (zurück zur Übersicht) · laufende Trainingszeit `00:00:00` · **Pausentimer-Pille der aktuellen Übung** (jede Übung hat ihren eigenen Timer, mehrere laufen parallel; Tippen = +15 s / −15 s / überspringen) · ⚙ Trainings-Einstellungen.
- **Miniaturleiste** aller Übungen des Trainings (horizontal), aktive umrandet, erledigte mit Haken, laufende Pause mit Uhr-Punkt. Tippen = springen. Zusätzlich: **auf dem Screen horizontal wischen = nächste/vorige Übung** – auch über der Satz-Tabelle (dort gibt es kein Wisch-Löschen).
- Sind alle Sätze einer Übung abgehakt, wischt die App von selbst zur nächsten offenen Übung.
- Großes Übungsbild, einklappbar (˄): Muskel-Männchen (vorne + hinten) oder – Option „Fotos statt Muskel-Männchen“ – Fotos (Start↔End-Position als Animation).
- Name groß, Ausrüstung grau, rechts „▶ Anleitung“ (öffnet Übungsinfo, Reiter Ausführung).
- **Aktions-Chips** (horizontal scrollbar, feste Reihenfolge, Text nie umbrochen): Notiz · Favorit ★ · Info · Tauschen · **Gerät** (9.5) · Historie · Fortschritt · Hinweis · Wdh.-Bereich · Pause · Aufwärmen · Entfernen (rot, zuletzt).
- Satz-Tabelle:

| # | Wdh. | | kg ⇅ | RIR | ✓ |
|---|---|---|---|---|---|
| A1 | 10 | × | 20 *(≈ 44 lbs)* | | ☐ |
| 1 | 10 | × | 50 *(≈ 110 lbs)* | **2** | ☑ |
| 2 | 10 | × | 50 | – | ☐ |

  - Zwischen Wdh. und Gewicht steht immer ein „×“ (10 × 50 kg).
  - **Einheit:** Tippen auf den Spaltenkopf schaltet kg ⇄ lbs (⇄ Stufe, wenn das Gerät Stufen hat). Die Werte werden sofort umgerechnet. Die Zeile darunter (lbs bzw. kg) hat eine feste Höhe, damit nichts verrutscht; bei 0 bleibt sie leer.
  - **RIR (Reserve):** farbiger Kreis 0 · 1 · 2 · 3 · 4+ („wie viele Wdh. wären noch gegangen“). Option „RIR beim Abhaken abfragen“: Spalte ausgeblendet, beim ✓ erscheint die Auswahl, erst danach ist der Satz abgehakt.
  - **✓:** nur möglich, wenn Wdh., Gewicht (außer Körpergewicht) und RIR (bei Spalte) eingetragen sind – sonst wackelt die Zeile und das fehlende Feld wird rot. Abgehakt → Haptik, Pausentimer dieser Übung startet, Gewichtsvorschlag für den nächsten Satz (9.3).
  - Offene Sätze sind farbig hinterlegt; abgehakte Sätze sind grau und **gesperrt**. Haken lassen sich nur **von unten nach oben** wieder lösen (Schloss-Symbol bei den oberen), weil die Vorschläge aufeinander aufbauen.
  - Unter der Tabelle zwei breite Knöpfe **„−“ (letzten offenen Satz entfernen)** und **„+“ (Satz hinzufügen)**; die Liste rollt dabei mit, sodass die Knöpfe unter dem Finger bleiben.
  - Körpergewichtsübungen: Spalte heißt **„kg+ Zusatzgewicht“** (Default 0).
  - Aufwärmsätze (A1, A2 …) grau markiert, zählen nicht für Volumen/Rekorde/Progression.
- Satz-Typen je Übung (aus DB-Kategorie, änderbar): **Gewicht×Wdh.** (Standard) · **nur Wdh.** (Körpergewicht) · **Zeit** (z. B. Plank) · **Distanz+Zeit** (Cardio).

### 5.2 Vorbelegung **[FEST]**
Jeder Satz ist beim Start **mit Werten gefüllt**, nie leer:
- Gab es diese Plan-Übung schon: Werte aus dem letzten Mal, angepasst durch die Progression (9.3). Kleiner Pfeil ↑/→/↓ zeigt, ob der Vorschlag höher/gleich/niedriger als letztes Mal ist. Die Werte vom letzten Mal sind per Tippen auf den Pfeil sichtbar.
- Neue Übung: Wdh. = Mitte des Zielbereichs, Gewicht = letzter bekannter Wert dieser Übung (aus anderem Plan/Studio) oder 0.

### 5.3 Aktionsmenü Übung (⋯ in der Übersicht, Wischen rechts)
Info · Zu Favoriten hinzufügen / entfernen · Tauschen · Entfernen. Alles Weitere über die Chips auf dem Übungs-Screen. Auch im Aktionsmenü der Plan-Übungen gibt es „Zu Favoriten hinzufügen“.

### 5.4 Übung hinzufügen / tauschen
Gemeinsamer Auswahl-Screen (Titel „Übung hinzufügen“ bzw. „Übung austauschen“, oben rechts „+ Erstellen“):
- Beim Tauschen oben die aktuelle Übung in gestricheltem Rahmen, darunter „Austauschen gegen:“.
- Segment **Ähnliche Übungen** (gleiche Zielmuskeln, sortiert nach Ähnlichkeit, „Beste“ zuerst) · **Alle Übungen** (alphabetisch mit Buchstaben-Überschriften, Anzahl „Übungen: 873“).
- Suche, Filter-Pillen **Muskel ▾**, **Ausrüstung ▾**, **Mehr ▾** (öffnen Bild-Filter-Raster; einzeilig, seitlich scrollbar).
- Beim Runterscrollen klappt der ganze Kopf (Suche, Filter, aktuelle Übung) zu einer schmalen Leiste zusammen; Antippen springt nach oben.
- Rechts in der Zeile: wie oft du die Übung schon gemacht hast.
- Beim Tauschen werden Plan-Einstellungen (Sätze, Pause, Wdh.-Bereich) übernommen, Gewicht neu vorgeschlagen.

### 5.5 Pausieren / Beenden **[FEST]**
Unten im Training (Übersicht und Übungs-Screen) eine farbige Leiste mit Pfeil; hochziehen oder antippen zeigt **„Training pausieren“** und **„Training beenden“**:
- **Training pausieren** → sofort pausiert, zurück zum Start.
- **Training beenden**, alle Übungen abgeschlossen → Bestätigung „Training wirklich beenden?“ [Beenden] [Abbrechen] → Zusammenfassung.
- **Training beenden**, nicht alle abgeschlossen → Dialog „Noch nicht alles erledigt“ mit Knöpfen untereinander:
  - [Pausieren] → Training bleibt offen, Home zeigt „Fortsetzen“ (auch Tage später).
  - [Trotzdem beenden] → Zusammenfassung (nicht erledigte Sätze zählen als nicht gemacht).
- Aktionsmenü Training (⋯ im Kopf): Training verwerfen (doppelte Bestätigung).
- Die laufende Trainingszeit stoppt beim Pausieren und läuft beim Fortsetzen weiter (Pausenzeit wird nicht mitgezählt).

### 5.6 Zusammenfassung
Großer Glückwunsch-Bildschirm (Animation, Text variiert, z. B. „Sauber, geschafft!“), darunter Kacheln:
- Sätze geschafft **x / y**
- Bewegtes Gewicht **gesamt in kg** (Σ Wdh. × kg, ohne Aufwärmsätze) + pro Übung (aufklappbar)
- Dauer
- **Rekorde** (🏆 je Übung, siehe 10.2)
- Streak-Status („Woche gesichert 🔥 5“)
- Ist es ein Wiedereinstiegs-Training: Kennzeichnung.
Knopf **„Weiter“** → Speichern, Backup, Sync (Sync-Punkt dreht sich) → zurück zum Start.

### 5.7 Pausentimer & Benachrichtigung **[FEST]**
- Läuft auch bei gesperrtem Bildschirm / App im Hintergrund: Foreground-Service mit Benachrichtigung (Countdown, sichtbar auf Sperrbildschirm, Knöpfe +15 s / Überspringen).
- Ende: **kurzer Signalton + Vibration**, auch bei gesperrtem Handy (Ton-Lautstärke/aus in Optionen).
- Der Timer ist nur Hilfe – man kann jederzeit weitermachen; neuer Haken startet neuen Timer.
- **Je Übung ein eigener Timer**, mehrere laufen gleichzeitig (z. B. zwei Übungen im Wechsel). Jeder Timer gibt seinen eigenen Ton. Die Benachrichtigung zeigt den Timer, der als nächstes abläuft, und wie viele weitere laufen.

---

## 6. Reiter „Übungen“

- **Suche** oben (deutsch + englisch durchsucht, tolerant gegenüber Tippfehlern/Umlauten).
- **Filter:** Pillen „Muskel ▾“, „Ausrüstung ▾“, „Mehr ▾“ (Grund-/Isolation, Kategorie, Schwierigkeit, In meinem Studio verfügbar, Favoriten, Eigene).
  - Ausrüstung/Muskel öffnen ein **Bild-Filter-Raster** (große Kacheln mit Bild, Mehrfachauswahl, unten „Entfernen“ / „Anwenden“).
  - Ausrüstungs-Kacheln (aus DB-Werten gemappt): Langhantel · Kurzhanteln · SZ-Stange · Kabelzug · Maschine · Kettlebell · Widerstandsband · Medizinball · Gymnastikball · Faszienrolle · Körpergewicht · Sonstiges. Eigene Kategorien (z. B. Multipresse, TRX) über eigene Übungen.
- Ergebnis als Liste (Übungszeile) mit Buchstaben-Überschriften und Scrollbar mit Buchstaben-Blase.
- **Übungsinfo** (Segment-Reiter):
  - **Info:** Schwierigkeit (Chip), Grund-/Isolationsübung, Kraftrichtung (Drücken/Ziehen), Kategorie, Ausrüstung als Bild-Kachel, eigene Notizen, Knöpfe „Fortschritt“ und „Zu Plan hinzufügen“.
  - **Ausführung:** großes Bild (Start↔End-Animation), darunter nummerierte Anleitungsschritte.
  - **Muskulatur:** Muskelkarte vorne/hinten, Chips „Zielmuskeln“ und „Hilfsmuskeln“ mit Muskel-Symbol.
- **Eigene Übung erstellen:** Bildfeld (Kamera/Galerie, oder Bild einer Vergleichsübung), Name (DE, optional EN), **Vergleichsübung** (wählen → übernimmt Muskeln, Ausrüstung, Pausen-Kategorie als Vorschlag; wird für „Ähnliche Übungen“ und Gewichtsvorschläge genutzt), Ausrüstung, Schalter „Übungsbild anzeigen“, **Muskelkarte zum Antippen** (1× Tippen = Ziel, 2× = Hilfe, 3× = aus), Satz-Typ, Gewichts-Hinweis, Ausführung (Freitext), „Speichern“.

### 6.1 Datenquelle **[FEST, Lizenzhinweis]**
- Basis: **free-exercise-db** (github.com/yuhonas/free-exercise-db), ~870 Übungen, JSON (Name, Ausrüstung, Muskeln, Mechanik, Kategorie, Level, Anleitung) + je 2 Bilder.
- Die Daten sind als Public Domain veröffentlicht, die **Herkunft der Bilder ist im Projekt aber nicht eindeutig geklärt**. Deshalb: Bilder werden **nicht** ins öffentliche App-Repo kopiert, sondern bei der Einrichtung direkt von der Quelle aufs Handy geladen (so wie gewünscht) und lokal gespeichert (ggf. als WebP verkleinert).
- **Zwei Sprachfassungen [FEST]:** `exercisedb/exercises_en.json` (Original) und `exercisedb/exercises_de.json` (komplett übersetzt: Name, Anleitung, Muskeln, Ausrüstung, Kategorie). Beide im App-Repo (nur Text, Public Domain), verknüpft über die Übungs-ID. Umfang: 876 Übungen, ca. 100 000 Wörter Anleitungstext – wird einmalig vollständig übersetzt.
- Update der Übungs-DB: in Optionen „Übungsdatenbank aktualisieren“ (eigene Übungen/Notizen bleiben unberührt; Referenz über stabile Übungs-ID).

---

## 7. Reiter „Fortschritt“

- **Übungs-Plot:** Übung wählen (Suche/zuletzt trainiert). X-Achse = Datum, ein Punkt pro Training. Y-Achse umschaltbar:
  - **Max. Gewicht** (kg) des Trainings
  - **Geschätztes Maximalgewicht (e1RM)** (kg), siehe 9.3
  - **Volumen** (Σ Wdh. × kg)
  - **Beste Wiederholungen** (bei Körpergewichtsübungen)
- Zeitraum: 1 M · 3 M · 6 M · 1 J · Alles. Tippen auf Punkt → Details des Trainings.
- Rekord-Punkte als 🏆 markiert. Wiedereinstiegs-Trainings je nach Option ausgeblendet/grau.
- **Übersicht:** Streak, Trainings pro Woche (Balken), Volumen pro Woche, **Muskel-Belastung** (7.3), **Ziele** (7.4), **Studio-Statistik** (je Studio: Trainings gesamt/30 Tage, Ø Dauer, meist genutzter Wochentag + Tageszeit, Ø Puls), **CSV-Export** aller Sätze (13.4).
- **Historie:** Liste aller Trainings (Monats-Scrollbar). Tippen → Detail, im Aktionsmenü **Bearbeiten** (Sätze nachträglich korrigieren) und Löschen.
- **Rückblick (2.7):** Karte oben im Fortschritt → Folien für Monat, Quartal, Halbjahr oder Jahr (wählbar, Pfeile wechseln den Zeitraum). Inhalt: Trainings mit Vergleich zum Vorzeitraum, Übungen, Sätze, Wiederholungen, bewegtes Gewicht mit einem Vergleichsobjekt (Tiere, Gegenstände, Fahrzeuge; nur ab 2 Stück), Trainingszeit und Wochentage, Muskelgruppe Nr. 1, häufigste Übungen. „Teilen“ erstellt ein PNG (1080×1440) mit eigenem Design, ohne Fremd-Logos oder -Bilder. Option „Rückblick anzeigen“ (Training, an). Option „Rückblick-Benachrichtigung“ (Training, an): Am Ende eines Zeitraums meldet eine Benachrichtigung den Rückblick; sie erscheint höchstens 7 Tage nach Ende und nur einmal, Antippen öffnet ihn direkt. Nachträglich ist jeder Zeitraum über den Fortschritt wieder erreichbar. Wiedereinstiegs-Sätze folgen derselben Einstellung wie die Statistik (Option für Wiedereinstieg-Trainings).
- **Training als Datei (2.2):** Auf der Trainings-Zusammenfassung „Training als Datei speichern“ → TCX-Datei mit Startzeit, Dauer, Ø- und Max-Puls sowie dem Plannamen. Zum manuellen Hochladen in Strava oder Garmin Connect gedacht. Einzelne Sätze stehen nicht drin. Kein automatischer Upload, keine Weitergabe an Dritte.
- **Körper** mit Unter-Reitern **Gewicht · Maße · Schritte** (Schritte nur mit Health-Connect-Freigabe, 13.3).
- **Körpergewicht:** Karte mit „Aktuelles Gewicht“, optional **Zielgewicht** (gestrichelte Linie im Plot), Knopf „Aktualisieren“ (Eintrag Datum + kg; Komma/Punkt). Plot mit Auswahl Tageswerte/Wochenmittel und Zeitraum.

### 7.3 Muskel-Belastung pro Woche **[FEST, 1.9]**
- Männchen (vorne + hinten) eingefärbt nach Arbeitssätzen je Muskel und Woche: Hauptmuskel = 1 Satz, Hilfsmuskel = ½. Umschalter „Letzte 7 Tage“ / „Ø 4 Wochen“.
- Liste aller Muskeln mit Sätzen/Woche und Balken mit grünem Zielbereich **10–20 Sätze**; darunter grau, darüber rot.
- Muskel am Männchen antippen → Liste zeigt nur diesen; nochmal tippen → alle. Zwei Finger zoomen.
- Wiedereinstieg / leichte Woche zählen nur mit Option „Wiedereinstieg in Statistik“.

### 7.4 Ziele mit Prognose **[FEST, 1.9]**
- Je Übung ein Ziel: **Max. Gewicht** oder **e1RM** in kg (Fortschritt → Übungen → „Ziel setzen“). Ausgangswert = Stand beim Anlegen.
- Fortschrittsbalken Ausgangswert → Ziel; Ziellinie im Diagramm bei passender Messgröße.
- Prognose: lineare Regression über die Trainings der letzten 120 Tage (mind. 3 Trainings über ≥ 2 Wochen). Kein Aufwärtstrend oder > 2 Jahre → „keine Prognose“.
- Beim Beenden eines Trainings wird geprüft, ob Ziele erreicht sind („Erreicht am …“). Wiedereinstieg / leichte Woche zählen nicht.
- Alle Ziele zusätzlich unter Fortschritt → Übersicht. Löschen weich (`deleted`), damit der Sync es nicht zurückholt.

### 7.5 Körpermaße **[FEST, 1.9]**
- Brust, Taille, Hüfte, Oberarm, Oberschenkel, Wade, Hals (cm) und Körperfett (%). Auswahl als Chips (• = hat Einträge).
- Karte: aktueller Wert, Veränderung seit erstem Eintrag, Verlauf (3 M · 6 M · 1 J · Alles). Eintragen mit Komma/Punkt; Löschen mit „Rückgängig“.
- Fortschrittsfotos: bewusst noch nicht (ROADMAP).

---

## 8. Reiter „Optionen“

**Aufbau (2.0):** Die Hauptseite ist eine kurze Liste großer Zeilen mit Icon → je eine Unterseite:
**Gruppen (2.7):** Allgemein (Sprache, Darstellung, Hintergrund, **Health Connect**) · Training (Training, Pause & Ton, Vorschläge & Erinnerungen, Archiv) · Daten (Daten & Sync, GitHub, Sicherungen, Übungsbilder) · Info (Updates, Changelog, Version).
Unterseiten: allgemein (Sprache, Darstellung, Hintergrund) · Training · Pause & Ton · Vorschläge & Erinnerungen · **Health Connect** · Daten & Sync (GitHub, Sicherungen, Übungsbilder) · Archiv · Updates & Info (Updates, Changelog, Version).
Schalter und Regler der Unterseiten werden aus der Feature-Registry erzeugt (AI_RULES §5). Gruppen:

| Gruppe | Option | Default |
|---|---|---|
| Allgemein | Sprache | Deutsch |
| | Theme (Hell/Dunkel/System) | System |
| | Hintergrundbild | aus |
| | Erster Wochentag für Streak | Montag (fest) |
| Training | Gewichtsvorschläge (Progression) anzeigen | an |
| | „Schaffbar“-Spalte (RIR) anzeigen | an |
| | lbs zusätzlich unter kg anzeigen | an |
| | Fotos statt Muskel-Männchen als Übungsbild | aus |
| | RIR beim Abhaken abfragen (Spalte dann ausgeblendet) | aus |
| | Pausentimer automatisch starten | an |
| | Lautstärke „Gleich geht's los“-Ton (10 s vor Pausenende) | 50 % (0 % = aus) |
| | Lautstärke Pausenende-Ton | 50 % (0 % = aus) |
| | Vibration am Pausenende | an |
| | Bildschirm während Training anlassen | aus |
| | Übungsbilder im Training anzeigen | an |
| | Standard-Satzanzahl neue Übung | 3 |
| | Aufwärmsätze standardmäßig | aus |
| | Trainingsziel (Default für neue Pläne) | Muskelaufbau |
| Vorschläge | Vorschlagskarten auf Startseite | an |
| | Wiedereinstieg nach Pause anbieten | an |
| | Pause gilt ab (Tage) | 14 |
| | Wiedereinstiegs-Trainings in Statistik einrechnen | **aus** |
| | Erinnerungen (Benachrichtigungen, siehe 12.1) | an |
| | Uhrzeit für Erinnerungen | 18:00 |
| Daten | GitHub-Repo verbinden/trennen, Token ändern, Test | – |
| | Jetzt synchronisieren · Sync nur im WLAN | – · aus |
| | Backups (Liste, Wiederherstellen, Jetzt sichern, Exportieren/Teilen) | – |
| | Übungsdatenbank aktualisieren | – |
| Updates | Nach Updates suchen (Knopf) | – |
| | Automatisch beim Start suchen | an |
| | Changelog anzeigen | – |
| Info | App-Version (klein, unten) | – |

---

## 9. Algorithmen

Alle in `domain/`, reine Funktionen, unit-getestet. Zahlen sind **[VORSCHLAG]**, als Konstanten zentral in einer Config-Datei.

### 9.1 Pausenzeiten (Default je Übung)
Orientiert an gängigen Trainingsempfehlungen (Grundübungen länger als Isolationsübungen, Krafttraining länger als Ausdauer):

| Ziel | Grundübung schwer (Kniebeuge, Kreuzheben, Bank, Rudern LH, Schulterdrücken) | Grundübung sonstige | Isolation | Core/Körpergewicht |
|---|---|---|---|---|
| Kraft | 180 s | 150 s | 90 s | 60 s |
| Muskelaufbau | 120 s | 90 s | 75 s | 60 s |
| Ausdauer | 60 s | 60 s | 45 s | 30 s |

„Schwer“ = Mechanik *compound* + Ausrüstung Langhantel bzw. Liste in Config. Pro Plan-Übung überschreibbar.

### 9.2 Ziel-Wiederholungsbereiche
Kraft 3–6 · Muskelaufbau 8–12 · Ausdauer 15–20. Ziel-RIR: Kraft 2, Muskelaufbau 1–2, Ausdauer 1–3.

### 9.3 Leistungsschätzung & Progression
- **e1RM (Epley mit RIR):** `e1RM = kg × (1 + (Wdh + RIR) / 30)`; RIR fehlt → 2; Sätze mit Wdh + RIR > 30 werden nicht für e1RM genutzt (zu ungenau).
- **Gewicht für Ziel-Wdh.:** `kg = e1RM / (1 + (ZielWdh + ZielRIR) / 30)`, gerundet auf den Gewichtsschritt (9.4).
  - Beispiel: 20 × 40 kg, RIR 0 → e1RM ≈ 66,7 kg → 10 Wdh. bis zum Muskelversagen ≈ 50 kg, mit 2 Wdh. Reserve (RIR 2) → **≈ 47,5 kg**.
- **Innerhalb des Trainings (nach ✓):** Der nächste Satz wird neu vorgeschlagen, **nur wenn dessen Felder noch nicht vom Nutzer geändert wurden**:
  - RIR ≥ ZielRIR + 2 oder Wdh. über Bereich → Gewicht +1 Schritt (bei sehr großem Abstand per e1RM-Formel)
  - RIR im Zielbereich → gleich lassen
  - RIR 0 und Wdh. unter Bereich → Gewicht −1 Schritt
  - Vom Nutzer eingetippte Werte werden **nie** überschrieben.
- **Zwischen Trainings (Doppel-Progression):** Wurden beim letzten Mal in **allen** Arbeitssätzen das obere Ende des Bereichs mit RIR ≥ ZielRIR geschafft → Gewicht +1 Schritt, Wdh. auf unteres Ende. Sonst gleiches Gewicht, Wdh. +1 (bis obere Grenze). Zweimal hintereinander Bereich verfehlt → −1 Schritt.
- Gerätestufen: Progression in Stufen (+1 Stufe), Anzeige in kg.

### 9.4 Gewichtsschritte (Default, pro Studio änderbar)
Langhantel 2,5 kg · SZ-Stange 2,5 kg · Kurzhantel 2 kg · Kabelzug 2,5 kg · Maschine 5 kg bzw. 1 Stufe · Kettlebell 4 kg · Körpergewicht: Wdh. statt Gewicht.

### 9.5 Gerät (Bereich, Schrittweite, Stufen)
Chip **„Gerät“** im Übungs-Screen, je Studio und Übung:
- **Min. kg / Max. kg** (optional) und **Schrittweite**. Vorgabe ist der Studio-Schritt der Ausrüstung (9.4); Haken „für alle … in diesem Studio übernehmen“ ändert den Studio-Standard.
- **Alle Vorschläge** (Vorbelegung, Progression, Aufwärmen, Wiedereinstieg) werden auf das Raster `Min + k × Schritt` gerundet und auf den Bereich begrenzt – die App schlägt nie +2,5 kg vor, wenn das Gerät nur 5er-Schritte hat.
- **Gerät mit Stufen** (optional): Tabelle Stufe → kg **oder** lineare Regel `kg = Start + Stufe × Schritt`. Dann ist die Eingabe in Stufen möglich (Einheiten-Kopf kg ⇄ lbs ⇄ Stufe), darunter sofort kg; Vorschläge springen nur auf vorhandene Stufen.

### 9.6 Wiedereinstieg nach Pause
- Beim Start eines Trainings: Tage seit letztem abgeschlossenen Training ≥ Schwelle (Default 14) → Dialog mit Bild: „Du warst X Tage nicht da. War das eine Pause (z. B. krank)? Training leichter anpassen?“ [Ja, leichter] [Nein, normal].
- Faktoren auf die vorgeschlagenen **Gewichte** (Wdh. bleiben, Satzanzahl −1 ab 4 Wochen Pause):

| Pause | 1. Training | 2. Training | 3. Training |
|---|---|---|---|
| 14–27 Tage | 80 % | 90 % | normal |
| 28–55 Tage | 70 % | 85 % | normal |
| ≥ 56 Tage | 60 % | 75 % | 90 % |

- Diese Trainings sind als **„Wiedereinstieg“** gekennzeichnet (Symbol), werden nicht als Rekord gewertet und zählen nur in die Statistik, wenn die Option an ist (Default aus). Sie zählen **immer** für den Streak.
- Temporär: Die Faktoren verändern nicht die gespeicherte Progression; danach wird wieder normal aus den letzten **normalen** Trainings gerechnet, aber höchstens mit dem, was im Wiedereinstieg tatsächlich geschafft wurde + 1 Schritt.

### 9.7 Dauer-Schätzung
- Pro Plan-Übung: `Sätze × (Satzdauer + Pause) + Wechselzeit`. Defaults: Satzdauer 40 s, Wechselzeit 90 s.
- Aus der Historie gelernt: gemessene Zeit von Haken zu Haken je Übung und Gesamtdauer je Plan (gleitender Mittelwert der letzten 5 Trainings) ersetzen die Defaults schrittweise.

### 9.8 Plan-Generator
Eingaben (große Bildknöpfe): **Typ** (Push · Pull · Beine · Ganzkörper · Oberkörper · Unterkörper) **oder Haken „Muskelgruppen wählen“** · **Dauer** (30/45/60/75/90 min) · **Ziel** optional (Muskelaufbau · Kraft · Ausdauer) · **Ausrüstung** (4.1.1).

**Muskelgruppen wählen:** Haken setzen → die Typ-Auswahl klappt zu, die Muskelfigur klappt auf (Haken raus → umgekehrt). Kein Erklärtext am Haken. Figur (vorne + hinten, mit zwei Fingern zoombar). Muskel antippen zeigt den Namen; 1× = wenig, 2× = mittel, 3× = viel, 4× = aus (Farbe wird kräftiger). Die Auswahl bleibt erhalten, auch wenn der Haken raus ist oder neu gemischt wird. Ein Muskel mit „viel“ kommt öfter dran; Übungen, die mehrere gewählte Muskeln treffen (auch als Hilfsmuskel), werden bevorzugt, Übungen für nicht gewählte Muskeln abgewertet.
Ablauf:
1. Muskelgruppen nach Typ (Push = Brust, Schultern vorne/seitlich, Trizeps; Pull = Rücken, Bizeps, hintere Schulter; Beine = Quadrizeps, Beinbeuger, Gesäß, Waden; Ganzkörper = je 1 Grundübung pro großer Gruppe …).
2. Nur Übungen mit verfügbarer Ausrüstung (4.1.1).
3. Bevorzugt Übungen, die schon trainiert wurden (Historie) und Favoriten; sonst bekannte Standardübungen (Liste in Config).
4. Erst Grundübungen, dann Isolation; Satzanzahl/Wdh./Pause nach Ziel.
4a. Reihenfolge: innerhalb von Grund- bzw. Isolationsübungen am **selben Gerät bleiben** (Kabelzug → Kabelzug). Beim Ganzkörper-Training stattdessen Ober- und Unterkörper abwechseln.
5. Übungen hinzufügen, bis geschätzte Dauer (9.7) erreicht ist.
6. Ergebnis als Vorschau → bearbeitbar → „Als Plan speichern“ oder „Direkt starten“.

### 9.9 Streak
- Kalenderwoche **Montag–Sonntag** (lokale Zeit), Woche zählt mit ≥ 1 abgeschlossenen Training (auch „trotzdem beendet“ und Wiedereinstieg).
- Anzeige: Flamme + Anzahl Wochen in Folge. Die laufende Woche bricht den Streak erst, wenn sie ohne Training endet. Ist die aktuelle Woche noch offen, ist die Flamme grau statt orange.

---

## 10. Auswertung

### 10.1 Kennzahlen pro Training
Sätze geschafft/geplant, Volumen (kg), Dauer, Anzahl Übungen, Rekorde.

### 10.2 Rekorde (je Übung, ohne Aufwärm- und Wiedereinstiegssätze)
- Höchstes Gewicht (bei ≥ 1 Wdh.)
- Höchstes e1RM
- Meiste Wdh. bei gleichem oder höherem Gewicht als bisher
- Höchstes Volumen in einem Training

---

## 11. Notizen **[FEST]**
- **Studio-Notiz je Übung** (z. B. „Sitzhöhe 4“) – gilt in allen Plänen dieses Studios.
- **Plan-Notiz je Übung** – gilt nur in diesem Plan.
- **Trainings-Notiz** – für ein einzelnes Training (z. B. „Schulter zwickt“).
Nur über das Aktionsmenü erreichbar; vorhandene Notiz = kleines Notiz-Symbol an der Übungskarte.

---

## 12. Vorschlagssystem
Regeln (jede einzeln abschaltbar in Optionen, Karten wegwischbar):
- Lange Pause → Wiedereinstieg anbieten (9.6).
- Diese Woche noch kein Training und Sonntag naht → „Streak retten“ mit kürzestem Plan.
- Plan-Rotation: „Heute dran: Pull“ (der am längsten nicht gemachte Plan des Studios).
- Muskelgruppe seit ≥ 10 Tagen nicht trainiert → passenden Plan/Generator vorschlagen.
- Übung stagniert (e1RM 4 Trainings ohne Anstieg) → Hinweis im Aktionsmenü „Fortschritt“ (Gewicht reduzieren / Variante).
- Viele Wochen am Stück trainiert → leichte Woche vorschlagen (12.4).

### 12.4 Leichte Woche (Deload) **[FEST, 1.9]**
- Karte auf dem Start-Reiter, wenn **X Wochen am Stück** trainiert wurde (Option, Standard 6, 3–16) **oder** ≥ 4 Wochen am Stück und ≥ 3 Übungen stagnieren. Gezählt wird ab der letzten leichten Woche bzw. dem letzten Wiedereinstieg. „Später“/Wegwischen → in der nächsten Kalenderwoche wieder.
- „Leichte Woche starten“ → 7 Tage lang: Sätze ≈ 60 % (aufgerundet, mind. 1), Gewicht 90 % (auf das Geräteraster gerundet). Karte „Leichte Woche läuft – noch n Tage“, Tippen → vorzeitig beenden.
- Technisch: Wiedereinstiegs-Feld der Trainings mit eigener Stufe 9 (`DELOAD_STAGE`) → zählt nie für Rekorde, Statistik (außer Option), Stagnation und Ziele. Danach starten die Vorschläge beim letzten normalen Stand (ohne Steigerung).
- Abschaltbar: Optionen → Vorschläge → „Leichte Woche vorschlagen“.

### 12.1 Erinnerungen per Benachrichtigung **[FEST]**
- Funktionieren **komplett lokal auf dem Handy, auch wenn die App geschlossen ist** (WorkManager, täglich zur eingestellten Uhrzeit prüfen; nach Neustart des Handys automatisch wieder aktiv). Kein Server, kein Internet nötig.
- Jede Erinnerung einzeln abschaltbar:
  - **Streak in Gefahr:** Samstag und Sonntag, wenn diese Woche noch kein Training.
  - **Lange Pause:** nach 7 Tagen ohne Training, danach höchstens alle 3 Tage.
  - **Training pausiert:** ein pausiertes Training ist älter als 1 Tag.
- Tippen auf die Benachrichtigung → App öffnet direkt den passenden Plan.

---

## 13. Sync, Datenformat, Backup

### 13.1 Struktur im privaten Repo **[FEST, umgesetzt]**
```
/meta.json                                   Schema-Version, App-Version
/studios/<id>.json                           Studio inkl. Ausrüstung und Gewichtsschritten
/plans/<id>.json                             Plan + Plan-Übungen (inkl. Notiz, Aufwärmen, Hinweis)
/cycles/<id>.json                            Trainingswochen
/sessions/<JJJJ>/<JJJJ-MM-TT>_<id>.json      ein Training = eine Datei (laufende Trainings nicht)
/custom_exercises/<id>.json                  eigene Übungen (Foto bleibt lokal)
/notes/<studioId>.json                       Notizen je Übung und Studio
/device_levels/<studioId>.json               Gerätestufen
/bodyweight/<id>.json                        Körpergewicht
/favorites.json                              Favoriten
/goals/<id>.json                             Übungsziele (1.9)
/measurements/<id>.json                      Körpermaße (1.9)
```
- Ein Sync = ein Commit über die Git-Data-API. Änderungen werden per Git-Blob-SHA erkannt (lokaler Stand in `sync_state.json`).
- Konflikte: nur eine Seite geändert → diese gewinnt; beide geändert → neueres `updatedAt` gewinnt, Listen (Notizen, Stufen, Favoriten) werden vereinigt.
- Remote wird nie still gelöscht. Sync läuft automatisch nach Änderungen (bei Internet bzw. nur WLAN, einstellbar) und alle 6 h.
- Laufendes Training wird erst beim Pausieren/Beenden hochgeladen (lokal sofort gespeichert).

### 13.2 Lokale Backups
- Vollständiger Export (alle Daten als JSON, ohne Übungsbilder) als ZIP in App-Speicher.
- Automatisch: nach jedem beendeten Training und beim ersten App-Start des Tages. **Max. 5**, ältestes wird gelöscht.
- Optionen: Liste (Datum, Größe), Wiederherstellen (vorher Sicherung des aktuellen Stands), „Jetzt sichern“, Exportieren/Teilen (z. B. in Downloads).

---

### 13.3 Health Connect **[FEST, 1.8]**
Optionen → Health Connect (eigener Screen): Zugriff verwalten · Alle aktivieren · Im Hintergrund abgleichen (alle 6 h) · **Von Health Connect übernehmen:** Körpergewicht (fremde Apps, z. B. Waage) · **In Health Connect speichern:** Trainings (Krafttraining mit Beginn, Ende, Planname) und Körpergewicht.
- **Lesen (1.9):** **Herzfrequenz im Training** – Ø und Maximum im Zeitraum Start–Ende des Trainings, gespeichert am Training (`avgHr`, `maxHr`), gezeigt in der Zusammenfassung, Studio-Statistik und CSV. Abfrage beim Öffnen der Zusammenfassung (sofort und nach 30 s) und beim Abgleich für Trainings der letzten 3 Tage. **Schritte** – nur Anzeige (Fortschritt → Körper → Schritte, 14 Tage), nichts wird gespeichert.
- Herzfrequenz und Schritte werden nie geschrieben. Ernährung, Schlaf → ROADMAP.
- Export per `clientRecordId` (kein Doppelt-Speichern), gelöschte Einträge werden beim nächsten Abgleich auch dort gelöscht; übernommene Gewichte werden nicht zurückgeschrieben.
- Abgleich ca. 20 s nach Änderungen an Trainings/Körpergewicht, wenn eingeschaltet.

### 13.4 Export und Plan teilen **[FEST, 1.9]**
- **CSV:** Fortschritt → Übersicht → „Alle Sätze als CSV exportieren“ → Speicherort wählen. Eine Zeile pro erledigtem Satz: Datum, Uhrzeit, Studio, Plan, Übung, Übungs-ID, Satz, Aufwärmsatz, Wdh., Gewicht (kg), RIR, Art (Normal/Wiedereinstieg/Leichte Woche), Dauer, Ø/Max Puls. Semikolon, UTF-8 mit BOM, Dezimalkomma bei Deutsch.
- **Plan teilen:** Plan-Aktionsmenü → „Plan teilen“ → Teilen-Dialog des Systems mit `<Name>.fcplan.json` (Format `fitnesscoach-plan`, Version 1). Enthält nur die Plan-Struktur (Übungen, Sätze, Wdh., Pause, Aufwärmen, Hinweis, Notiz) und eigene Übungen ohne Foto – **keine** Gewichte, Historie oder persönliche Daten. Stufen → kg.
- **Plan importieren:** letzte Pager-Seite „Plan importieren“ → Datei wählen → neuer Plan im aktuellen Studio. Eigene Übungen werden nur angelegt, wenn es sie noch nicht gibt.
- Datei-Freigabe über `FileProvider` nur für den Cache-Ordner `share/`.

## 14. Updates
- Beim Start (max. alle 6 h) + Knopf in Optionen: GitHub-Releases-API des öffentlichen Repos abfragen, Version vergleichen.
- Neues Update → Pop-up mit Bild: „Update verfügbar: 1.4“, Changelog-Auszug, [Installieren] [Später]. „Später“ → beim nächsten App-Start wieder.
- Installieren: APK im Hintergrund laden (Fortschritt), Installation per `PackageInstaller` starten → Android-Bestätigung (1 Tap, technisch nicht vermeidbar) → nach Installation Benachrichtigung „Update installiert – Öffnen“ (Android startet die App nicht selbst neu).
- **Vor der Installation (2.0):** Signatur und Versionsnummer der geladenen APK werden mit der installierten App verglichen. Passt die Signatur nicht (z. B. alte Test-Version mit anderem Schlüssel), wird nicht installiert, sondern erklärt, wie man einmalig neu installiert (Sicherung exportieren → deinstallieren → APK von GitHub → Sicherung importieren), Knopf „GitHub öffnen“.
- Jeder Fehler von Android (abgebrochen, blockiert, Speicher, Konflikt) erscheint als Satz im Dialog bzw. als Benachrichtigung. Bei Erfolg beendet Android die App selbst; danach „Update installiert – Öffnen“.
- Changelog-Screen in Optionen: alle Versionen aus `CHANGELOG.md` (im APK mitgeliefert) + ggf. neuere aus GitHub.

---

## 15. Themes & Hintergründe **[FEST, umgesetzt]**
- Hell / Dunkel / System.
- Fitness-Hintergründe: eigene, in der App gezeichnete Motive (Puls, Stahl, Sonnenaufgang, Wald) – dezent hinter dem Start-Reiter und der Zusammenfassung. Keine Fremdbilder, daher keine Lizenzfragen. Auswahl in Optionen, „Kein“ möglich.

---

## 16. Etappenplan **[erledigt]**

Alle Etappen 1.0–1.6 sind zusammen als **Version 1.6** umgesetzt (erste veröffentlichte Version); **1.7** setzt das erste Feedback aus dem Test um, **1.8** bringt die gemeinsame Trainingswoche und Health Connect, **1.9** die ersten Roadmap-Punkte (Muskel-Belastung, leichte Woche, Ziele, Körpermaße, Export, Studio-Statistik, Puls und Schritte), **2.0** Ausrüstung als Filter, Archiv und die neu gegliederten Optionen (siehe CHANGELOG).
Grundgerüst, Ersteinrichtung, Studios/Pläne/Training, Pausentimer, Update-Pop-up · GitHub-Sync + lokale Backups · Fortschritt, Rekorde, Historie, Körpergewicht · Progression, RIR, lbs, Gerätestufen, Notizen · Kopieren, Aufwärmsätze, eigene Übungen mit Foto · Wiedereinstieg, Vorschlagskarten, Erinnerungen · Plan-Generator, gelernte Dauer · Hintergründe, deutsche Anleitungen für alle Übungen.

Weitere Versionen (2.1 …) nur nach neuen Wünschen; Ideen sammelt docs/ROADMAP.md.

---

## 17. Entschieden / Nicht geplant
- Supersätze: **nicht geplant**.
- Scheibenrechner: **nicht geplant**.
- PC-Version: **nicht geplant**.

## 18. Offene Punkte
Keine.
