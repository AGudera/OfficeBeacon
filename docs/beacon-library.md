# Wiederverwendbare ESP32-iBeacon-Library (Spin-off)

**Status: Architekturidee, noch nicht implementiert oder als eigenständige Library veröffentlicht.** Die vorhandene ATOM-Matrix-Firmware bleibt bis zur verifizierten Extraktion unverändert.

## Ziel

Die Beacon-Funktion soll sich in bereits laufende ESP32-Projekte integrieren lassen, beispielsweise Bilderrahmen, Wetterstationen, Raumluftsensoren, Uhren oder andere stationäre Geräte. Deren Hauptanwendung bleibt unverändert; zusätzlich wird eine konfigurierbare iBeacon-Ortsreferenz ausgesendet. Dadurch ist nicht zwingend separate Beacon-Hardware erforderlich.

Die Library ist ein eigenständiges, hardwareunabhängiges C++-Teilprojekt für Arduino-ESP32. Sie soll aus dem vorhandenen Beacon-Code extrahiert und perspektivisch als eigenes, unabhängig versioniertes Repository (Arbeitstitel **OfficeBeacon-ESP32-Library**) geführt werden. Dies ist ein Spin-off der Embedded-Komponente, kein vollständiger Fork des Android-/iOS-Projekts. Die ATOM-Matrix-Referenzfirmware wird nach Verifikation selbst Nutzer dieser Library.

## Schnittstelle und Verantwortung

- Konfigurierbare UUID, Major/Minor, lokaler Name, Advertising-Intervall, gemessener RSSI-Referenzwert und optional Sendeleistung (nicht mit Measured Power verwechseln).
- Explizites Starten, Stoppen, Status und Fehlerbehandlung. Kein blockierender eigener Hauptloop; kein Neustart, keine autonomen WLAN-Verbindungen, LED-Ansteuerung oder Pinbelegung.
- BLE-Initialisierung und Zugriff auf Advertising-Ressourcen mit der Host-Anwendung abstimmen; keine globale Deinitialisierung oder Veränderung fremder BLE-Dienste durch die Library. Ein vorhandener Advertiser kann je nach Stack/Hardware eine Integration statt eines separaten parallelen Advertising-Sets erfordern.
- Optionale Batterietelemetrie nur, wenn der Host echte Messwerte liefert; keine Messhardwareannahmen oder erfundenen Prozentwerte. Siehe [Beacon-Zustandsüberwachung](beacon-health.md).
- Kein Tracking, keine Anwesenheitsdaten, keine Nutzeridentität im ESP32; keinerlei Cloud-Abhängigkeit.
- Keine M5Stack-/FastLED-/Display-/Sensorspezifik als Abhängigkeit. Das pulsierende Herz bleibt ausschließlich im ATOM-Matrix-Beispiel.

**Illustrativer API-Entwurf (noch nicht kompilierbar):**

```cpp
#include <OfficeBeacon.h>

OfficeBeacon::Beacon beacon;

void setup() {
    // Host-Anwendung initialisieren.
    OfficeBeacon::Config config;
    config.uuid = "42A00000-2026-4000-8000-000000000001";
    config.major = 2;
    config.minor = 1;
    config.name = "Buero-Wetterstation";
    config.intervalMs = 500;
    config.measuredRssi = -59;  // Beispielwert, am Einbauort kalibrieren
    if (!beacon.begin(config)) {
        // Fehler protokollieren; Host-Anwendung bleibt nutzbar.
    }
}

void loop() {
    // Normale Funktion des Bilderrahmens / der Wetterstation.
}
```

Der UUID-Wert ist hier nur das bekannte OfficeBeacon-Beispiel. Individuelle Konfigurationen und stabile, kollisionsfreie Kennungen sind vorzusehen; bei Mehrfachbeacons koordiniert die App die Ortszuordnung.

## Geplante Struktur des eigenständigen Teilprojekts

```text
OfficeBeacon-ESP32-Library/  # Arbeitstitel, noch kein separates Repository
├── src/                    # Payload und BLE-Adapter
├── examples/
│   ├── MinimalBeacon/      # Minimaler Arduino-Sketch
│   ├── AtomMatrix/         # Herz als Host-Anwendungsfunktion
│   └── WifiStation/        # Beispiel neben WLAN/Sensorik
├── tests/                  # Payload-, Integrations- und Regressionstests
├── library.json            # PlatformIO
├── library.properties      # Arduino
└── README.md
```

Zunächst Arduino-ESP32 mit der bereits verwendeten Toolchain (PlatformIO espressif32 6.10.0). Klassischer ESP32 als Referenz, ESP32-C3/S3 als weitere BLE-fähige Testziele; andere Varianten bzw. Frameworks separat verifizieren. ESP32-S2 hat kein BLE. WLAN und BLE können auf geeigneten ESP32 gemeinsam betrieben werden, teilen sich aber den Funkpfad. Unter realistischer WLAN-Last sind Advertising-Zuverlässigkeit, Rechenzeit, RAM/Flash und Host-Funktion zu prüfen. Keine ungeprüfte Zusicherung der Kompatibilität aller ESP32-Varianten.

## Abnahme und Veröffentlichung

- Identisches iBeacon-Datenformat und stabile Kennung gegenüber der bestehenden Firmware; unabhängig verifizierter Empfang durch Android und iOS.
- Build und Integration des Minimalbeispiels und der ATOM-Matrix-Firmware sowie eines WLAN-/Sensor-Hostprojekts; Tests bei WLAN-Verbindungsaufbau, Datentransfer, Neustart und Fehlern.
- Start/Stop ohne Blockierung oder Beeinträchtigung der Host-Anwendung; bestehende BLE-Ressourcen nicht unbeabsichtigt übernehmen.
- Mehrere unabhängige Smartphones empfangen dieselbe Referenz ohne individuelle Verbindung; optionaler Telemetriepfad darf dies nicht beeinträchtigen.
- Eigenständige Versionierung, API-Dokumentation, Beispiele, nachvollziehbare Abhängigkeiten und Buildanleitung; vor externer Veröffentlichung Lizenz und Rechte der eigenen sowie eingebundenen Komponenten klären. Keine automatische Vergabe einer Open-Source-Lizenz.

Geplant als Nebenstrang der 0.1.5-Entwicklung; eigene Library-Releases können unabhängig von den Smartphone-Apps erfolgen. Integration in den Zielrelease 0.2.0 erst nach Verifikation; die jetzige ESP32-BIN bleibt verfügbar.

## Referenzen

- [Espressif: RF Coexistence (ESP32)](https://docs.espressif.com/projects/esp-idf/en/stable/esp32/api-guides/coexist.html)
- [Arduino-ESP32: unterstützte Peripherie und Bibliotheken](https://docs.espressif.com/projects/arduino-esp32/en/latest/libraries.html)
