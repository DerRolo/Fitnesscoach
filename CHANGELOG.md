# Changelog

Format: neueste Version oben. Versionen: 1.0, 1.1, … 1.9, 2.0, …
Jede Version: Abschnitt „Neu“, „Geändert“, „Behoben“, optional „Intern“.

## [1.0] – 2026-12-02
### Neu
- Ersteinrichtung: Sprache, Speicherort (GitHub-Datenbank oder nur Handy), Übungsbilder laden, erstes Studio, Darstellung, Erlaubnisse.
- Studios: anlegen, umbenennen, kopieren, löschen; Trainings pro Woche einstellbar.
- Trainingspläne als wischbare Karten mit Muskelkarte, geschätzter Dauer und Satzanzahl; Übungen hinzufügen, tauschen, sortieren (lange drücken), entfernen (nach links wischen, mit Rückgängig).
- Trainingswoche: Haken je erledigtem Training, „Trainingswoche beenden“ mit Wochen-Zusammenfassung.
- Training: Übersicht aller Übungen und Übungs-Screen mit Satz-Tabelle (Wdh., kg/lbs, Reserve, Haken), −/+ für Sätze, Aufwärmsätze, Notizen, Historie.
- Testsätze bei neuen Übungen; danach Gewichtsvorschläge aus den letzten Trainings (abschaltbar).
- Pausentimer oben rechts, auch bei gesperrtem Handy: Benachrichtigung, Ton 10 s vorher, Ton + Vibration am Ende.
- Training pausieren und später fortsetzen; Training beenden mit Zusammenfassung, Rekorden und Streak.
- Übungsdatenbank mit 876 Übungen (deutsche Namen), Suche, Filter nach Muskel und Ausrüstung, Infos mit Ausführung und Muskulatur; eigene Übungen.
- Optionen: Sprache, Hell/Dunkel/System, alle Komfortfunktionen schaltbar, Lautstärken, GitHub-Datenbank verbinden, Updates, Changelog, Version.
- Updates direkt aus GitHub: Pop-up „Installieren / Später“.

### Intern
- Kotlin + Jetpack Compose, Room, DataStore, WorkManager; Build und Release über GitHub Actions.
