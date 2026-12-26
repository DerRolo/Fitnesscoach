# Changelog

Format: neueste Version oben. Versionen: 1.0, 1.1, … 1.9, 2.0, …
Jede Version: Abschnitt „Neu“, „Geändert“, „Behoben“, optional „Intern“.

## [2.9] – 2026-12-26
### Neu
- Plan-Vorschau: Übungen lassen sich vor dem Speichern anpassen. Griff gedrückt halten und ziehen = Reihenfolge ändern. ⋯ = Übung tauschen oder entfernen. „Übung hinzufügen“ ergänzt eine Übung. Beim Tauschen werden nur passende Muskelgruppen und die Ausrüstung angeboten.

## [2.8] – 2026-12-26
### Behoben
- Update scheiterte auf Xiaomi/HyperOS weiter mit „INSTALL_FAILED_ABORTED: Permission denied“. Die App öffnet die APK jetzt direkt im normalen Android-Installer (wie die Musikplayer-App), statt eine eigene Installation zu starten.

## [2.7] – 2026-12-26
### Neu
- Rückblick: Im Fortschritt gibt es eine Karte „Rückblick“. Sie zeigt Folien für einen Monat, ein Quartal, ein Halbjahr oder ein Jahr: Trainings, Übungen, Sätze, Wiederholungen, bewegtes Gewicht, Trainingszeit, Lieblingstag, Muskelgruppe Nr. 1 und häufigste Übungen. Zeitraum und Blick in die Vergangenheit lassen sich umschalten. Teilen erstellt ein Bild (PNG) mit dem Rückblick.
- Trainings werden mit dem Vorzeitraum verglichen.
- Gewicht wird mit einem Vergleich verglichen: Tiere, Gegenstände und Fahrzeuge (z. B. Hunde, Klaviere, Busse, Wale), ab 2 Stück.
- Rückblick-Benachrichtigung: Am Ende eines Monats, Quartals, Halbjahrs oder Jahres meldet die App, dass der Rückblick bereit ist. Antippen öffnet ihn. Höchstens 7 Tage nach Ende, nur einmal.
- Option „Rückblick anzeigen“ und „Rückblick-Benachrichtigung“ (Training), standardmäßig an.

### Geändert
- Optionen-Hauptseite in Gruppen gegliedert: Allgemein (inkl. Health Connect), Training (inkl. Archiv), Daten, Info.

### Intern
- Neue Berechnung `domain/Recap.kt` (ohne Android-Abhängigkeit), Screen `feature/recap/RecapScreen.kt`, Bildausgabe `RecapImage.kt`, Deep-Link `RecapLink.kt`. Erinnerungs-Job prüft Rückblicke (SharedPreferences `recap_notify`). Keine Datenbankänderung.

## [2.6] – 2026-12-14
### Neu
- Studio löschen: Im Studio-Menü gibt es „Studio löschen“ statt „Studio archivieren“. Gelöscht werden das Studio mit allen Plänen, Trainings, Notizen und Geräte-Stufen, auf dem Handy und im GitHub-Daten-Repo. „Nur archivieren“ bleibt als Alternative im selben Dialog.
- Gibt es im Studio schon Trainings, fragt die App vorher, ob der Verlauf als CSV-Datei gespeichert werden soll (Excel, andere Apps). Bricht man die Dateiauswahl ab oder scheitert das Speichern, wird nichts gelöscht.

### Intern
- Sync kann jetzt gezielt Dateien im Repo löschen (Liste „pending_delete“, Git-Tree mit `sha: null`). Ältere Stände bleiben in der Git-Historie. Keine Datenbankänderung.

## [2.5] – 2026-12-14
### Behoben
- Update scheiterte auf manchen Handys (z. B. Xiaomi) mit „INSTALL_FAILED_ABORTED: Permission denied“. „Nochmal versuchen“ öffnet jetzt den normalen Android-Installer, dort einmal auf „Aktualisieren“ tippen.

