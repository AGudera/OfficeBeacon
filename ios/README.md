# OfficeBeacon – iOS (0.1.0-dev)

**Experimenteller Quellcode, noch nicht mit Xcode kompiliert oder auf einem iPhone getestet.** Es gibt daher keine IPA und keine App-Store-/TestFlight-Version. Die Android-App ist das derzeit erprobte Hauptziel.

Der SwiftUI-Prototyp verwendet CoreLocation-Region-Monitoring mit exakt derselben iBeacon-Kennung wie Android. Im Vordergrund wird Beacon-Ranging genutzt. Bei Hintergrund-Regionseintritt/-austritt aktualisiert das Betriebssystem die App ereignisbezogen; Austrittszeitpunkte sind als Schätzung markiert. Ununterbrochene Hintergrund-Ranging- und Last-Seen-Genauigkeit wie bei Android sind nicht gewährleistet. Ein geplanter lokaler Alarm kann bei verspätetem Austritt irrtümlich ausgelöst werden. Wiederholungs-/Tageswechselverhalten muss auf echten Geräten geprüft werden. Keine Dropbox- oder Gmail-Integration; CSV-Text kann geteilt werden.

## Voraussetzungen und Installation (Entwicklungsbuild)

- Mac mit aktuellem Xcode und einem iPhone mit iOS 16 oder neuer.
- Apple Account und für ein physisches Gerät eingerichtetes Signing-Team; Xcode erzeugt die Entwicklungs-Provisionierung.
- XcodeGen (z. B. via Homebrew: `brew install xcodegen`).

```sh
cd ios
xcodegen generate
open OfficeBeacon.xcodeproj
```

In Xcode unter Signing & Capabilities das eigene Team, einen eindeutigen Bundle Identifier und bei Bedarf Background Modes → Location updates einstellen. Prüfen, dass die generierte Info.plist die beiden Standort-Zugriffsbeschreibungen und UIBackgroundModes enthält. Das iPhone verbinden und als Run-Ziel wählen; ggf. Entwicklermodus auf dem iPhone aktivieren. Bei einer kostenlosen persönlichen Signierung kann die Laufzeit des Builds zeitlich begrenzt sein. Vor einer Verteilung sind Tests, Apple-Signierung und gegebenenfalls TestFlight/App Store nötig.

Am iPhone die App starten, die Standortberechtigung (für Hintergrundbetrieb „Immer“) und Mitteilungen erlauben. Falls „Immer“ nicht unmittelbar angeboten wird, in den Einstellungen nachträglich setzen. Ausschließlich mit dem eigenen Beacon testen.

## Offene Arbeiten

- Xcode-Build und physische iPhone-Tests, Berechtigungsablauf und Background Region Monitoring.
- Robuste Tageswechsel, Reentry, Alarm-Deduplizierung, Verhalten nach erzwungenem Beenden.
- Vergleich der Exit-Schätzung mit Android-Last-Seen, optionaler RSSI-Filter.
- E-Mail, Dropbox OAuth, Schlüsselbundspeicherung, vollständiger CSV-Dateiexport.
- Tests, Signing und Release.

Referenz: [Apple – Determining the proximity to an iBeacon device](https://developer.apple.com/documentation/corelocation/determining-the-proximity-to-an-ibeacon-device).
