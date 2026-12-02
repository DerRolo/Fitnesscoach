# SETUP – Fitnesscoach bauen und installieren

Einmalige Einrichtung, danach läuft alles über GitHub.

## 1. App-Repo (öffentlich)
1. Auf GitHub ein **öffentliches** Repository anlegen (Name frei, z. B. `fitnesscoach`).
2. Den Inhalt dieses ZIPs hochladen (alle Dateien und Ordner, auch `.github/`).
   - Am einfachsten: GitHub Desktop oder `git push`. Beim Hochladen über die Weboberfläche werden versteckte Ordner wie `.github` leicht vergessen.

## 2. Signatur-Schlüssel (einmalig, nie wieder ändern)
1. Repo → **Settings → Secrets and variables → Actions → New repository secret**, drei Secrets anlegen:
   - `KEYSTORE_PASSWORD` – ein langes Passwort (mind. 12 Zeichen)
   - `KEY_PASSWORD` – **dasselbe** Passwort wie `KEYSTORE_PASSWORD`
   - `KEY_ALIAS` – z. B. `fitnesscoach`
2. Repo → **Actions → „Keystore erstellen“ → Run workflow**.
3. Nach dem Lauf unten im Lauf das Artefakt **keystore-b64** herunterladen, ZIP öffnen, Inhalt von `keystore.b64.txt` komplett kopieren.
4. Neues Secret `KEYSTORE_B64` mit diesem Inhalt anlegen.
5. Das Artefakt im Lauf löschen (Mülleimer-Symbol). Die Textdatei am besten zusätzlich sicher aufbewahren (Passwort-Manager) – ohne diesen Schlüssel lassen sich spätere Updates nicht über die alte App installieren.

## 3. Erster Build
- Repo → **Actions → „Build & Release“ → Run workflow** (oder einfach etwas auf `main` pushen).
- Ist der Build grün, gibt es unter **Releases** die Version **1.0** mit `fitnesscoach-1.0.apk`.
- Ist der Build rot: Log öffnen, den roten Schritt aufklappen und den Text an Claude schicken.

## 4. Installieren
- Auf dem Handy die APK aus dem Release herunterladen und öffnen („Unbekannte Apps installieren“ für den Browser bzw. Dateimanager erlauben).
- Ab jetzt kommen Updates per Pop-up in der App.

## 5. Daten-Repo (privat, optional)
1. Auf GitHub ein **privates** Repository anlegen (z. B. `fitnesscoach-daten`), leer lassen.
2. **Settings (Profil) → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token**
   - Repository access: **Only select repositories** → nur das Daten-Repo
   - Permissions → Repository permissions → **Contents: Read and write**
   - Ablaufdatum nach Wunsch (bei Ablauf neuen Token in der App eintragen)
3. In der App: Ersteinrichtung bzw. **Optionen → GitHub-Datenbank** → `besitzer/repo` und Token eintragen → „Verbindung testen“.
   - Danach synchronisiert die App automatisch: nach jeder Änderung (sobald Internet da ist), beim Start und alle 6 Stunden. Status: Punkt oben rechts im Start-Reiter (grün = aktuell, gelb = ausstehend, grau = nur lokal).
   - „Optionen → Jetzt synchronisieren“ stößt den Abgleich sofort an; „Nur über WLAN“ ist einstellbar.
   - Ein Training = eine Datei unter `sessions/JJJJ/`; ein Sync = ein Commit. Die App löscht im Repo nie Dateien.
   - Neues Handy: App installieren, bei der Einrichtung dasselbe Repo + Token eintragen → alle Daten kommen zurück.

## 6. Lokale Sicherungen
- Automatisch nach jedem beendeten Training und einmal täglich; die letzten **5** bleiben erhalten.
- **Optionen → Sicherungen**: Jetzt sichern, Wiederherstellen (der aktuelle Stand wird vorher selbst gesichert), Exportieren als Datei, Importieren.

## Neue Version veröffentlichen
1. `version.properties` erhöhen (aktuell 1.6 → 1.7 … 1.9 → 2.0).
2. In `CHANGELOG.md` einen Abschnitt `## [1.7] – JJJJ-MM-TT` ergänzen.
3. Push auf `main` → Release wird automatisch gebaut → die App zeigt das Update an.
