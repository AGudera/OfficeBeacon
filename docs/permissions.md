# Berechtigungskonzept – Least Privilege und standortfreie Anwesenheitserfassung

**Status: offenes Architekturdefizit (Android 0.1.3 und 0.1.4-dev), Lösungsentwurf für 0.1.5 / Freigabekriterium für 0.2.0.** Noch nicht umgesetzt oder auf Endgeräten verifiziert.

## Ausgangslage und Defizit

OfficeBeacon soll Anwesenheit anhand einer bewusst konfigurierten lokalen Funkreferenz erfassen. Es ist kein GPS-Tracker. Der bestehende Android-Code liest keine GPS-Koordinaten und erhebt keine Standortverläufe mittels GNSS oder GPS. Trotzdem deklariert und erfragt er Standortberechtigungen (genauer/ungefährer Standort sowie Hintergrundstandort), um iBeacon-Empfang mit Androids BLE-Scan-APIs zu ermöglichen. Eine Android-Standortberechtigung ist nicht gleichbedeutend mit einer tatsächlichen GPS-Abfrage, erteilt aber eine weitergehende Zugriffsmöglichkeit, als OfficeBeacon fachlich benötigt. Die Diskrepanz widerspricht dem angestrebten Minimalprinzip.

Seit Android 12 ist Bluetooth-Scanning grundsätzlich über die Berechtigung für Geräte in der Nähe möglich. Das Flag `neverForLocation` ist allerdings nur für Apps gedacht, die aus Scanergebnissen keinen physischen Standort ableiten. Zudem filtert das Betriebssystem damit bestimmte BLE-Beacons aus. Gerade OfficeBeacon erkennt einen benannten Arbeitsort anhand eines Beacons. Ein bloßes Setzen des Flags wäre daher weder ein verlässlicher technischer Lösungsnachweis noch eine sachgerechte Umgehung des Berechtigungsmodells.

## Lösungskonzept

Vorrangig wird der native Android Companion Device Manager (CDM) untersucht. Der Nutzer ordnet die gewünschte Funkreferenz einmalig über einen Android-Systemdialog der App zu. Android kann die Präsenz eines zugeordneten BLE-Geräts anhand seiner Adresse überwachen und über einen CompanionDeviceService Reichweiteneintritt/-austritt melden. Die System-API für diese Gerätezuordnung benötigt keine App-Standortberechtigung; abhängig von Android-Version und Gerät können jedoch aktivierte systemweite Standortdienste für die Suche erforderlich sein. Es erfolgt keine GPS-Abfrage durch OfficeBeacon.

Die technische Eignung für das vorhandene, nicht verbindungsorientierte iBeacon-Advertising ist offen: insbesondere Geräteauswahl, stabile BLE-Identität, mehrere Zuordnungen, Ereignislatenz, Signalstärke bzw. Reichweitensteuerung und Wiederanlauf. Präsenzereignisse sind nicht identisch mit lückenloser First-/Last-Seen-Beobachtung. Der Rust-Core erhält normalisierte Ereignisse mit Quelle, Zeit und Qualitätskennzeichen; er darf fehlende Messwerte nicht erfinden. Warnungen während eines laufenden Aufenthalts müssen unabhängig von weiteren Scans gewährleistet werden.

1. CDM zunächst mit bestehender ESP32-Firmware erproben, ohne GPS-/Standort-App-Berechtigung; APIs versionsgerecht für Android 12+ und Android 16+ berücksichtigen.
2. Falls der vorhandene Beacon nicht zuverlässig erkannt oder zugeordnet wird, eine kompatible BLE-Advertising-Erweiterung mit eindeutigem Geräteidentifikator prüfen. iBeacon-Funktion für iOS und das Broadcast-Prinzip für viele Smartphones beibehalten; keine zentrale Erfassung oder verpflichtende individuelle Verbindung als Standard.
3. Bei erfolgreichem Machbarkeitsnachweis die Standortberechtigungen aus Manifest, Laufzeitanforderungen, Hintergrunddialogen und Anleitungen entfernen. Weiter benötigte Rechte nur begründet und funktionsbezogen beantragen.
4. Bei fehlender Machbarkeit keine stille Rückkehr zu Standortrechten: Defizit und Einschränkung explizit dokumentieren. Manuelle Zeiterfassung und gegebenenfalls NFC ohne Standortberechtigung als Alternative anbieten; über einen eventuellen gesonderten Legacy-Modus erst nach ausdrücklicher Entscheidung befinden.

Für iOS gilt dasselbe Schutzziel, aber nicht zwingend derselbe technische Lösungsweg. Die bestehende CoreLocation-iBeacon-Schnittstelle kann eine Standortfreigabe erfordern; plattformspezifische Alternativen sind gesondert zu prüfen. Keine Zusicherung einer berechtigungsfreien iOS-Hintergrunderfassung.

## Ziel-Berechtigungsmatrix

| Funktion | Zielbedarf |
|---|---|
| BLE-Präsenz | Nur die für Zuordnung/Präsenz erforderlichen Bluetooth-/Companion-Rechte |
| GPS sowie genauer, ungefährer und Hintergrundstandort | Keine App-Berechtigungen; keine Koordinatenerfassung |
| Arbeitszeitwarnung | Benachrichtigungsrecht, ggf. technisch erforderliche Hintergrundrechte |
| Dropbox / E-Mail | Netzwerkzugriff nur für bewusst konfigurierte Funktionen (Android INTERNET ist ein Manifestrecht ohne Laufzeitdialog) |
| NFC | Nur für bewusst aktivierte NFC-Funktionen; kein Standortzugriff |
| Audio-Journal | Mikrofonfreigabe erst bei ausdrücklichem Aufnahmevorgang |
| Dateiexport | System-Dateiauswahl; kein allgemeiner Dateizugriff |
| Kontakte, Kamera, Anruf-/SMS-Daten | Kein Zugriff ohne separat begründete neue Funktion |

## Abnahmekriterien

- Frische Installation und Update: keine Standortberechtigungen im Ziel-Manifest und keine Standortfreigabeaufforderung; auch keine GPS-/Koordinatenabfrage im Anwendungscode.
- Auf realen Android-Geräten: Beacon-Zuordnung, Betreten/Verlassen, Bildschirm gesperrt, App im Hintergrund, Neustart, Bluetooth aus/an, Rechteentzug; Erkennungslatenz und Erfassungslücken dokumentieren und gegen bisherige Erfassung bewerten.
- Mehrere Beacons (Büro/Geschosse/Homeoffice), überlappende Reichweiten und mehrere unabhängige Smartphones prüfen; keine Doppelzählung, unveränderte personendatenfreie Beacon-Funktion.
- Warnungen, Zeitkorrektur und Exporte funktionieren auch bei fehlenden optionalen Berechtigungen; Berechtigungsentzug führt zu nachvollziehbarem Status und nicht zu erfundener Anwesenheit.
- APK-Manifest und Laufzeitdialoge prüfen; iOS-Berechtigungsmatrix und Hintergrundverhalten separat validieren.

**Architekturprinzipien:** Least Privilege, Privacy by Design, Privacy by Default und Local First. Keine Telemetrie, keine GPS-Koordinatenerfassung, keine versteckte Ausweitung des Berechtigungsumfangs.

## Offizielle technische Referenzen

- [Android Bluetooth-Berechtigungen und neverForLocation](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)
- [Android Companion Device Pairing](https://developer.android.com/develop/connectivity/bluetooth/companion-device-pairing)
- [Android CompanionDeviceManager API](https://developer.android.com/reference/android/companion/CompanionDeviceManager)
