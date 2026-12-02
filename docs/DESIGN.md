# DESIGN.md – Visuelle Richtung

Grundlage: Screenshots einer Vorbild-App (nicht im Repo, da fremde Grafiken – bei Bedarf dem Chat anhängen).
Übernommen wird **Aufbau und Bedienlogik**, **keine** Grafiken, Icons, Texte oder Bilder der Vorbild-App.

---

## 1. Look

- **Dunkles Theme als Leitbild:** Hintergrund fast schwarz (`#0B0B0B`), Karten dunkelgrau (`#1E1E1E`), Felder etwas heller (`#2C2C2C`), Ecken stark gerundet (Karten 24 dp, Felder/Knöpfe 16 dp, Haupt-Knopf Pillenform).
- **Eine Akzentfarbe** (Türkis/Cyan, Vorschlag `#5FD0DC`) für Haupt-Knopf, aktive Reiter, Links, Muskel-Hervorhebung, Schalter.
- **Grün** (`#1DB954`-artig) nur für positive Status („Nächstes Training“, RIR-Kreise, Rekord), **Rot/Rosa** nur für Entfernen/Löschen.
- Typo: Plan-/Übungsnamen groß und fett, Untertitel (Ausrüstung) grau, Zahlen groß.
- Helles Theme = gleiche Struktur, invertierte Flächen. Alle Farben als Tokens.

## 2. Wiederkehrende Bausteine

| Baustein | Aussehen | Wo |
|---|---|---|
| **Übungszeile** | Quadratisches Bild (abgerundet) mit kleinem **Muskel-Symbol** unten rechts überlagert · Name (fett, bis 2 Zeilen) · Ausrüstung (grau) · optional rechts Zahl (wie oft gemacht) oder „⋯“ | überall, wo Übungen gelistet sind |
| **Info-Kachel** | Icon links + großer Wert („85 min.“, „23 Sätze“) | Plan-Karte, Zusammenfassung |
| **Muskelkarte** | Körper vorne + hinten, Zielmuskeln hell-akzent, Hilfsmuskeln gedämpft-akzent | Plan-Karte, Übungsinfo, eigene Übung (antippbar zum Auswählen) |
| **Chip-Leiste** | horizontal scrollbare Pillen mit Icon + Text | Aktionen auf dem Übungs-Screen |
| **Status-Chip** | kleine Pille oben in Karten („Nächstes Training“ grün, „Abgeschlossen“ akzent, „Zukünftig“ grau) + Unterzeile „Wiedereinstieg“ in Akzentfarbe | Plan-Karte |
| **Haupt-Knopf** | Pille, volle Breite, Akzentfarbe, dunkle Schrift, schwebt über dem Inhalt | „Training starten“, „Anwenden“, „Speichern“ |
| **Segment-Reiter** | 2–3 Segmente in einer grauen Pille | Übungsinfo (Info/Ausführung/Muskulatur), Tauschen (Ähnliche/Alle) |
| **Bild-Filter-Raster** | große Kacheln mit Gerätebild + Name, Mehrfachauswahl, unten „Entfernen“/„Anwenden“ | Ausrüstungs-Filter |
| **Einstellungs-Zeile** | Titel, darunter grauer Erklärsatz, rechts Schalter; Lautstärke als Schieberegler mit % | Optionen |

## 3. Muskelkarte (eigene Grafik)
- Eigene Vektorgrafik (SVG → Compose ImageVector), vorne + hinten, **eine Fläche pro Muskelgruppe** der Übungsdatenbank:
  Bauch, Abduktoren, Adduktoren, Bizeps, Waden, Brust, Unterarme, Gesäß, Beinbeuger, Latissimus, unterer Rücken, mittlerer Rücken, Nacken, Quadrizeps, Schultern, Trapez, Trizeps.
- Einfärbung per Code (Ziel/Hilfe/aus). Kleine Muskel-Symbole für Übungszeilen werden aus derselben Grafik erzeugt (Ausschnitt).

## 4. Bewegung
- Plan-Karten: horizontaler Pager, Nachbarkarten schauen am Rand hervor.
- Übungs-Screen: horizontal wischen = nächste/vorige Übung; oben Miniaturleiste aller Übungen, aktive umrandet.
- Erledigte Übung: Bild wird akzentfarben überblendet mit großem Haken.
