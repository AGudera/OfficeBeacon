# OfficeBeacon

**Personal presence-based timekeeping with a stationary BLE beacon.**

OfficeBeacon ist ein kleiner Zeitgeber für das Büro – kein GPS-Tracker, keine zentrale Mitarbeiterüberwachung und keine Stempeluhr, die einen Server benötigt. Ein stationärer ESP32 sendet regelmäßig eine iBeacon-Kennung aus. Das eigene Smartphone erkennt diese Kennung und erfasst lokal den ersten und letzten Empfang eines Kalendertags. Die Zeitmessung erfolgt also am Smartphone, nicht am ESP32.

Ursprünglich entstand das Projekt, um die eigene Anwesenheit im Büro möglichst unaufdringlich aufzuzeichnen und rechtzeitig an den Feierabend erinnert zu werden. Es benötigt weder Home Assistant noch Node-RED oder eine externe Automatisierungs-App.

## Komponenten und Stand

| Komponente | Version | Status / Download |
|---|---|---|
| [Beacon (ESP32)](beacon/) | 0.1.0-heart | [Flash-Image](beacon/firmware/OfficeBeacon-heart.bin), auf M5Stack Atom Matrix erprobt |
| [Android](android/) | 0.1.2 (Build 3) | [Signierte APK](android/releases/OfficeBeacon-0.1.2.apk), Android 12+ |
| [iOS](ios/) | 0.1.0-dev | Experimenteller SwiftUI/CoreLocation-Prototyp; noch kein verifiziertes iOS-Build |

## Prinzip

```mermaid
flowchart LR
  subgraph Office["Stationärer Zeitgeber"]
    ESP["ESP32 / ATOM Matrix<br/>iBeacon + pulsierendes LED-Herz"]
  end
  subgraph Phone["Persönliches Smartphone"]
    Scan["Bluetooth-Erkennung"] --> Day["First Seen / Last Seen<br/>Tagesdatensatz"]
    Day --> Calc["Bruttozeit - ggf. Pause"]
    Calc --> Alarm["Lokaler Feierabendalarm"]
    Day --> CSV["CSV / lokale Daten"]
  end
  ESP -. "BLE Advertising (500 ms)" .-> Scan
  CSV -. "optional" .-> DB["Dropbox"]
  Alarm -. "optional, Android" .-> Mail["Gmail / SMTP"]
```

Der Beacon sendet passiv: keine Kopplung, keine Uhrzeitsynchronisation, keine Kenntnis der anwesenden Smartphones und keine Netzwerkverbindung erforderlich. Die App filtert UUID, Major und Minor; die Signalstärke bestimmt nur, ob ein Empfang plausibel ist. Bluetooth-Reichweite ist keine präzise Raumgrenze.

## Rechenprinzip (Android)

```mermaid
flowchart TD
  A["Passenden iBeacon empfangen"] --> B{"Neuer Kalendertag?"}
  B -- Ja --> C["First Seen = Last Seen = Empfangszeit"]
  B -- Nein --> D["Last Seen aktualisieren<br/>First Seen bleibt bestehen"]
  C --> E["Brutto = Last Seen - First Seen"]
  D --> E
  E --> F{"Brutto >= Pausenschwelle?"}
  F -- Nein --> G["Netto = Brutto"]
  F -- Ja --> H["Netto = max(0, Brutto - Pause)"]
  G --> I{"Netto >= Warnschwelle<br/>und noch kein Alarm?"}
  H --> I
  I -- Ja --> J["Ton + Benachrichtigung<br/>optionaler E-Mail-Auftrag"]
  I -- Nein --> K["Tagesdatensatz speichern"]
  J --> K
```

Beispiel mit 45 Minuten Pauschalpause ab 6 Stunden und 9:30 Stunden Netto-Warnschwelle:

| Uhrzeit | Brutto | Netto |
|---|---:|---:|
| 08:00 | 0:00 | 0:00 |
| 13:59 | 5:59 | 5:59 |
| 14:00 | 6:00 | 5:15 |
| 18:15 | 10:15 | 9:30 (Warnung) |

Die drei Parameter sind einstellbar. Der Abzug erfolgt als Sprung an der Pausenschwelle; es wird keine tatsächliche Pause gemessen. First Seen bis Last Seen umfasst auch zwischenzeitliche Abwesenheit. **Anwesenheit ist daher nicht automatisch Arbeitszeit.** OfficeBeacon ist eine persönliche Erinnerungshilfe, kein Nachweis rechtskonformer Arbeitszeit.

## Schnellstart

1. M5Stack ATOM Matrix (klassischer ESP32-PICO-D4) mit USB-Datenkabel verbinden, [Firmware flashen](beacon/README.md).
2. Android: [APK installieren](android/README.md), Bluetooth-, Standort- und Benachrichtigungsberechtigungen erteilen und Erfassung starten. Die richtige Beacon-Kennung ist vorkonfiguriert.
3. Zunächst Hintergrundempfang und Alarm testen; Dropbox und E-Mail sind optional.
4. iOS: [Projektstand und Installationsweg](ios/README.md) – aktuell keine fertige IPA.

## Sicherheit, Datenschutz, Grenzen

- Kein Personenname, kein Konto oder personenbezogener Zeitstempel im Beacon.
- Tagesdaten bleiben zunächst auf dem Smartphone, Export und Netzwerkfunktionen sind optional.
- Keine Tracking-Infrastruktur, kein Projektserver, keine App-Telemetrie.
- iBeacon ist ein unverschlüsseltes, nicht authentifiziertes Werbesignal; es kann empfangen, nachgebildet oder gestört werden.
- Unterbrechungen durch Funkreichweite, Betriebssystem, Berechtigungen oder Akkuoptimierung können die Erfassung beeinflussen.
- Keine privaten Signaturschlüssel oder Zugangsdaten im Repository. Die Android-APK ist signiert; selbst gebaute APKs können andere Signaturen haben.
- Siehe [Architektur und Datenmodell](docs/architecture.md), [Versionshistorie](CHANGELOG.md) und die jeweiligen Installationsanleitungen.

Die Lizenz für eine Weiterverwendung des Quellcodes ist noch festzulegen.
