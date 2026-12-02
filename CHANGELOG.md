# Changelog

Format: neueste Version oben. Versionen: 1.0, 1.1, … 1.9, 2.0, …
Jede Version: Abschnitt „Neu“, „Geändert“, „Behoben“, optional „Intern“.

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
