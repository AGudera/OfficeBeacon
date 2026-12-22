# Versionshistorie

## Entwicklung 0.1.4-dev (Build 5, ARM64-Test-APK)

- Erster gemeinsamer Rust-Core mit 0.1.3-kompatibler Tagesberechnung, Monats-CSV und SQLite-Legacy-Migration.
- Transaktionale Beobachtung, Alarm-/Mailstatus und nachvollziehbare Korrekturhistorie; Intervallvereinigung als Grundlage weiterer Session-Erfassung.
- UniFFI-Kotlin-/Swift-Bindings und Kotlin-Migrations-/Zeitadapter.
- 19 Rust-Prüfungen; zuvor sechs Kotlin/UniFFI-Host-Prüfgruppen. Kotlin-UI, BLE-Dienst, BootReceiver, Dropbox- und SMTP-Adapter mit Rust-SQLite integriert. Version im Dashboard.
- Signierte ARM64-APK, gleicher Paketname und Signatur; Gerätetest und Update-Migration noch ausstehend. Keine iOS-IPA.
- Bestehendes Android-Release 0.1.3 und vorhandene Firmware unverändert.

## Android 0.1.3 (versionCode 4)
- Dropbox: kumulierte Monatsdatei je Kalenderjahr, eine Zeile pro Tag, chronologisch sortiert.
- Bestehende lokal gespeicherte Tage werden bei der nächsten Synchronisation in Monatsdateien übernommen; alte Dropbox-Tagesdateien bleiben erhalten.
- Sync bei Zeitkorrekturen, Einstellungen, manuellem Stopp und nach zwei Minuten ohne Beacon-Empfang; zusätzlich periodisch bei laufender Erfassung.
- Manuelle Synchronisation lädt bei Bedarf alle Monate erneut hoch. Uploads aus UI und Dienst werden serialisiert.
- Gleiches App-Paket und Signatur; bestehende Einstellungen und Zeitdaten bleiben beim Update erhalten.
- Keine Wiederherstellung aus Dropbox und keine Mehrgeräte-Zusammenführung.

## Android 0.1.2 (versionCode 3) – öffentliche Projektvorbereitung
- Manuelle Zeitkorrekturen: flexible Eingabe, bestätigte Speicherung und unmittelbare Aktualisierung der Tages- und Summenanzeige.
- Persönliche Standard-E-Mail-Adressen entfernt; neue Installationen verlangen eigene Einstellungen.
- Private Signaturschlüssel ausschließlich außerhalb des Repositorys.
- Dokumentation und Projektstruktur für Firmware, Android und iOS.
- Signierte Android-APK mit unverändertem Paketnamen für Updates der bisherigen Testinstallation.

## Android 0.1.1 (versionCode 2)
- Konfigurierbare Pausenschwelle (360 Minuten), erst dann pauschaler Abzug (45 Minuten).
- Brutto-/Nettoanzeige und tatsächlich angewendeter CSV-Pausenabzug.
- Korrekte Warnfrist und Kompatibilität mit bestehenden Tagesdatensätzen.

## Android 0.1.0 (versionCode 1)
- BLE-Filter, First Seen/Last Seen, lokale Tagesdaten, Alarm, CSV, Dropbox, Gmail.
- Hintergrunddienst sowie Wochen-/Monatsübersicht.

## Beacon 0.1.0-heart
- 500-ms-iBeacon-Advertising, Local Name in Scan Response, pulsierendes grünes Herz.
- Originaler erprobter Firmware-Build; Versionsbezeichnung nachträglich zugeordnet.

## iOS 0.1.0-dev
- Experimenteller Prototyp; keine kompilierte oder freigegebene iOS-App.