## [2.4] – 2026-12-14
### Geändert
- Design-Feinschliff: Im hellen Modus sind Akzent, Grün, Rot und graue Schrift etwas dunkler und damit besser lesbar (Kontrast überall mindestens 4,5:1). Die Schrift auf grünen und roten Flächen ist im dunklen Modus dunkel statt weiß.
- Dialoge liegen eine Stufe heller als Karten und haben eine feine Kante. Rahmen sind halbtransparent statt grau.
- Übungsbilder in Listen haben passend gerundete Ecken zur Karte.
- Waagerecht scrollbare Leisten (Studios, Übungs-Daumen, Aktions-Chips, Messwerte) blenden am Rand weich aus, wenn noch mehr kommt.
- Wechselnde Icons (Haken/Schloss, Stern, Auf-/Zuklappen) blenden weich über.
- Übungsfotos ohne weißen Kasten: Das Weiß verschmilzt mit der Fläche, im dunklen Modus liegen die Fotos auf einer gedämpft hellen Fläche.

### Intern
- Neue Tokens `onPositive`, `onDanger`, `raised`, `hairline`, `Dim.innerPad`; neue Helfer `dialogEdge()`, `fadingEdges()`, `IconSwap` in `core/designsystem/Polish.kt`.

## [2.3] – 2026-12-14
### Behoben
- Trainingszeit lief nach Verlassen des Trainings (Zurück-Pfeil, App geschlossen) tagelang weiter. Läuft ein Training 2 Stunden ohne abgehakten Satz, pausiert die App es beim nächsten Öffnen automatisch. Die Zeit zählt nur bis zum letzten Satz. Weiter geht es erst mit „Training fortsetzen“. Ein schon hängendes Training wird so ebenfalls korrigiert.

## [2.2] – 2026-12-14
### Neu
- Training als Datei speichern: In der Trainings-Zusammenfassung gibt es den Knopf „Training als Datei speichern“. Die Datei (TCX) enthält Startzeit, Dauer, Ø- und Max-Puls. Sie lässt sich in Strava oder Garmin Connect hochladen. Die App lädt nichts selbst hoch und schickt keine Daten an Dritte.

### Intern
- Neue Klasse `SessionExport` (TCX-Erzeugung ohne zusätzliche Bibliothek). Keine Datenbankänderung, Version bleibt bei 6.

## [2.1] – 2026-12-03
### Neu
- Pläne endgültig löschen: Plan-Menü → „Löschen“ fragt „Endgültig löschen“ oder „Nur archivieren“. Im Archiv lassen sich Pläne ebenfalls löschen (Mülleimer). Erledigte Trainings bleiben in der Historie.

### Intern
- Datenbank Version 6 (Migration 5 → 6: Spalte `deleted` am Plan). Gelöschte Pläne bleiben als Markierung ohne Übungen, damit der Sync sie nicht zurückholt.

## [2.0] – 2026-12-03
### Neu
- Ausrüstung als Filter: Beim Anlegen eines Studios fragt die App „Welche Geräte gibt es hier?“ – einfach antippen. Generator, „Plan anpassen“ und die Übungssuche nehmen nur passende Übungen; in der Suche ist der Filter „Ausrüstung“ schon gesetzt und lässt sich ändern.
- Eigene Ausrüstung je Plan (Plan-Menü → Ausrüstung), z. B. zusätzliche Geräte; „Wie Studio“ setzt zurück. Auch im Generator wählbar.
- Hinweis, wenn eine Übung im Plan ein Gerät braucht, das im Studio fehlt: Ausrüstung übernehmen, ansehen oder trotzdem hinzufügen.
- Archiv: Pläne archivieren (mit „Rückgängig“) und ganze Studios archivieren. Zurückholen über Archiv (Studio-Menü, Optionen oder letzte Plan-Karte).
- Trainings pro Woche: einfach auf „Trainingswoche“ tippen.

### Geändert
- Optionen aufgeräumt: kurze Übersicht mit Unterseiten (Allgemein, Training, Pause & Ton, Vorschläge, Health Connect, Daten & Sync, Archiv, Updates & Info). Health Connect steht jetzt direkt auf der Hauptseite.
- Generator: Haken heißt nur noch „Muskelgruppen wählen“, ohne Erklärtext. Haken an → Typ-Auswahl klappt zu und die Muskelfigur auf, Haken aus → umgekehrt.
- „Löschen“ bei Plänen und Studios heißt jetzt ehrlich „Archivieren“ – es wurde nie etwas gelöscht.
- Kürzere Hinweise bei der Muskel-Belastung.

