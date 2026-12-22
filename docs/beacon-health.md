# Optionale Beacon-Zustandsüberwachung — Batterie und Verfügbarkeit

**Status: geplante Erweiterung für Presence (0.1.5 / Zielrelease 0.2.0), nicht implementiert.** Die Arbeitszeiterfassung bleibt vollständig nutzbar, wenn ein Beacon keine Batteriedaten bereitstellt. Kein zusätzlicher Server, keine Standort- oder sonstigen unnötigen App-Rechte.

## Motivation

Der Beacon ist die Ortsreferenz der automatischen Anwesenheitserfassung. Eine erschöpfte Batterie kann zu einem unbemerkten Erfassungsausfall führen. Ein vorzeitiger Verlust des Beacons darf nicht automatisch als sicherer Beleg eines tatsächlichen Feierabends interpretiert werden. Daher soll OfficeBeacon den Batteriestatus geeigneter Beacons optional erkennen und den Nutzer rechtzeitig informieren.

## Technische Möglichkeiten

Das standardisierte iBeacon-Werbeformat enthält UUID, Major, Minor und einen kalibrierten RSSI-Referenzwert (Measured Power). Es enthält **kein standardisiertes Batteriefeld**; der Referenzwert ist weder Batteriespannung noch Ladezustand.

| Quelle | Daten | Bewertung |
|---|---|---|
| iBeacon ohne Zusatzdaten | Keine | Batterieanzeige ausblenden; Erfassung unverändert |
| Eddystone-TLM (zusätzliches BLE-Advertising) | Batteriespannung in mV, weitere Telemetrie | Vorzugsweise passiv empfangen und eindeutig demselben Beacon zuordnen; proprietäre Firmwareänderung nicht erforderlich, wenn der Fremdbeacon TLM bereits sendet |
| Herstellerdefinierte BLE-Advertising-Daten | Prozent, Spannung oder Low-Battery-Flag gemäß Herstellerformat | Nur explizit unterstützte und dokumentierte Formate auswerten |
| Bluetooth SIG Battery Service (GATT) | Battery Level und ggf. weitere Daten | Optionale Alternative bei verbindungsfähigen Geräten; Verbindung, Rechte, Stromverbrauch und Mehrnutzerfähigkeit prüfen |

Eddystone-TLM trägt keine eigene Beacon-Kennung. Die Verknüpfung von Präsenzsignal und Telemetrie muss eindeutig sein (etwa über eine zuverlässig zuordenbare BLE-Adresse oder eine vom Hersteller definierte Identität); keine Zuordnung anhand bloß ähnlicher RSSI-Werte. Die Verträglichkeit mit dem geplanten Companion Device Manager, Hintergrundrestriktionen und dem [Minimalprinzip](permissions.md) muss je Plattform geprüft werden. Keine Standortfreigabe oder dauerhafte GATT-Verbindung allein für die Batterieanzeige erzwingen.

Spannung lässt sich ohne batteriespezifische Entladekennlinie nicht zuverlässig in Prozent umrechnen. Bei Spannungsdaten deshalb mV/V anzeigen und nur mit geräte-/batteriespezifisch konfigurierten Grenzwerten warnen. Bei einem Hersteller-Low-Battery-Flag nur dessen Bedeutung anzeigen.

Der bisherige M5Stack Atom Matrix wird im Projekt über USB versorgt; die bestehende Firmware kennt keinen Batteriezustand. Ein externer Akku/Powerbank am USB-Eingang liefert nicht automatisch Ladezustandsdaten an den ESP32. Erst geeignete Hardware (z.B. Batterie-Messschaltung oder Fuel Gauge mit bekanntem Batterietyp) könnte belastbare Messwerte liefern. Die bisherige iBeacon-Funktion und das kleine pulsierende LED-Herz bleiben unverändert.

## Anzeige / Warnverhalten

- Im Dashboard-Header erscheint ein kleines Batteriesymbol mit dem Wert des aktuell relevanten Beacons, sofern frische und unterstützte Daten verfügbar sind. Antippen öffnet die Beacon-Liste mit Ort, Kennung, Versorgung, letzter Sichtung und Zeitpunkt der Batteriemessung.
- Falls mehrere Beacons konfiguriert sind: bei irgendeinem bekannten niedrigen Batteriestand zusätzlich einen dezenten Sammelhinweis; keine Vermischung von Büro und Homeoffice. In der Liste sind Batteriedaten pro Beacon getrennt.
- Bei netzbetriebenen Beacons symbolische Kennzeichnung „USB/Netz“ nur bei bekannter bzw. konfigurierter Versorgung; keine erfundenen 100 %. Ohne Batterietelemetrie Anzeige im Header ausblenden, Detailstatus „Nicht unterstützt“. Bei veralteten Messdaten „Letzter Wert … / veraltet“, nicht auf 0 % setzen.
- Vorschlag für anpassbare Prozent-Schwellen: Warnung bei <=20 %, kritisch bei <=10 %. Nur gültige Werte verwenden; für Spannungswerte gerätespezifische Schwellwerte. Einmal pro Schwellwertunterschreitung lokale Benachrichtigung, erneute Freigabe nach stabiler Erholung mit Hysterese; kein Alarm bei jedem Paket. Optionale Wiederholung nach konfigurierbarem Zeitraum; keine E-Mail als Standard.
- „Beacon nicht erreichbar“ ist ein eigenständiger Zustand (mögliche Abwesenheit, Funkstörung oder Stromausfall), kein Batterienachweis. Bei plausiblen Erfassungslücken transparente Hinweise und Zeitkorrektur ermöglichen; Betriebszustand nicht aus der bloßen Funkstille erraten.
- Kein Einfluss auf Nettozeit, Projektzeiten oder Warnschwellen der Arbeitszeit. Kein zusätzlicher Cloud-Export der Gerätetelemetrie als Standard; nur lokal erforderlichen letzten Messwert und Warnstatus halten.

## Architektur und Prüfung

Der native BLE-Adapter liest unterstützte Telemetrieformate; das plattformneutrale Statusmodell des Rust-Core verwaltet pro konfiguriertem Beacon Messart (Prozent, mV, Flag), Messwert, Quellenformat, Zeitstempel, Gültigkeit und Warnstatus. Die Darstellung und lokale Benachrichtigung erfolgen nativ. Ein fremdes Gerät oder unbekanntes Format darf keine Batteriewarnung auslösen.

Abnahme: Tests mit gültigen Prozent-/Spannungs-/Flag-Daten, unbekanntem Format, fehlenden, fehlerhaften und veralteten Daten, Mehrfachbeacons und wechselnden Adressen, Entladung über Warn- und Kritisch-Schwelle, Erholung, Wiederanlauf und unterdrückten Wiederholungen. Geräte ohne Telemetrie und USB-Beacons bleiben ohne Batteriewarnung voll nutzbar. Plattform- und Hardwaretests vor Funktionsfreigabe.

## Technische Referenzen

- [Texas Instruments: Bluetooth Low Energy Beacons, Abschnitt 4.2 (iBeacon-Datenformat)](https://www.ti.com/lit/an/swra475a/swra475a.pdf)
- [Eddystone-TLM: Unencrypted TLM Frame Specification](https://github.com/google/eddystone/blob/master/eddystone-tlm/tlm-plain.md)
- [Bluetooth SIG: Battery Service](https://www.bluetooth.com/specifications/specs/battery-service/)
- [M5Stack Atom Matrix Spezifikation](https://docs.m5stack.com/en/core/Atom-Matrix_v1.1)
