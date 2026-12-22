# OfficeBeacon – ESP32-Firmware

Firmware für **M5Stack ATOM Matrix (ESP32-PICO-D4, 4 MB Flash, 5×5-RGB-Matrix)**. Nicht für AtomS3 oder beliebige andere Boards ohne Anpassung.

## Funktion

Der ESP32 sendet etwa alle 500 ms ein iBeacon-Werbepaket und antwortet auf aktive Scans mit dem Namen OfficeBeacon. Er nimmt keine Verbindungen an. Ein kleines, grün pulsierendes Herz signalisiert die Aktivität der Firmware-Schleife; es ist kein Nachweis dafür, dass ein Smartphone den Beacon empfangen hat.

Das verbindungslose Advertising ermöglicht die parallele Nutzung durch viele Smartphones. Es gibt keine per Verbindung begrenzte Teilnehmerzahl: Die Geräte empfangen dieselbe Kennung, berechnen ihre Anwesenheit aber unabhängig voneinander. Eine garantierte maximale Nutzerzahl wurde nicht ermittelt; Funkreichweite und Empfangsbedingungen begrenzen die praktische Nutzbarkeit.

| Feld | Wert |
|---|---|
| UUID | `42A00000-2026-4000-8000-000000000001` |
| Major / Minor | 1 / 1 |
| Manufacturer ID | 0x004C (iBeacon-Format) |
| Werbeintervall | 500 ms |
| Sendeleistung | 0 dBm angefordert |
| Measured Power | −59 dBm (vorläufige Kalibrierung) |
| LED | GPIO 27, WS2812B, 25 LEDs |

```mermaid
flowchart TD
  A["USB-Strom / Reset"] --> B["LED-Matrix initialisieren"]
  B --> C["BLE Advertising konfigurieren"]
  C --> D["Non-connectable iBeacon senden"]
  D --> E["Zyklischen Herzschlag anzeigen"]
  E --> E
```

### Optionale Batterieüberwachung (Ausblick)

Die aktuelle USB-versorgte ATOM-Matrix-Firmware sendet keine Batterietelemetrie. Standard-iBeacon besitzt kein Batteriefeld; der kalibrierte RSSI-Referenzwert ist kein Ladezustand. Für zukünftige batteriebetriebene Varianten können bei vorhandener Messhardware zusätzliche BLE-Telemetriepakete (z. B. Eddystone-TLM) ausgesendet werden. Externe USB-Powerbanks liefern dem ESP32 nicht automatisch ihren Ladezustand. Das iBeacon-Advertising und der LED-Heartbeat bleiben unverändert. Details: [Beacon-Zustandsüberwachung](../docs/beacon-health.md).

### Library für bestehende ESP32-Projekte (Ausblick)

Die iBeacon-Funktion soll als separat nutzbare, hardwareunabhängige Arduino-ESP32-C++-Library veröffentlicht werden. Dadurch kann z. B. eine Wetterstation oder ein Bilderrahmen zusätzlich als Ortsreferenz dienen. Der LED-Heartbeat bleibt im ATOM-Matrix-Hostprojekt. Die Library soll unabhängig versioniert werden; eine kontrollierte Integration mit bereits vorhandenen WLAN-/BLE-Funktionen ist zu testen. Das genaue API- und Releasekonzept ist im [Library-Spin-off](../docs/beacon-library.md) beschrieben. Die bisherige Firmware bleibt unverändert.

## Fertiges Firmware-Image flashen

[OfficeBeacon-heart.bin](firmware/OfficeBeacon-heart.bin) ist ein **kombiniertes Flash-Image** für Adresse `0x0`. Das Flashen überschreibt die bisherige Firmware. Vorher ggf. vorhandenen Flash sichern.

1. USB-Datenkabel verwenden. Ein reines Ladekabel genügt nicht.
2. Python 3 installieren. Terminal öffnen und esptool in einer virtuellen Umgebung installieren:

```sh
python3 -m venv ~/.venvs/esptool
source ~/.venvs/esptool/bin/activate
python -m pip install esptool
```

3. USB-Seriell-Port identifizieren. macOS: `ls /dev/cu.*`; Linux: `ls /dev/ttyUSB* /dev/ttyACM*`; Windows: Geräte-Manager, COM-Port. macOS benötigt bei Bedarf den passenden FTDI-VCP-Treiber und die Freigabe der Systemerweiterung. [M5Stack-Dokumentation](https://docs.m5stack.com/en/core/atom_matrix).
4. Aus dem Verzeichnis mit der heruntergeladenen BIN-Datei flashen. Port individuell ersetzen:

```sh
python -m esptool --chip esp32 --port /dev/cu.usbserial-XXXX --baud 115200 write_flash 0x0 OfficeBeacon-heart.bin
```

Bei neueren esptool-Versionen kann der Unterbefehl `write-flash` heißen. Unter Windows die virtuelle Umgebung entsprechend aktivieren (z. B. `.venv\Scripts\activate`) und `COMx` verwenden. Bei Übertragungsfehlern 115200 Baud verwenden, USB-Kabel/Port prüfen und störende serielle Monitore beenden.
5. Nach Reset sollte das kleine Herz pulsieren. Mit einem BLE-Scanner (z. B. nRF Connect) UUID, Major, Minor und Advertising prüfen. Eine Bluetooth-Kopplung ist weder notwendig noch möglich.

## Selbst kompilieren

Benötigt PlatformIO Core, Arduino-ESP32 und FastLED (Versionen in [platformio.ini](platformio.ini) gepinnt).

```sh
cd beacon
pio run
pio run -t upload --upload-port /dev/cu.usbserial-XXXX
```

PlatformIO lädt die passenden Bootloader-/Partitions- und Anwendungsdateien an die vorgesehenen Adressen. Achtung: `.pio/build/m5stack-atom/firmware.bin` ist **nur das Anwendungsimage**, nicht identisch mit der kombinierten BIN für 0x0. Für ein kombiniertes Image die von PlatformIO verwendeten Flash-Adressen aus dem Upload-Log übernehmen und mit esptool merge_bin/merge-bin zusammenführen.

Die Quellversion der vorhandenen erprobten Herz-Firmware wird hier unverändert übernommen. Die Versionsbezeichnung 0.1.0-heart ist eine nachträgliche Dokumentationszuordnung.