### Behoben
- „Plan teilen“ konnte abbrechen, wenn sich das Menü schloss, bevor die Datei fertig war.
- GitHub verbinden: getrennte Felder für Benutzername und Repo-Name (Vorschlag „fitnesscoach-daten“), „besitzer/repo“ geht auch. Unter den Feldern steht, was noch fehlt; „Verbinden“ prüft erst und speichert nur, wenn das private Repo erreichbar ist. Knopf „Token auf GitHub erstellen“.
- Update-Installation scheiterte still: Jetzt prüft die App vor dem Installieren Signatur und Version und zeigt jeden Fehler als Satz (z. B. „andere Signatur – einmalig neu installieren“). Während der Installation bleibt der Dialog offen; Android schließt die App dabei selbst.

### Intern
- Datenbank Version 5 (Migration 4 → 5: Spalte `equipment` am Plan). Plan-Dateien zum Teilen enthalten die Plan-Ausrüstung.
- AI_RULES §4.6 „Stil-Treue bei Erweiterungen“, §5 Optionen mit Unterseiten.

## [1.9] – 2026-12-03
### Neu
- Muskel-Belastung pro Woche (Fortschritt → Übersicht): Männchen nach Sätzen je Muskel eingefärbt, „Letzte 7 Tage“ oder „Ø 4 Wochen“, Liste mit grünem Zielbereich 10–20 Sätze. Muskel antippen zeigt nur diesen.
- Leichte Woche (Deload): Nach mehreren Wochen am Stück (Standard 6, einstellbar) oder wenn mehrere Übungen stagnieren, schlägt eine Karte eine leichte Woche vor – 7 Tage mit ca. 60 % der Sätze und 90 % des Gewichts. Zählt nicht für Rekorde; danach geht es beim letzten Stand weiter.
- Ziele mit Prognose: je Übung Zielgewicht oder Ziel-e1RM, Fortschrittsbalken, Ziellinie im Diagramm und Prognose, wann du es erreichst. Alle Ziele auch in der Übersicht.
- Körpermaße (Fortschritt → Körper → Maße): Brust, Taille, Hüfte, Oberarm, Oberschenkel, Wade, Hals und Körperfett mit Verlauf.
- Export: alle Sätze als CSV (für Excel/LibreOffice). Pläne teilen (Plan-Menü → „Plan teilen“) und importieren (letzte Seite → „Plan importieren“) – nur die Plan-Struktur, keine Gewichte oder Historie.
- Studio-Statistik: Trainings, Ø Dauer, übliche Tage und Uhrzeiten je Studio.
- Health Connect: Herzfrequenz im Training (Ø und Max in der Zusammenfassung, z. B. von der Uhr) und Schritte der letzten 14 Tage (Fortschritt → Körper → Schritte). Beides nur lesend.

### Geändert
- Reiter Körper hat Unter-Reiter Gewicht · Maße · Schritte.
- Die alte Muskelgruppen-Verteilung in der Übersicht ist durch die Muskel-Belastung ersetzt.

### Intern
- Datenbank Version 4 (Migration 3 → 4: Tabellen `goal`, `measurement`, Spalten `avgHr`/`maxHr` am Training). Sync-Ordner `goals/`, `measurements/`; Backups enthalten beides.
- FileProvider nur für den Cache-Ordner `share/`.
- Build: Android Gradle Plugin 8.9.1 und compileSdk 36 (von Health Connect 1.1.0 verlangt); targetSdk bleibt 35.

## [1.8] – 2026-12-03
### Neu
- Gemeinsame Trainingswoche für alle Studios: Umschalter „Woche je Studio“ / „Alle Studios zusammen“ unter dem Wochentitel. Gemeinsam wischst du durch die Pläne aller Studios, oben wählt sich das passende Studio automatisch; eigenes Wochenziel für alle Studios.
- Health Connect (Optionen → Health Connect): Körpergewicht von anderen Apps übernehmen, Körpergewicht und Trainings dort speichern, Abgleich im Hintergrund.
- Roadmap mit den nächsten Ideen (docs/ROADMAP.md).

