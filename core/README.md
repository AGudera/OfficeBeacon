# OfficeBeacon Core – Entwicklungsmeilenstein 0.1.4

**Android-Migrationskandidat vorhanden, noch kein stabiler Funktionsrelease.** Dies ist der erste Implementierungsschritt der [Zielarchitektur](../docs/target-architecture.md). Die offizielle APK bleibt 0.1.3. Die separate [Kotlin-App](../android-kotlin/) verwendet den neuen Store; die Java-Referenz bleibt unverändert.

## Realisierter Funktionsumfang

- Legacy-Berechnung First/Last Seen, konfigurierbarer Pausenabzug und einmalige Netto-Warnentscheidung entsprechend 0.1.3.
- SQLite-Schema v1 für historische Tagesdaten, transaktionaler Legacy-Import mit Marker, Speicherung von Beobachtungen, Alarm-/Mailflags, Korrekturhistorie.
- Monatlicher CSV-Export mit deterministischer Reihenfolge, Jahr-/Monatswechsel und Prüfung konfliktierender Tagesdatensätze.
- Intervallvereinigung als Baustein für künftiges Mehrfachbeacon-/Session-Modell, keine doppelte Dauer überlappender Intervalle.
- UniFFI-Bindings für Kotlin und Swift werden aus genau demselben Rust-Kern generiert.
- Native Kotlin-Migrationsadapter und fachlich dünne Zeit-/Zeitzonenadapter ([Quellcode](../android/migration-kotlin/)) mit Host-Smoke-Test. Der Android-SharedPreferences-Adapter ist gegen Android SDK 35 kompiliert, wurde noch nicht auf einem Gerät ausgeführt.

## Reproduzieren

Rust 1.85.1, Cargo.lock, SQLite (bundled) und UniFFI 0.29.4. Linux oder macOS mit C-Build-Toolchain. Aus diesem Verzeichnis:

```sh
cargo test --locked --all-targets
./build-bindings.sh
```

Der zweite Befehl erzeugt die Kotlin- und Swift-Schnittstellen unter `target/generated/` sowie die native Bibliothek für den **Build-Host**. Diese Linux- bzw. macOS-Bibliothek ist nicht für ein Android-Smartphone oder iPhone installierbar. Android-ARM64-Build und Kotlin-Packaging: siehe [Android-Kotlin-App](../android-kotlin/). Generierte Bindings und Build-Caches werden nicht eingecheckt.

Für den Host-Smoke-Test siehe [Kotlin-Migration](../android/migration-kotlin/README.md). Prüfergebnisse: [Rust-Tests](verification/core-tests.txt), [Kotlin-Host](verification/kotlin-host.txt).

## Status der Freigabe

| Prüfung | Stand |
|---|---|
| Rust: Rechenregeln, Monats-CSV, Intervalle, SQLite-Import/Korrektur | 19 Tests erfolgreich |
| UniFFI: Kotlin-/Swift-Codegenerierung | Erfolgreich |
| Kotlin/JVM: tatsächliche FFI-Aufrufe, JSON-Legacy-Import, SQLite, Korrektur und lokale Zeitadapter | 6 Host-Prüfgruppen erfolgreich |
| Android-Adapter gegen SDK 35 kompiliert | Erfolgreich (Kotlin-Kompilierung, kein Gerätetest) |
| Android-Zielbibliothek (ARM64), Kotlin-UI, BLE-Foreground-Service, APK | Kompiliert; Gerätetest ausstehend |
| NFC und weitere Plattformintegration | Ausstehend |
| Android-Update auf vorhandene Nutzerinstallation und Migration von Credentials/Settings | Ausstehend |
| Swift/iOS-Build, Plattformintegration, Signierung und Gerätetest | Ausstehend |
| Erweiterte Projekte, Journal, Exchange-PDF und komplette Session-Erfassung | Ausstehend |

Die Tests der Migration prüfen bisher synthetische Altbestände im Host-Test; Nutzerdateien und Zugangsdaten wurden nicht verändert. Die Legacy-Zeitregeln sind Schätzungen persönlicher Anwesenheit, nicht tatsächliche Arbeitszeit. Ein erfasster Warnstatus ist kein Nachweis, dass eine Betriebssystem-Benachrichtigung zugestellt wurde.

## Sicherheit und Grenzen

Die neue SQLite-Struktur enthält keine privaten Zugangsdaten. Die Android-Adapter lesen im aktuellen Prototyp ausschließlich die historischen `day:`-Datensätze. Die Migration muss vor dem Umschalten des alten Java-Schreibers stattfinden; der alte Speicher bleibt unangetastet. Uhrzeit- und Zeitzoneninterpretation erfolgt im Plattformadapter. Für historische Datensätze fehlt in 0.1.3 eine gespeicherte Zeitzone; ihre ursprünglichen epoch-Millisekunden und Datumsschlüssel bleiben unverändert. Eine eindeutige Rekonstruktion historischer Zeitzonen ist nicht stets möglich. Zweideutige lokale Zeitkorrekturen (Umstellung Sommer-/Winterzeit) werden zunächst abgelehnt.

Keine kryptografische Arbeitszeitbeweiskette. Die Korrekturhistorie ist veränderbare, nachvollziehbare Dokumentation. Keine privaten Schlüssel, Sample-Nutzerdaten oder lokalen Toolchain-Pfade im Repository.
