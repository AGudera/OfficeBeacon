# Architektur und Datenmodell

Dieses Dokument beschreibt den vorhandenen Teststand Android 0.1.3. Für die geplanten modularen Erweiterungen siehe [Zielkonzept 0.2.0](concept-0.2.0.md) und [Zielarchitektur / Rust-Kotlin-Swift-Migration](target-architecture.md).

## Verantwortlichkeiten

| Element | Verantwortung | Keine Verantwortung |
|---|---|---|
| ESP32 | Werbepaket, Heartbeat | Zeit, Identität, Cloud, Datenspeicherung |
| Bluetooth-Service | Empfangsfilter und letzter Empfang | Raumgrenze oder tatsächliche Arbeitsleistung |
| Store | Tageszustand, Pausen-/Warnlogik | Manipulationssicherer Arbeitszeitnachweis |
| Android-UI | Konfiguration, Übersicht, Korrektur | Dauerhafte Erfassung ohne Dienst |
| Cloud | Optionaler CSV-Upload und SMTP | Zentrale Projektserver |

## Skalierung auf mehrere Mitarbeitende

Der ESP32 ist ein nicht verbindungsfähiger BLE-Broadcaster, die Smartphones sind unabhängige Scanner. Ein gesendetes Werbepaket kann von mehreren Geräten in Reichweite empfangen werden. Der Beacon verwaltet weder Sitzungen noch Teilnehmerlisten und benötigt keine zusätzliche Firmware-Instanz pro Mitarbeitendem. Die lokalen Zeitstempel entstehen auf dem jeweiligen Smartphone; eine gemeinsame Uhr oder Datenbank gibt es nicht. Eine belastbare Obergrenze für den praktischen Betrieb wurde nicht getestet. Für getrennte persönliche Exporte werden unterschiedliche Dropbox-Konten oder App-Ordner benötigt.

## Sequenz

```mermaid
sequenceDiagram
    participant B as Beacon
    participant A as Android Service
    participant S as Lokaler Store
    participant N as Benachrichtigung
    participant D as Dropbox
    loop Sichtbare BLE-Pakete
      B-->>A: UUID / Major / Minor
      A->>S: Zeitstempel bei gültigem Empfang
      S-->>A: Tageszustand und Warnentscheidung
    end
    opt Einmalige Warnschwelle erreicht
      A->>N: Ton und Nachricht
    end
    opt Internet und Dropbox konfiguriert
      A->>D: Geänderte Monats-CSV überschreiben
    end
```

Android verwendet einen BLE-gefilterten Foreground Service. Letzter Empfang wird etwa alle fünf Sekunden persistiert; nach ungefähr zwei Minuten ohne Empfang erfolgt die Anzeige außerhalb der Reichweite. Der letzte Zeitstempel läuft nicht weiter. Bei Neustart wird der aktivierte Dienst nach Möglichkeit erneut begonnen. Keine Garantie für lückenlose Messung.

## Tagesdaten (Android)

Lokaler Schlüssel: Kalendertag in lokaler Zeitzone. Werte: first, last (Unix-Millisekunden), pause, pauseAfter, limit (Minuten), alarm, mail. Bei Altständen ohne pauseAfter gilt 360. Alarm und Mail werden separat gespeichert, um Mehrfachmeldungen möglichst zu vermeiden. Manuelle Korrekturen verändern die Zeitstempel, löschen aber keine bereits ausgelösten Warnflags.

CSV: Semikolon, UTF-8, eine Zeile pro Datum. Beispiel:

```csv
Datum;FirstSeen;LastSeen;Anwesenheit_min;Pause_min;Netto_min;Alarm;Mail
2026-01-15;08:00:00;18:15:00;615;45;570;1;1
```

Die lokale Zeitrechnung ist eine Heuristik. Tageswechsel, Zeitzonenwechsel, Ausfälle, Umgebungs-RSSI und Uhrzeitänderung sind Grenzen des Modells. Bei mehreren identischen Beacons kann die App sie nicht unterscheiden. Bei einem individuellen UUID-Wechsel muss derzeit auch der jeweilige App-Filter im Quellcode angepasst und die App neu gebaut werden.

## Datenfluss nach außen

Dropbox: Nutzer erstellt eigene App mit App-Folder-Zugriff und files.content.write; OAuth 2 PKCE mit Refresh-Token. Monatsdateien werden aus lokalen Tagesdatensätzen neu generiert, nach Datum sortiert und in `YYYY/OfficeBeacon_YYYY-MM.csv` gespeichert. SHA-256 pro Monat entscheidet, ob ein Upload notwendig ist. Bei manueller Korrektur oder Verlassen des Büros (nach rund zwei Minuten ohne Empfang) wird ein neuer Abgleich versucht. Alte Tagesdateien werden nicht gelöscht. Dropbox ist ein Exportziel, keine Datenbank oder Quelle für eine Mehrgeräte-Synchronisation. Gmail: optionaler direkter TLS-SMTP-Versand, Einrichtung über App-Passwort. Sensible lokale Credentials sind mittels Android Keystore verschlüsselt, nicht Bestandteil des Builds.