### Intern
- Health Connect Client 1.1.0; Datenschutz-Erklärung für den Berechtigungs-Dialog.

## [1.7] – 2026-12-03
### Neu
- Neues Muskel-Männchen (vorne + hinten) mit echten Muskelformen. Auf den Plan-Karten wird es nach Belastung eingefärbt: je mehr Sätze ein Muskel bekommt, desto kräftiger; Hilfsmuskeln zählen halb.
- Übungsbilder: Standard ist jetzt das Muskel-Männchen. Option „Fotos statt Muskel-Männchen“ in den Optionen. Bei Infos und Anleitung bleiben die Fotos.
- Plan-Generator: „Muskeln selbst wählen“ – am Männchen antippen (1× wenig, 2× mittel, 3× viel, 4× aus), mit zwei Fingern zoomen. Die Auswahl bleibt beim Neu-Mischen erhalten.
- Plan-Generator: sinnvolle Reihenfolge – Grundübungen zuerst, am selben Gerät bleiben (Kabelzug → Kabelzug); beim Ganzkörper-Training Ober- und Unterkörper im Wechsel.
- Knopf „Gerät“ im Übungs-Screen: Min./Max. kg, Schrittweite (auch als Studio-Standard) und optional Stufen. Alle Gewichtsvorschläge halten sich daran.
- Jede Übung hat ihren eigenen Pausentimer; mehrere laufen gleichzeitig, jeder mit eigenem Ton.
- Hochziehbare Leiste unten im Training: „Training pausieren“ und „Training beenden“, ohne erst zur Übersicht zu scrollen.
- Favoriten im Aktionsmenü (Training und Plan) und als Stern-Chip im Übungs-Screen.
- Sind alle Sätze einer Übung abgehakt, wischt die App automatisch zur nächsten offenen Übung.

### Geändert
- Satz-Tabelle: „×“ zwischen Wdh. und Gewicht, Spalte heißt „RIR“. Einheit per Tipp auf den Spaltenkopf umschalten (kg ⇄ lbs ⇄ Stufe), die Werte werden sofort umgerechnet. Die lbs/kg-Zeile hat eine feste Höhe – nichts verrutscht mehr.
- Abhaken nur, wenn Wdh., Gewicht und RIR eingetragen sind (sonst wackelt die Zeile, das fehlende Feld wird rot). Mit „RIR beim Abhaken abfragen“ ist die Spalte ausgeblendet und die Abfrage kommt beim Haken.
- Abgehakte Sätze sind gesperrt und grau, offene farbig; Haken lassen sich nur von unten nach oben lösen.
- Kein Wisch-Löschen mehr in der Satz-Tabelle – Wischen wechselt dort nur die Übung. In der Trainingsübersicht bleibt nach links wischen = entfernen mit „Rückgängig“.
- „+“/„−“ bei den Sätzen: die Liste rollt mit, die Knöpfe bleiben unter dem Finger.
- Übung tauschen/hinzufügen: der Kopf klappt beim Scrollen zu einer schmalen Leiste zusammen.

### Behoben
- Beim Umschalten kg ⇄ lbs wurde die Zahl im gerade bearbeiteten Feld nicht umgerechnet.
- „= 0 kg“ erschien bei Sätzen ohne Gewicht.
- Pausieren-Dialog: Knöpfe lagen übereinander („Trotzdem beenden“ / „Weiter trainieren“).
- Abgeschnittene Beschriftungen („Reserve“, „Mehr“) in Tabellenkopf, Filtern und Reitern.
- Build ohne Keystore-Secret brach ab; Signatur braucht jetzt nur noch das Secret `KEYSTORE_B64`.

### Intern
- Datenbank-Schema 3 (Gerätebereich und Schrittweite je Übung), Migration von 1.6 automatisch.

## [1.6] – 2026-12-02
Erste veröffentlichte Version. Enthält alles aus den geplanten Etappen 1.0 bis 1.6.

