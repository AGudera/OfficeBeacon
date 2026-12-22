# OfficeBeacon

**Persönliche, BLE-basierte Anwesenheitserfassung und Feierabend-Erinnerung.**

OfficeBeacon ist ein kleiner Zeitgeber für das Büro – ohne Server, ohne Cloud-Zwang und ohne Tracking. Ein stationärer ESP32 sendet regelmäßig eine iBeacon-Kennung aus. Das eigene Smartphone erkennt diese Kennung und merkt sich lokal den ersten (*First Seen*) und letzten Empfang (*Last Seen*) eines Kalendertags.

*Hinweis: Dies ist eine persönliche Erinnerungshilfe für den Alltag, kein arbeitsrechtlicher Arbeitszeitnachweis und kein Ersatz für echte Pausenerfassung.*

## Wie es funktioniert

Ein einziger ESP32-Beacon sendet passiv per Bluetooth LE (One-to-many Broadcast) an alle Smartphones in Reichweite – ohne Kopplung und ohne zu wissen, wer empfängt. Die Zeitmessung und der Alarm laufen komplett lokal auf dem jeweiligen Smartphone.

* **Bruttozeit:** `Last Seen − First Seen` (umfasst auch kurze Abwesenheiten).
* **Nettozeit:** Ab einer einstellbaren Schwelle (Standard: 6:00 Std.) wird eine pauschale Pause abgezogen (Standard: 45 Min.).
* **Alarm:** Bei Erreichen der Warnschwelle (Standard: 9:30 Std. netto) gibt es eine lokale Benachrichtigung (und auf Android optional eine E-Mail).

| Uhrzeit | Brutto | Netto |
|---|---|---|
| 08:00 | 0:00 | 0:00 |
| 13:59 | 5:59 | 5:59 |
| 14:00 | 6:00 | 5:15 |
| 18:15 | 10:15 | 9:30 (Warnung) |

## Komponenten & Stand

| Komponente | Version | Status / Download |
|---|---|---|
| [Beacon (ESP32)](beacon/) | 0.1.0-heart | [Flash-Image](beacon/firmware/OfficeBeacon-heart.bin), auf M5Stack Atom Matrix erprobt |
| [Android](android/) | 0.1.3 (Build 4) | [Signierte APK](android/releases/OfficeBeacon-0.1.3.apk), Android 12+ |
| [Android Kotlin/Rust](android-kotlin/) | 0.1.4-dev (Build 5) | [ARM64-Test-APK](android-kotlin/releases/OfficeBeacon-0.1.4-dev.apk), noch kein Gerätetest |
| [iOS](ios/) | 0.1.0-dev | Experimenteller SwiftUI/CoreLocation-Prototyp; noch kein Build |

## Schnellstart

1. **Beacon einrichten:** M5Stack ATOM Matrix (ESP32-PICO-D4) per USB anschließen und [Firmware flashen](beacon/README.md).
2. **Android-App installieren:** [APK installieren](android/README.md), Bluetooth-, Standort- und Benachrichtigungsberechtigungen erteilen und Erfassung starten. Die Beacon-Kennung ist vorkonfiguriert.
3. **Testen:** Kurz Hintergrundempfang und Alarm prüfen. Dropbox-Sync und E-Mail sind optional.
4. **iOS:** Siehe [Projektstand](ios/README.md) (aktuell noch keine fertige IPA).

> **Wichtig vor einem App-Update (z. B. auf 0.1.4-dev):** Vorher immer die lokale CSV sichern, Dropbox synchronisieren und die Erfassung stoppen.

## Wichtige Stolpersteine im Alltag

* **Getrennte Dropbox-Ordner:** Wenn mehrere Leute den optionalen Dropbox-Export nutzen, braucht **jeder ein eigenes Dropbox-Konto oder einen eigenen App-Ordner**. Die App überschreibt Monatsdateien anhand des Datums – ein gemeinsamer Ordner führt zu Datenverlust.
* **Standortberechtigungen (Android):** Die App nutzt *kein* GPS, braucht für den bisherigen iBeacon-Scan aber trotzdem Standortrechte (auch im Hintergrund). Für 0.2.0 wird eine Lösung ohne Standortrechte über Androids *Companion Device Manager* geprüft.
* **Akkuoptimierung & Reichweite:** Betriebssystem-Energiesparmodi, Gebäudestruktur oder Bluetooth-Abbrüche können die Erfassung unterbrechen. Am besten OfficeBeacon von der Akkuoptimierung ausnehmen.
* **Datenschutz:** Keine Namen, keine Konten, keine Tracking-Server. Das iBeacon-Signal selbst ist allerdings unverschlüsselt und könnte theoretisch von anderen empfangen oder nachgebildet werden.

## Ausblick (0.2.0)

Für die nächste Version ist ein gemeinsamer Rust-Kern mit nativer Kotlin-App (Android) und SwiftUI-Anbindung (iOS) geplant. Geplante Erweiterungen: mehrere Arbeitsorte, NFC-Wechsel (Dienstreisen/Projekte), flexible PDF-/CSV-Exportprofile und optionale Batteriestands-Anzeige für batteriebetriebene Beacons.

Siehe auch: [Architektur](docs/architecture.md) · [Zielkonzept 0.2.0](docs/concept-0.2.0.md) · [Versionshistorie](CHANGELOG.md)

**Projektdokumentation:** [PDF (LaTeX, Revision 1.0)](docs/latex/OfficeBeacon.pdf) · [Quelltext und Build-Anleitung](docs/latex/README.md).
