# OfficeBeacon 0.2.0 – Zielarchitektur und Migrationsentscheidung

**Status: erste Implementierung 0.1.4-dev, Zielarchitektur noch nicht vollständig umgesetzt.** Rust-Core und Kotlin-App sind integriert; eine signierte ARM64-Migrations-APK Build 5 ist erstellt, der Gerätetest steht aus. Siehe [Core-Implementierung und Prüfstatus](../core/README.md). OfficeBeacon Android 0.1.3 (Build 4) bleibt der bisherige Java-Referenzstand. Der Wechsel ist Bestandteil des nächsten geplanten öffentlichen Funktionsreleases 0.2.0, kein bereits erfolgter Rewrite. Das Ziel ist eine belastbare Architektur und ein konsolidierter erster Funktionsumfang, keine Zusicherung einer endgültig abgeschlossenen Produktentwicklung.

## 1. Architekturentscheidung

Wir verlassen Java als Sprache des Android-Anwendungscodes. Der bereits erprobte ESP32 bleibt bewusst in C++: Er benötigt keine neue Laufzeit und keine Portierung, weil er nur die Ortsreferenz aussendet. Die plattformübergreifende Fachlogik wird in einem gemeinsamen Rust-Kern implementiert. Android erhält eine native Kotlin-App, iOS eine native Swift-/SwiftUI-App. Die Kotlin-/Swift-Bindings zum Rust-Kern sollen mittels [UniFFI](https://mozilla.github.io/uniffi-rs/latest/) generiert werden; Integration und Build werden zunächst als technischer Machbarkeitsnachweis geprüft.

| Baustein | Zieltechnologie | Verantwortung |
|---|---|---|
| Beacon | C++ / Arduino-ESP32 | BLE-Advertising und LED-Heartbeat |
| Gemeinsamer Core | Rust | Arbeitssessions, Zeitberechnung, Projektlogik, Warnentscheidungen, Korrekturen, Plausibilitätsregeln und Exportmodell |
| Lokaler Store | SQLite, gemeinsame Schema-/Migrationslogik (Rust) | Transaktionale Speicherung, Abfragen, Schemaversionen und Datenmigration |
| Android | Kotlin, native Android-APIs | UI, Berechtigungen, BLE, NFC, Foreground Service, Benachrichtigung, Audio, Dateiauswahl, Keystore und OS-Lebenszyklus |
| iOS | Swift, SwiftUI, native iOS-APIs | UI, CoreLocation, NFC, Audio, Schlüsselbund, Benachrichtigungen und OS-Lebenszyklus |
| Austausch | Rust-Auswertungsmodell; plattformnative PDF-/Datei-/Netzwerkadapter | Exportprofile, CSV, PDF-Berichte, optionaler Dropbox-Upload, E-Mail |
| Bindings | UniFFI (nach verifiziertem Integrationsprototyp) | Schmale, explizite und versionierbare FFI-Schnittstelle |

Begründung: Rust bietet einen speichersicheren Kern und eine gemeinsame Testbasis für beide Plattformen. Die anspruchsvolle fachliche Fehlervermeidung (Doppelzählung, Pausen, Zeitgrenzen, Korrekturen) ist durch geeignete Zustandsmodelle und Tests abzusichern; ein Sprachwechsel ersetzt dies nicht. Die Anwendung benötigt keinen zusätzlichen Server. Go wurde als Alternative betrachtet, bringt für diesen lokalen, plattformnahen Anwendungsfall aber keinen erkennbaren Vorteil, der den zusätzlichen Integrationsaufwand rechtfertigt. Kotlin Multiplatform bleibt eine betrachtete Alternative, sollte die Rust-Integration in der Praxis nicht tragfähig sein. Keine zusätzliche Neuimplementierung der funktionierenden Firmware.

## 2. Struktur und Abhängigkeiten

\`\`\`mermaid
flowchart TD
  B["ESP32 / C++<br/>BLE-Ortsreferenz"] -.-> A["Android / Kotlin<br/>BLE, NFC, UI, Audio, Lifecycle"]
  B -.-> I["iOS / Swift<br/>BLE, NFC, UI, Audio, Lifecycle"]
  A --> F["Versionierte Bindings<br/>UniFFI (geplant)"]
  I --> F
  F --> R["Gemeinsamer Rust-Core"]
  R --> S["Gemeinsames persistentes Datenmodell<br/>SQLite + Migration"]
  R --> P["Presence & Protection"]
  R --> J["Projects & Journal"]
  R --> E["Exchange<br/>Reportmodell, Profilmapping, CSV"]
  E -. "Datenmodell" .-> PDF["Native PDF-Renderer"]
  E -. "Freigegebene Dateien" .-> D["Persönlicher Dropbox- / Datei-Export"]
\`\`\`

Der Rust-Kern erhält normierte Ereignisse mit Quelle und Zeitinformation (BLE/NFC/manuell/OS). Er kennt keine Android-Activities, iOS-Views, Bluetooth-Scanner, Audioschnittstellen oder Berechtigungsdialoge. Er liefert fachliche Zustände, Warnentscheidungen, Exportmodelle und Fehlermeldungen an die Plattformadapter. UI und Hintergrunddienst verwenden denselben transaktionalen Zustand; sie dürfen nicht konkurrierende Zeitkonten pflegen. Die FFI-Schicht wird klein gehalten (Wertobjekte, dokumentierte Fehler, Lebensdauer- und Nebenläufigkeitsregeln; keine unbehandelten Panics über Sprachgrenzen). Kernberechnungen werden nicht noch einmal in Kotlin oder Swift implementiert.

### Vorgesehene Repository-Struktur

\`\`\`text
OfficeBeacon/
├── beacon/              # bestehende C++-Firmware
├── core/                # geplanter Rust-Crate (Fachlogik, Store, Exportmodell)
├── android/             # Kotlin-App, generierte Bindings und Plattformadapter
├── ios/                 # SwiftUI-App, generierte Bindings und Plattformadapter
├── tests/               # Plattformübergreifende Testfälle / Migration / Referenzdaten
└── docs/                # Konzept, Architektur und Releasehinweise
\`\`\`

Diese Verzeichnisstruktur ist eine Zielstruktur. Der aktuelle Java-Quellcode und der 0.1.3-Build bleiben bis zur verifizierten Migration im Repository als Referenz. Die vorhandenen Releases bleiben auffindbar.

### Gemeinsame fachliche Module

- **Presence:** Orts- und Arbeitsintervalle mit eindeutiger Zuordnung, ohne Doppelzählung.
- **Protection:** Pausen, Arbeitszeit-/Dienstreisewarnprofile, nachvollziehbare Alarmzustände.
- **Projects:** eigenständige Zeitintervalle, Projektwechsel und Korrekturen.
- **Journal:** Notiz- und Audio-Metadaten; Aufnahme/Wiedergabe verbleiben auf der Plattform, Transkription nachgelagert.
- **Exchange:** generische Berichte, Datenfeldzuordnung und Austauschformate; keinerlei automatische Datenübermittlung an Arbeitgeber.

Im Modul Exchange erstellt Rust das gemeinsame, plattformneutrale Berichtsmodell und die CSV-Dateien. Die nativen PDF-Renderer erzeugen daraus lesbare Berichte; alternative gemeinsame PDF-Bibliothek nur bei nachgewiesener Eignung. Reportberechnungen dürfen nicht durch den Renderer verändert werden. Datei- und Netzwerkzugriff sowie private Tokens bleiben kontrolliert über die Plattformadapter. Hintergrundbetrieb und NFC-Ereignisse richten sich nach den tatsächlichen Betriebssystemmöglichkeiten, nicht nach der Sprache des Kerns.

### Berechtigungsarchitektur und offenes Defizit

Die bisherige Android-Erfassung benötigt Standortberechtigungen, obwohl keine GPS-Koordinaten abgefragt werden. Least Privilege ist ein verbindliches Schutzziel. Der Plattformadapter soll eine standortberechtigungsfreie Präsenzquelle auf Basis des Companion Device Manager erproben, bevor gegebenenfalls eine kompatible BLE-Advertising-Erweiterung der Firmware betrachtet wird. Der Rust-Core bleibt unabhängig vom Betriebssystem und erhält normalisierte Präsenzereignisse mit Zeit und Quelle. Die Eignung, Zeitgenauigkeit und erforderlichen Rechte werden auf Zielgeräten verifiziert; keine unzutreffende `neverForLocation`-Deklaration und kein stiller Rückfall auf Standortrechte. Siehe [Berechtigungskonzept und Verifikation](permissions.md). Für iOS ist eine entsprechende plattformspezifische Prüfung erforderlich.

### Optionale Beacon-Zustandsdaten

BLE-Batterietelemetrie wird nur bei unterstützten, eindeutig zuordenbaren Datenformaten verarbeitet. Der Plattformadapter liefert normierte Messart, Wert, Quelle und Zeit an den Rust-Core; dieser hält Zustands- und Warninformationen pro Beacon unabhängig von Arbeitszeit-/Projektkonten. Anzeige und lokale Benachrichtigung erfolgen in Kotlin bzw. Swift. Zusätzliche BLE-Advertising-Daten haben gegenüber einer aktiven GATT-Verbindung Vorrang; keine Ausweitung des Standortberechtigungsumfangs. Bestehende Beacons ohne Telemetrie bleiben kompatibel. Siehe [Zustandsüberwachung und Abnahmekriterien](beacon-health.md).

### Embedded-Spin-off: generische iBeacon-Library

Das unveränderte iBeacon-Protokoll wird aus dem ATOM-Matrix-Hostcode in eine generische C++-Library für Arduino-ESP32 extrahiert. Die ATOM-Referenzfirmware und andere ESP32-Projekte nutzen dieselbe Funktion; Hardware-LEDs, WLAN- und Sensorlogik verbleiben im Host. Die Library hat eigene Versionsführung und eine kleine kontrollierte API, keine Smartphone- oder Rust-Abhängigkeit. BLE-Advertising-Ressourcen müssen mit dem jeweiligen Host koordiniert werden; WLAN/BLE-Koexistenz und Zielhardware werden praktisch verifiziert. Siehe [geplanter Spin-off](beacon-library.md), noch nicht umgesetzt.

## 3. Gemeinsames Datenmodell, Migration und Kompatibilität

- SQLite mit versioniertem Schema ist die geplante lokale Datenbasis. Arbeits- und Projektintervalle bleiben getrennt. Zeitinformationen, lokale Tageszuordnung, Quelle, Korrekturhistorie, Warnflags und optionale Projekt-/Notizbezüge werden explizit gespeichert.
- Migration aus 0.1.3: Import der bisherigen Android-SharedPreferences-Tagesdatensätze (First/Last Seen, historische Pausenparameter, Warn-/Mailflags), Konfiguration, Dropbox-Sync-Zustand und bestehende Keystore-gesicherte Zugangsdaten via nativen Android-Adapter. Credentials nicht in die exportierbare Datenbank kopieren.
- Historische First-Seen-/Last-Seen-Datensätze behalten ihre ursprüngliche Bedeutung; neue Session- oder Ortsinformationen werden nicht nachträglich erfunden. Historische Berechnungen bleiben reproduzierbar.
- Migration transaktional, wiederholbar und mit Integritätsprüfung. Bei einem Fehler bleiben Altdaten erhalten; kein stiller Reset, keine unbemerkte Duplizierung. Vor Freigabe mit Testdaten aus der alten Version prüfen. Bestehende Roh-CSV bleibt kompatibel bzw. Änderung wird dokumentiert.
- Paketname und bestehender Android-Update-Signaturschlüssel bleiben erhalten. Neuer Buildcode überschreitet den Vorgänger und die Paketversion wird automatisiert angezeigt. APK 0.1.3 nicht deinstallieren. Neue Version erst herausgeben, wenn ein in-place Update auf einem Gerät getestet ist.
- iOS ist eine eigene App mit eigener Signierung und eigenen Systemrestriktionen; Daten- bzw. Einstellungenübernahme von Android ist nicht Teil dieses Releases. Plattformparität ist Ziel, keine ungetestete Zusicherung.

## 4. Entwicklungs- und Verifikationskonzept

1. **Machbarkeitsnachweis zuerst:** Rust-Crate mit kleinen Referenzberechnungen, nachvollziehbarem Build, generierten Kotlin-/Swift-Bindings und je einem Aufruf vom Host. Test des Android-Builds, Xcode-Test separat auf macOS. Toolchain-Kompatibilität für die notwendigen Architekturen sicherstellen.
2. **Migration:** bestehende 0.1.3-Rechenregeln als Referenzfälle, Persistenz und sichere Übernahme bestehender Daten verifizieren. Native Kotlin-Oberfläche und Hintergrundservice mit denselben Grundfunktionen wie 0.1.3 herstellen.
3. **Funktionale Erweiterungen:** Mehrfachbeacons und Orte, Session- und NFC-Erfassung, Warnprofile, Projekte, Journal, Exchange. Integration in gemeinsames Modell, keine isolierten Prototypen mit wiederum eigener Zeitrechnung.
4. **Prüfung:** Rust-Unit- und Integrationstests, Zeitzonen/Tageswechsel, Pausen, Korrekturen, Duplikate, Überlappungen, CSV-Escaping und Exportfilter. Plattformtests für Hintergrundbetrieb, Berechtigungen, BLE, NFC, Audio, Alarm, PDF, Dropbox und Update-Migration.
5. **Konfiguration und Release:** Cargo-Lockdatei/Toolchain, Gradle/Kotlin-Abhängigkeiten und Xcode-Buildparameter versionieren. Build- und Testanleitung je Plattform, Quellcode, signierte Android-APK, bestehende ESP32-BIN und Prüfsummen. Kein privater Signaturschlüssel in Git. iOS-Artefakt nur bei tatsächlichem Xcode-Build, Signierung und erfolgreichem Gerätetest.

Rust-CPU-Performance ist kein eigenständiges Freigabekriterium: Die kritischen Größen sind zuverlässige Erfassung und Datenintegrität, lesbare Berichte, Migration und verhältnismäßiger Akkuverbrauch. Kryptografische Absicherung von Zeitbuchungen ist bewusst nicht vorgesehen.

## 5. Releaseentscheidung und Grenzen

**0.2.0 ist der nächste geplante öffentliche Android-Funktionsrelease.** Die Zwischenstände 0.1.4–0.1.8 sind Entwicklungs- und Integrationsmeilensteine, nicht zugesagte öffentliche APK-Releases. Ein notwendiger Fehlerfix für 0.1.3 kann davon getrennt erfolgen. Die Migration weg von Java ist Voraussetzung für 0.2.0; Exchange mit frei konfigurierbarem CSV und PDF-Bericht gehört zum Zielumfang dieses Releases. Die detaillierte Roadmap und Akzeptanzkriterien sind im [Zielkonzept](concept-0.2.0.md) festgelegt.

iOS kann wegen Plattform-/Build- und Signierungsabhängigkeiten separat freigegeben werden. Automatische Transkription, konkrete proprietäre Importadapter, XLSX/JSON/XML als zusätzliche Nutzerformate und weitere Funktionen werden erst nach fachlichem Bedarf priorisiert. Eine Entwurfsentscheidung wird nur als implementiert bezeichnet, sobald Build und Prüfung tatsächlich erfolgt sind.