### Neu
- Ersteinrichtung: Sprache, Speicherort (GitHub-Datenbank oder nur Handy), Übungsbilder laden, erstes Studio, Darstellung, Erlaubnisse.
- Studios: anlegen, umbenennen, kopieren, löschen; Ausrüstung und Gewichtsschritte je Studio; Trainings pro Woche einstellbar.
- Trainingspläne als wischbare Karten mit Muskelkarte, geschätzter Dauer und Satzanzahl; Übungen hinzufügen, tauschen, sortieren (lange drücken), entfernen (nach links wischen, mit Rückgängig), Aktionsmenü (nach rechts wischen).
- Pläne kopieren – auch in ein anderes Studio (Gerätestufen werden dabei in kg umgerechnet); Ziel je Plan (Kraft, Muskelaufbau, Ausdauer).
- Trainingswoche: Haken je erledigtem Training, „Trainingswoche beenden“ mit Wochenstatistik (darf auch länger als 7 Tage dauern), danach „Plan anpassen“ mit Empfehlungen.
- Training: Übersicht und Übungs-Screen mit Satz-Tabelle (Wdh., kg / lbs / Gerätestufe, Reserve 0–4+, Haken), −/+ für Sätze, Aufwärmsätze, Gewichtshinweis (z. B. „inkl. Stange“), Komma oder Punkt bei Eingaben.
- Änderungen im Training landen automatisch im Plan.
- Testsätze bei neuen Übungen; danach Gewichtsvorschläge aus den letzten Trainings mit Reserve und Doppel-Progression (abschaltbar); Hinweis bei Stagnation.
- Gerätestufen je Studio und Übung (Tabelle oder linear) mit Umrechnung in kg.
- Pausentimer oben rechts, auch bei gesperrtem Handy: Benachrichtigung mit „+15 s“ und „Überspringen“, Ton 10 s vorher, Ton + Vibration am Ende.
- Training pausieren und später fortsetzen; beenden mit Zusammenfassung: Rekorde, bewegtes Gewicht, Dauer, Streak (Kalenderwoche Mo–So).
- Wiedereinstieg nach längerer Pause: Gewichte für einige Trainings automatisch reduziert und gekennzeichnet; zählt standardmäßig nicht in Statistik und Rekorde.
- Fortschritt: Diagramme je Übung (Gewicht, geschätztes Maximum, Volumen, Wiederholungen über Datum), Wochenübersicht, Historie mit Bearbeiten und Löschen, Körpergewicht mit Zielgewicht.
- Plan-Generator (Push, Pull, Beine, Ganzkörper, Ober-/Unterkörper; Dauer; optional Ziel), der die tatsächliche Trainingsdauer dazulernt.
- Vorschlagskarten auf dem Start-Reiter (Streak, vernachlässigte Muskeln, Stagnation) und Erinnerungen per Benachrichtigung – auch bei geschlossener App.
- Übungsdatenbank mit 876 Übungen: deutsche Namen und **deutsche Anleitungen für alle Übungen**, Suche, Filter (Muskel, Ausrüstung, Favoriten …), Infos mit Muskelkarte; eigene Übungen mit Foto und Vergleichsübung.
- Notizen je Studio, Übung und Plan.
- GitHub-Datenbank: automatische Synchronisierung mit einem privaten Repository (ein Training = eine Datei), Sync-Punkt im Start-Reiter, „Jetzt synchronisieren“, optional nur über WLAN.
- Lokale Sicherungen: automatisch, die letzten 5 bleiben; wiederherstellen, exportieren, importieren.
- Optionen: Sprache, Hell/Dunkel/System, Fitness-Hintergründe, alle Komfortfunktionen schaltbar, Lautstärken, Updates, Changelog, Version.
- Updates direkt aus GitHub: Pop-up „Installieren / Später“, Download und Installation aus der App, Benachrichtigung nach dem Update.

### Intern
- Kotlin + Jetpack Compose, Room (Schema 2), DataStore, WorkManager, OkHttp; Build und Release über GitHub Actions.
- Deutsche Anleitungen: Satz-Übersetzungen in `exercisedb/translation/`, zusammengebaut mit `tools/assemble_instructions_de.py`.
