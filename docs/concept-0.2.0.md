# OfficeBeacon 0.2.0 – Zielkonzept und Entwicklungsplan

**Status: vorläufiges Zielkonzept, erste Architekturkomponenten in Implementierung.** Der [Rust-Core](../core/README.md) und die Kotlin-App sind als 0.1.4-dev integriert und als signierte ARM64-Test-APK (Build 5) gebaut. Der Gerätetest steht aus; Referenzstand bleibt 0.1.3 (Build 4). Der iOS-Prototyp ist experimentell und nicht kompiliert. Die folgenden Funktionsbeschreibungen sind Anforderungen bzw. Entwurfsentscheidungen; sie sind keine Zusicherung über den derzeitigen Funktionsumfang.

## 1. Zweck und Leitprinzipien

OfficeBeacon soll Beschäftigte beim persönlichen Arbeitsschutz und bei der Dokumentation ihrer Anwesenheits-, Arbeits- und optionalen Projektzeiten unterstützen. Der Ausgangspunkt sind die Schutzziele des [Arbeitsschutzgesetzes](https://www.gesetze-im-internet.de/arbschg/__1.html) und [Arbeitszeitgesetzes](https://www.gesetze-im-internet.de/arbzg/). Die Anwendung dient der Prävention überlanger Arbeitszeiten und nicht der Kontrolle der Arbeitsleistung.

- Freiwillige, selbstbestimmte Nutzung auf dem eigenen Smartphone, lokale Datenhoheit und keine zentrale Mitarbeiterüberwachung. Keine automatische Arbeitgeberübermittlung. Bei einem betrieblichen Rollout oder Arbeitgeberzugriff sind Mitbestimmung und Datenschutz im Einzelfall zu prüfen; siehe [Projektbeschreibung](../README.md#eigenes-smartphone-eigene-daten).
- Gemeinsame Infrastruktur (ein Beacon für viele Mobiltelefone), aber individuelle Zeitdaten. Kein Beacon muss die Identität seiner Empfänger kennen.
- Keine Kopplung an Home Assistant, Node-RED oder einen Projektserver.
- Least Privilege, Privacy by Design, Privacy by Default und Local First. Keine GPS-Koordinatenerfassung, keine App-Telemetrie; optionale Rechte nur funktionsbezogen. Das bestehende Defizit der Android-Standortberechtigungen wird als eigener Arbeitspunkt behandelt (siehe [Berechtigungskonzept](permissions.md)).
- Möglichst automatische Erfassung und diskreter Hintergrundbetrieb innerhalb der Betriebssystemgrenzen.
- Optionale Funktionen erscheinen nur bei aktivierter bzw. vorhandener Konfiguration. Die bisherige einfache Zeiterfassung bleibt als Standard erhalten.
- Manuelle Korrekturen sind ein regulärer Bestandteil des Systems, nicht ein Ausnahmefall.
- Anwesenheit, tatsächliche Arbeitszeit, Reisezeit, Projektzeit und Pausen sind fachlich unterschiedliche Größen. Die App darf keine Arbeitsleistung oder rechtskonforme Arbeitszeit aus bloßer Funkanwesenheit ableiten.

## 2. Systemarchitektur: fünf Module

| Modul | Aufgabe | Aktivierung |
|---|---|---|
| Presence | Anwesenheit, Arbeitsorte, Zeitintervalle, Korrekturen | Grundfunktion |
| Protection | Persönliche Warnprofile, Pausen- und Ruhezeithinweise | Konfigurierbar, standardmäßig aktiv |
| Projects | Unabhängige Projektintervalle, Projektwechsel und Tätigkeitsbeschreibungen | Nur bei Projektkonfiguration und Aktivierung |
| Journal | Beliebig viele Text- und Audio-Projektnotizen, spätere Transkription | Optional pro Nutzung |
| Exchange | Konfigurierbare PDF-Berichte, CSV-Exportprofile und vorbereitete Datenübergabe an Fremdsysteme | Optional, manuell ausgelöst |

```mermaid
flowchart TD
  B["Gemeinsame BLE-Beacons"] --> P["Presence: Arbeitsplatz / Arbeitsort"]
  N["Konfigurierbare NFC-Tags"] --> R["Ereigniszuordnung"]
  M["Manueller Start / Stopp"] --> R
  R --> P
  R --> PJ["Projects: Projektwechsel"]
  P --> A["Persönliches Arbeitszeitkonto"]
  A --> W["Protection: Warnprofile"]
  PJ --> Q["Projektzeitkonto"]
  A -. "Plausibilität, keine automatische Änderung" .-> Q
  PJ --> J["Journal: Text & Audio"]
  A --> S["Lokale Datenbank"]
  Q --> S
  J --> S
  S -. "optional" .-> D["Dropbox: Monats-CSV / Notizen"]
  S --> EX["Exchange: Exportprofile / Bericht"]
  EX -. "bewusst freigeben" .-> OUT["PDF / CSV für Import"]
  W --> T["Lokaler Alarm / optionale E-Mail"]
```

Die technische [Zielarchitektur](target-architecture.md) sieht für 0.2.0 einen gemeinsamen Rust-Kern mit nativer Kotlin-App statt Java sowie Swift-/SwiftUI-Anbindung vor. Die bestehende C++-Firmware bleibt unverändert. Die Architekturentscheidung, Datenmigration und Verifikation sind dort detailliert beschrieben.

Der stationäre ESP32 liefert ausschließlich eine Ortsreferenz. Alle Zeitstempel, Berechnungen, Identitäten und Warnungen liegen auf dem jeweiligen Smartphone.

## 3. Presence: Erfassungsmethoden und Arbeitsorte

### 3.1 Einfacher Beacon-Setup

- Im Vordergrund verfügbare iBeacons suchen und mit Name (soweit übertragen), UUID, Major, Minor und RSSI anzeigen; passende OfficeBeacon-Geräte bevorzugt anbieten.
- Registrierung durch Antippen; alternativ manuelle Eingabe der Kennung.
- Individuelle Bezeichnung, Zuordnung zu einem Arbeitsort, Empfangsschwelle, Eintritts-/Austrittstoleranz und Hysterese pro Beacon.
- Bestehende feste OfficeBeacon-Kennung beim Update als Standardprofil übernehmen, statt Nutzende zur erneuten Einrichtung zu zwingen.
- Hintergrundscan nutzt die ausgewählten Beacons. Rechte, Funkausfälle und Unterbrechungen sollen sichtbar nachvollziehbar sein.

### 3.2 Mehrere Zonen, mehrere Arbeitsorte

Ein Arbeitsort kann mehrere Beacons besitzen (z. B. Erdgeschoss, 1. OG, 2. OG). Wechsel zwischen Zonen desselben Orts beenden keine übergeordnete Anwesenheit. Die zeitliche Vereinigung überlappender Empfangsintervalle verhindert Doppelzählung. Bei mehrdeutigem Empfang unterschiedlicher Arbeitsorte muss die App eindeutig zuordnen oder die Unsicherheit sichtbar machen – nicht beide Arbeitszeiten addieren.

Homeoffice ist ein separater Arbeitsort mit eigenem Beacon-Profil. Reduzierte Sendeleistung (ggf. separate Firmware-Konfiguration) und individueller RSSI-Schwellwert können die Zone verkleinern; eine exakte Raumgrenze ist damit nicht garantiert.

```mermaid
flowchart LR
  B1["Büro: EG"] --> O["Büro"]
  B2["Büro: 1. OG"] --> O
  B3["Büro: 2. OG"] --> O
  H["Homeoffice<br/>kleinere Funkzone"] --> HO["Homeoffice"]
  N["NFC / manuell"] --> T["Dienstreise"]
  O --> U["Arbeitszeitkonto<br/>keine Doppelzählung"]
  HO --> U
  T --> U
```

### 3.3 Frei konfigurierbare NFC-Zuordnungen

| Beispiel | Funktion | Aktion |
|---|---|---|
| NFC 1 | Projekt A | Projektwechsel |
| NFC 2 | Projekt B | Projektwechsel |
| NFC 3 | Dienstreise | Start/Stopp |
| NFC 4 | Pause | Start/Stopp |
| NFC 5 | Ende | Arbeitszeit beenden |

Die App registriert geeignete NFC-Tags per Scan. Name, Funktion, Arbeitsort bzw. Projekt und Aktion sind frei zuweisbar. Ein geeignetes vorhandenes Firmenkartenmedium oder ein eigener einfacher Tag kann genutzt werden. Kompatibilität, zuverlässige Tag-Erkennung und OS-Restriktionen müssen auf echten Geräten geprüft werden; geschützte Zutrittsdaten werden nicht benötigt oder kopiert. Ein NFC-Tag ist kein Identitäts- oder Anwesenheitsnachweis. Ein manueller Start/Stopp ohne NFC bleibt möglich.

Jede Buchung gibt klaren visuellen, akustischen oder haptischen Rückhalt (gestartet/beendet/gewechselt). Kurze Mehrfachscans dürfen nicht unbemerkt doppelt buchen. Offene Sessions und vergessene Buchungen werden angezeigt und können korrigiert werden.

### 3.4 Erfassungsmodus und Pausen

- Bestehender First-Seen-/Last-Seen-Modus mit transparent ausgewiesenem, konfigurierbarem Pauschalabzug (kompatibler Standard aus 0.1.3: 45 min ab 360 min Anwesenheit); keine Aussage über tatsächlich genommene Pausen.
- Geplant: Session-Modus mit Start/Ende je Intervall, Empfangslücken, NFC-/manuellen Pausen und Tageswechseln. Längere Unterbrechungen werden nicht als aktive Anwesenheit addiert.
- Tatsächlich erfasste Pausen dürfen nicht nochmals pauschal abgezogen werden. Die Art des Abzugs ist sichtbar. Spätere Änderungen von Parametern verändern nicht stillschweigend historische Daten.
- Fehlende oder mehrdeutige Zeiten können gezielt korrigiert oder ergänzt werden.

### 3.5 Optionale Beacon-Zustandsüberwachung

Verfügbare Batterietelemetrie wird pro Beacon ausgewertet (Prozent, Spannung oder Hersteller-Low-Battery-Flag). Batteriewarnungen sind unabhängig vom Arbeitszeitkonto. Bei geeigneten Beacons erscheint ein kleines Batteriesymbol im Dashboard-Header mit Messwert; Detailstatus je Arbeitsort/Beacon sowie konfigurierbare Warnschwellen (Vorschlag 20 % / 10 %) mit lokaler Benachrichtigung. Keine Anzeige erfundener Ladezustände; ohne Telemetrie bleibt die Funktion ausgeblendet. iBeacon selbst liefert keine Batterieinformation. Passive zusätzliche BLE-Telemetrie hat Vorrang; GATT ist nur eine optionale, zu prüfende Alternative. Keine zusätzlichen Standortrechte. Siehe [Beacon-Zustandsüberwachung](beacon-health.md).

### 3.6 Wiederverwendbare ESP32-iBeacon-Library

Die Beacon-Funktion wird perspektivisch als unabhängige C++-Library (Arduino-ESP32, PlatformIO) aus der Referenzfirmware extrahiert. Damit können vorhandene ESP32-Bilderrahmen, Wetterstationen und andere BLE-fähige Geräte zusätzlich eine stabile Ortsreferenz aussenden. Keine M5Stack-/LED-Abhängigkeit, kein blockierender Hauptloop, konfigurierbare Kennungen und kontrollierte Mitnutzung der BLE-Ressourcen; optionale Batteriedaten nur bei verfügbarer Hardware. Eigenständig versioniertes Spin-off nach Klärung der Lizenz und Verifikation von WLAN/BLE-Koexistenz und Hostintegration. Siehe [Library-Konzept](beacon-library.md).

## 4. Protection: konfigurierbare Warnprofile

| Kategorie / Messgröße | Vorwarnung | Hauptalarm |
|---|---:|---:|
| Büro / geschätzte Nettoarbeitszeit | 9:30 h | 10:00 h |
| Homeoffice / geschätzte Nettoarbeitszeit | 9:30 h | 10:00 h |
| Dienstreise / Reisedauer | 11:30 h | 12:00 h |

Die Werte sind persönliche Standardprofile, keine gesetzliche Freigabe. Für die Dienstreisedauer ist zunächst eine verstrichene Gesamtdauer der Reise vorgesehen; die genaue Abgrenzung von Reisebeginn/-ende und Behandlung von Unterbrechungen ist noch zu vereinbaren. Arbeitszeit innerhalb der Dienstreise wird unabhängig weiter bewertet. Die [Arbeitszeitgrenzen des § 3 ArbZG](https://www.gesetze-im-internet.de/arbzg/__3.html) werden nicht durch ein 12-Stunden-Reiseprofil ersetzt.

Vorwarnung und Hauptalarm sollen separat protokolliert und je Tageskonto bzw. Reise ausgelöst werden. Benachrichtigung, Alarmton und E-Mail sind konfigurierbar. Projektwechsel oder Arbeitsortwechsel dürfen die übergreifende Arbeitszeitwarnung nicht zurücksetzen. Gemischte Arbeitstage zählen nur einmal und die Warnungen orientieren sich an der Gesamtsumme relevanter Arbeitsintervalle.

Weitere geplante Prüfungen: Hinweise bei zu langer ununterbrochener Arbeit, Ruhezeit zwischen Arbeitstagen und durchschnittliche Arbeitszeit über einen Ausgleichszeitraum. Diese erfordern valide Arbeits-/Pausenintervalle und sind keine Rechtskonformitätsbescheinigung. Außerhalb der App geleistete Arbeit kann fehlen.

## 5. Projects: optionale, unabhängige Projektzeiterfassung

Projekte haben eine stabile interne ID und einen frei wählbaren Namen, optional Projekt-/Kundennummer, Kunde, Kostenstelle, Arbeitspaket, Beschreibung und Aktivstatus. NFC-Tags können zur Auswahl eines Projekts dienen; manuelle Projektauswahl bleibt möglich.

Projektwechsel beendet die laufende Projektsession und beginnt die nächste. Das Arbeitszeitkonto und seine Warnungen bleiben unberührt. Standardmäßig ist höchstens ein Projekt aktiv; Zeiten ohne Projektzuordnung sind zulässig. Eine kurze optionale Tätigkeitsbeschreibung lässt sich während oder nach der Buchung erfassen. Texteingabe darf kein Pflichtschritt beim NFC-Wechsel sein.

```mermaid
flowchart TD
  P["NFC: Projekt B / manuelle Auswahl"] --> C{"Projekt bereits aktiv?"}
  C -- Ja --> E["Bisheriges Projektintervall beenden"]
  C -- Nein --> N["Neues Projektintervall starten"]
  E --> N
  N --> X["Projektzeitkonto aktualisieren"]
  A["Arbeitszeitkonto"] -. "läuft unabhängig weiter" .-> X
```

Plausibilitätshinweise bei überlappenden Projektbuchungen, Projektzeiten außerhalb der Arbeitsintervalle, Buchungen während Pausen oder überhöhter Projektzeit. Keine automatische Verkürzung oder Änderung der Arbeitszeit. Nicht zugeordnete Zeit wird separat angezeigt und ist kein Fehler.

## 6. Getrennte Bearbeitung und Änderungshistorie

- Arbeitszeiten korrigieren: Beginn, Ende, Arbeitsort, Pause, Erfassungsart und fehlende Arbeits-/Reiseintervalle.
- Projektzeiten korrigieren: Beginn, Ende, Projektzuordnung, Teilen/Zusammenführen und Tätigkeitsbeschreibung.
- Eine Projektkorrektur ändert niemals das Arbeitszeitkonto oder die Schutzwarnungen. Eine Arbeitszeitkorrektur ändert nicht automatisch Projektdaten; Abweichungen werden als Hinweis angezeigt.
- Bei Korrektur aktualisieren sich Tages-, Wochen- und Monatsstatistik sowie ausschließlich die betroffenen Exporte.
- Historie aus ursprünglichem Wert, neuem Wert, Änderungszeit, optionalem Grund und Erfassungsquelle. Originale Eingaben bleiben nachvollziehbar; dies ist keine Zusicherung manipulationssicherer Protokollierung.
- Ohne Projektmodul bleibt der bisherige Korrekturbutton sichtbar. Bei aktivem Modul getrennte Korrekturbereiche.

## 7. Journal: persönliches Projekttagebuch

Ein Projekt besitzt beliebig viele unabhängige Notizen. Diese können auch ohne laufende Projektbuchung erstellt werden. Ein Bezug zu einem konkreten Zeitintervall ist optional.

| Attribut | Beschreibung |
|---|---|
| Notiz-ID | Stabil und eindeutig |
| Projekt-ID | Zugeordnetes Projekt |
| Zeitstempel | Erstellung und letzte Änderung |
| Titel / Inhalt | Freitext, optional Markdown |
| Kategorie / Tags | Optional: Beobachtung, Frage, Aufgabe, Entscheidung usw. |
| Intervall-ID | Optionaler Bezug zur Zeitbuchung |
| Medium | Text oder Audio |
| Audiodatei | Optional, Originalaufnahme |
| Transkription | Optional, separat bearbeitbarer Text |
| Transkriptionsstatus | Nicht angefordert / ausstehend / verfügbar / Fehler; bei späterer Integration |

```mermaid
flowchart LR
  T["Textnotiz"] --> J["Projekt-Journal"]
  A["Eigene Sprachnotiz<br/>manuell starten/stoppen"] --> L["Lokale Audiodatei"]
  L --> J
  L -. "später optional" .-> X["Lokale oder ausdrücklich<br/>autorisierte Transkription"]
  X --> E["Überprüfen und korrigieren"]
  E --> J
  J -. "optional" .-> D["Dropbox / Markdown-Export"]
```

Audioaufnahme und Transkription sind getrennte Funktionen. Eigene kurze Sprachnotizen sollen offline aufnehmbar sein. Keine heimlichen Besprechungsaufzeichnungen, keine automatische Aufzeichnung beim Projektwechsel. Aufnahmebeginn und -ende müssen deutlich erkennbar sein. Die Dateigröße, Aufnahmeberechtigung, Löschenfunktion und der Fall eines abgebrochenen Mitschnitts sind zu berücksichtigen.

Transkription ist eine spätere Erweiterung. Zunächst können lokal gespeicherte bzw. exportierte Audiodateien auf einem eigenen Rechner (z. B. mit Whisper) verarbeitet und der Notiz der resultierende Text hinzugefügt werden. Eine Cloud-Transkription erfordert eine ausdrückliche Auswahl und Freigabe der Übertragung; kein automatischer Upload sensibler Kunden- oder Unternehmensdaten. Originalaufnahme und bearbeitete Transkription bleiben getrennt.

## 8. Adaptive Oberfläche

Das Dashboard zeigt stets aktuelle App-Version und Buildnummer, automatisch aus den Paketinformationen. Grundansicht: Anwesenheitsstatus, Brutto/Netto, First/Last Seen, Warnschwelle, Woche/Monat, Synchronisation und letzte Tage. Bei mehreren Arbeitsorten ergänzend deren getrennte Zeiten (Büro, Homeoffice, Dienstreise). Weitere Bereiche nur bei entsprechender Konfiguration:

- Projekte: aktives Projekt, Projektdauer, Zuordnung/Abweichung, Projektwechsel und Projektkorrektur.
- Journal: Text- und Audio-Notizen auf Wunsch, Projektverlauf.
- NFC: Registrierung und Funktionszuordnung in den Einstellungen.
- Module lassen sich deaktivieren, ohne bestehende Konfigurationen oder historische Daten zu löschen.
- Ohne Projektkonfiguration kein Projektbereich und keine neuen Projekt-CSV-Dateien. Die einfache Ansicht bleibt erhalten.

## 9. Lokale Datenhaltung und Dropbox-Export

### 9.1 Fachliches Modell (Entwurf)

```mermaid
erDiagram
  WORKPLACE ||--o{ BEACON : has
  WORKPLACE ||--o{ WORK_INTERVAL : records
  PROJECT ||--o{ PROJECT_INTERVAL : records
  PROJECT ||--o{ NOTE : has
  PROJECT_INTERVAL o|--o{ NOTE : optionally_references
  NOTE ||--o| AUDIO : optionally_contains
```

Zeitintervalle besitzen stabile IDs, Quellen (BLE/NFC/manuell), Zeitstempel und Bearbeitungsinformationen. Tages- und Monatssummen werden abgeleitet, nicht als unabhängige Wahrheit gespeichert. Historische Datensätze aus 0.1.3 sind nach Migration weiter lesbar; fehlende Aufteilung bleibt erkennbar und wird nicht erfunden. Zeitzonen und Tageswechsel sind explizit zu berücksichtigen.

### 9.2 Dateistruktur

```text
OfficeBeacon/
├── 2026/
│   ├── OfficeBeacon_2026-12.csv
│   └── OfficeBeacon_Projects_2026-12.csv
└── Projects/
    └── PRJ-001/
        ├── Project.md
        └── Notes/
            ├── 2026-12-22_091500_<id>.md
            ├── 2026-12-22_114200_<id>.m4a
            └── 2026-12-22_114200_<id>.md
```

- Arbeitszeit-Monatsdatei: eine Zeile pro Datum; Beginn/Ende, getrennte Büro-, Homeoffice-, Dienstreise-/Reise- und sonstige Zeiten, Pausenart, Brutto/Netto sowie die Alarmstufen. Sensor-/Arbeitsortdetails und einzelne Intervalle können optional separat exportiert werden. Summen der Arbeitsorte beziehen sich auf zeitlich überschneidungsfreie Intervalle.
- Projekt-Monatsdatei: nur bei Nutzung; Projekt-/Intervall-ID, Datum, Beginn/Ende, Dauer, Tätigkeitsbeschreibung. Freitext korrekt als UTF-8 CSV mit Semikolon-Trennung, escaped Anführungszeichen und Zeilenumbrüchen.
- Markdown-Notizen mit stabilen IDs, separater Audiodatei und Transkription. Audio-Upload nur nach ausdrücklicher Aktivierung; vertrauliche Projektdaten lokal als Standard. Dateinamen aus sicheren IDs statt ungeprüften Projektbezeichnungen.
- Bestehende Monats-CSV-Lösung beibehalten: lokale Daten führend, geänderte Monatsdateien vollständig neu generieren, unveränderte überspringen, UTC-/Lokalzeitbezug klar dokumentieren. Sofortiger Versuch bei Zeitkorrekturen sowie bisherige periodische Synchronisation und Büroverlassen.
- Offline-Daten bleiben lokal; fehlgeschlagene Übertragungen erneut versuchen. Nach Monatswechsel neue Datei; Korrekturen vergangener Monate aktualisieren den richtigen Monat.
- Kein gemeinsamer Dropbox-Zielordner mehrerer Nutzender; derzeit keine Rücksynchronisation oder Mehrgeräte-Zusammenführung. Alte Tagesdateien werden nicht gelöscht. Private Zugangsdaten, personenbezogene Testdaten und Schlüssel bleiben außerhalb des öffentlichen Repositorys.

### 9.3 Nachvollziehbarkeit und bewusste Architekturentscheidung

**Entscheidung:** Die zeitweise diskutierte kryptografische Verkettung und digitale Signatur von Arbeitszeitereignissen werden nicht umgesetzt. Sie könnten unter zusätzlichen Vertrauensannahmen nachträgliche Veränderungen erkennbar machen, aber nicht die inhaltliche Richtigkeit oder Vollständigkeit einer Anwesenheitsbuchung belegen. Externe Vertrauensanker, Schlüsselverwaltung, signierte Nachweisdateien und separate Prüfroutinen würden die persönliche Anwendung wesentlich verkomplizieren, ohne dieses Grundproblem zu lösen.

Stattdessen:

- Zeitdaten, Erfassungsquelle (BLE/NFC/manuell), ursprüngliche Einträge und spätere manuelle Korrekturen verständlich dokumentieren.
- Änderungen mit Zeitstempel und optionalem Korrekturgrund erfassen; betroffene Auswertungen und Monatsdateien aktualisieren.
- Sichtbare Erfassungslücken und erkannte Uhrzeitänderungen als Plausibilitätshinweise ausgeben, soweit technisch zuverlässig möglich.
- CSV als lesbare persönliche Dokumentation optional exportieren; Datenweitergabe bleibt unter Kontrolle der Person.
- Keine Zusicherung einer manipulationssicheren oder automatisch rechtsverbindlichen Erfassung. Beacon-Spoofing, vergessene NFC-Buchungen und Arbeit außerhalb registrierter Zonen bleiben mögliche Grenzen.

Die Änderungshistorie ist eine Nachvollziehbarkeitshilfe, keine unveränderliche Beweiskette. Übliche Sicherheitsmaßnahmen (APK-Signierung, Schutz von Zugangsdaten, TLS und technische Dropbox-Änderungserkennung) bleiben unberührt.

### 9.4 Exchange: anpassbare Berichte und Datenexporte

OfficeBeacon erhebt persönliche Daten auf dem eigenen Smartphone. Das optionale Austauschmodul macht diese Daten für reguläre Arbeitszeit-, Projekt- und ERP-Systeme nutzbar, ohne eine vorgeschriebene betriebliche Schnittstelle vorzutäuschen oder den persönlichen Datenbestand vollständig weiterzugeben. Der bereits vorhandene monatliche Dropbox-Export bleibt getrennt vom manuellen Austausch.

| Exportzweck | Zielumfang 0.2.0 | Weiterentwicklung |
|---|---|---|
| Persönliches Archiv | Monats-CSV, Markdown-Notizen und optional Audio | Optional umfangreichere Archivformate |
| Arbeitszeit-/Tätigkeitsnachweis | Lesbarer, anpassbarer PDF-Bericht | Weitere Layouts nach Bedarf |
| Import in bestehende Systeme | Frei konfigurierbares CSV-Feldmapping | XLSX, JSON, XML und konkrete Anbieterprofile nach Spezifikation |

**Exportprofile:** Mehrere benannte Profile erstellen, speichern, bearbeiten und optional als versionierte JSON-Konfiguration ohne Geheimnisse importieren/exportieren. Ein Unternehmen kann ein Profil bereitstellen; Anwender entscheiden selbst, ob und wann sie es nutzen. Parameter: Datenbereich (Arbeitszeiten/Projekte), Zeitraum, Felder, Reihenfolge, Zielfeldnamen, Kopfzeile, feste Werte (z. B. Personalnummer, Kostenstelle), Datums- und Zeitformat, Minuten/HH:mm/Dezimalstunden, Rundungsregel mit Vorschau, Dezimaltrennzeichen, CSV-Trennzeichen, Kodierung und Zeilenenden. Keine beliebig ausführbaren Vorlagenskripte. Fehlende Pflichtfelder, ungültige Zuordnungen oder nicht darstellbare Werte werden vor dem Export gemeldet. Die fachlichen Originaldaten werden nicht durch Export-Rundung verändert.

| OfficeBeacon-Feld | Beispiel-Zielfeld |
|---|---|
| Datum | WORK_DATE |
| Arbeitsbeginn | START_TIME |
| Arbeitsende | END_TIME |
| Pausenminuten | BREAK_MINUTES |
| Nettoarbeitszeit | WORK_HOURS |
| Projektkennung | PROJECT_ID |
| Tätigkeitsbeschreibung | DESCRIPTION |

Diese Feldnamen sind reine Beispiele, kein validiertes Herstellerformat. Tatsächliche Fremdsystemimporte müssen gegen eine konkrete Schnittstellenspezifikation und einen Testimport geprüft werden. Keine automatische Anbindung oder Behauptung einer generellen ERP-Kompatibilität.

**PDF-Bericht:** Arbeitszeit- und separater Projekttätigkeitsnachweis, Zeitraum, optionale Name-/Firmenangaben, Logo (optional), Personalnummer, Arbeitsorte, Tagesdaten, Brutto/Pause/Netto, Summen, optional Projektübersicht, Soll-/Ist-Vergleich (soweit Sollzeit definiert), Korrekturvermerk und Unterschriftsfelder. Kopf-/Fußzeile und Seitenformat sind anpassbar; mehrseitige Tabellen bleiben lesbar. Keine Behauptung einer rechtsverbindlichen oder manipulationssicheren Bescheinigung.

**Datenschutz und Bedienung:** Vorschau auf die konkreten zu übertragenden Daten, bewusste Freigabe, lokales Speichern oder Teilen mittels Systemdialog. Projektbeschreibungen, Journal, Audio, Sensor-IDs und andere private Metadaten standardmäßig ausgeschlossen; nur bewusst gewählte, zulässige Felder für einen konkreten Zweck. Keine automatische Übermittlung an Arbeitgeber/Kunden. CSV-Quoting, UTF-8 und sicherer Umgang mit tabellenkalkulationsgefährdenden Freitexten berücksichtigen; eine eventuell nötige Sanitierung muss mit dem Importprofil abgestimmt sein. Die angezeigten Berichtssummen müssen aus denselben fachlichen Daten stammen wie das Dashboard.

Exchange ist optional und ändert weder Erfassungszustand noch Arbeitszeitwarnungen. Die Exportlogik verwendet das gemeinsame Rust-Daten-/Reportmodell; plattformnative PDF-Renderer und Systemdialoge übernehmen die Darstellung und Freigabe. Die [Zielarchitektur](target-architecture.md) definiert die Verantwortlichkeiten.

## 10. Entwicklungsreihenfolge und nächster öffentlicher Funktionsrelease

| Zielstand | Schwerpunkt |
|---|---|
| 0.1.4 (Entwicklung) | Rust-Core-/UniFFI-Machbarkeit, native Kotlin-Migration statt Java, Datenmigration, Referenztests und App-Version im Dashboard |
| 0.1.5 (Entwicklung) | Machbarkeitsprüfung standortberechtigungsfreier BLE-Präsenz (Companion Device Manager), Beacon-Suche, optionale Batteriewarnung/Beacon-Zustandsüberwachung, Arbeitsorte/Zonen, Homeoffice, unabhängige Zeitintervalle und migrationsfähiger CSV-Export |
| 0.1.6 (Entwicklung) | NFC-Zuordnungen, manuelle Dienstreisen und Pausen, zweistufige Warnprofile |
| 0.1.7 (Entwicklung) | Optionale Projektzeiten, NFC-Projektwechsel, getrennte Korrekturen und Projekt-CSV |
| 0.1.8 (Entwicklung) | Text- und Audio-Projekttagebuch, Markdown-Export und optionale Audiodateien |
| 0.2.0 (nächster öffentlicher Funktionsrelease) | Konsolidierte Rust-/Kotlin-Architektur, getestete Module einschließlich Exchange (PDF und konfigurierbare CSV-Profile), Datenmigration, Dokumentation und signierter Android-Release; iOS separat nach verifiziertem Build |
| Nachgelagert | Automatische Transkription, weitere Schutzprüfungen, konkrete Fremdsystemprofile und zusätzliche XLSX-/JSON-/XML-Formate, iOS-Funktionsparität je nach Machbarkeit |

Die Zwischenstände 0.1.4–0.1.8 sind interne Entwicklungs-/Integrationsmeilensteine; kein Versprechen, sie einzeln öffentlich bereitzustellen. 0.2.0 ist der nächste geplante öffentliche Funktionsrelease; notwendige Fehlerkorrekturen am Teststand können hiervon getrennt bleiben. Die tatsächliche Plattformumsetzung muss verifiziert werden. Android-Hintergrundbetrieb, NFC-Erkennung und Audioaufnahme dürfen nicht mit einer pauschalen Funktionsgarantie gleichgesetzt werden. iOS hat eigene technische und organisatorische Voraussetzungen; der vorliegende Prototyp ist keine veröffentlichungsfähige App.

**Paralleler Embedded-Nebenstrang ab 0.1.5:** machbare Extraktion einer eigenen ESP32-iBeacon-Library mit Minimal- und Integrationsbeispielen; unabhängige Versionierung und Veröffentlichung erst nach Lizenzklärung und Tests.

## 11. Vorläufige Akzeptanzkriterien

| ID | Prüfung |
|---|---|
| AC-01 | Bestehende 0.1.3-Daten und Dropbox-Konfiguration bleiben beim regulär signierten Update erhalten; die Versionsanzeige entspricht dem Build. |
| AC-02 | Ohne Projekte bleibt die einfache Oberfläche; es wird keine neue Projekt-CSV erzeugt. |
| AC-03 | Zwei gleichzeitig empfangene Beacons eines Orts zählen nur einmal; Wechsel zwischen Stockwerken unterbricht das Konto nicht. |
| AC-04 | Homeoffice und Büro sind getrennt auswertbar; Überschneidungen werden nicht doppelt gezählt. |
| AC-05 | NFC-Buchung und manuelle Alternative erzeugen dieselben fachlichen Session-Ereignisse; Doppelscans und offene Sessions werden behandelt. |
| AC-06 | Arbeitszeit-Warnung bei 9:30/10 und Reisewarnung bei 11:30/12 bleiben unabhängig; Projektwechsel setzt keine zurück. |
| AC-07 | Tatsächlich erfasste Pausen werden nicht doppelt abgezogen. |
| AC-08 | Projektkorrektur verändert keine Arbeitszeit; Arbeitszeitkorrektur ändert Projektbuchungen nicht stillschweigend. |
| AC-09 | Monatsdatei nach historischer Korrektur aktualisiert nur betroffene Monate und erhält andere Tagesdaten. |
| AC-10 | Projekt-CSV exportiert freie Texte inklusive Umlaute, Anführungszeichen, Semikolon und Zeilenumbrüchen korrekt. |
| AC-11 | Ein Projekt erlaubt mehrere Text-/Audionotizen ohne aktive Buchung; Originalaufnahme und Transkription bleiben getrennt. |
| AC-12 | Offline-Audioaufnahme und lokale Speicherung funktionieren; ohne ausdrückliche Freigabe kein Audio-/Transkriptionsupload. |
| AC-13 | Hintergrundbetrieb, Berechtigungsentzug, Ausschalten von Bluetooth und App-Neustart werden auf einem realen Android-Gerät geprüft. |
| AC-14 | Alle Release-Binaries werden geprüft, versioniert und mit unverändertem Update-Schlüssel signiert. iOS nur nach eigenständigem verifiziertem Build und Gerätetest freigeben. |
| AC-15 | Eine manuelle Zeitkorrektur erhält den ursprünglichen Wert in der Änderungshistorie, dokumentiert Änderungszeitpunkt und optionalen Grund und aktualisiert die betroffenen Auswertungen. |
| AC-16 | Erfassungslücken und erkannte Uhrzeitsprünge werden nach technischer Machbarkeit als Plausibilitätshinweise angezeigt, nicht als vollständiger Nachweis ausgegeben. |
| AC-17 | Persönlicher Export erfolgt ausschließlich unter Kontrolle des Nutzers, ohne automatische Arbeitgeberübermittlung. |
| AC-18 | Arbeitszeit- und Projekt-CSV können durch getrennte Profile mit Feldreihenfolge, Zielfeldnamen, festen Werten und Zeit-/Datumsformat konfiguriert werden; Vorschau und Datei stimmen überein. |
| AC-19 | PDF-Arbeitszeit- und Projektnachweise sind bei mehreren Seiten vollständig lesbar, korrekt summiert und enthalten nur bewusst ausgewählte Daten. |
| AC-20 | Exportprofil kann ohne Zugangsdaten portabel ausgetauscht werden. Ungültige Mappings werden vor der Dateierstellung gemeldet. |
| AC-21 | Export verändert weder Originalbuchungen noch Warnzustand; Rundung und Feldfilter gelten ausschließlich für die Exportdatei. |
| AC-22 | Android-APK 0.2.0 nutzt den gemeinsamen Rust-Core und nativen Kotlin-Anwendungscode statt eigener Java-Fachlogik. Eine Referenztestreihe verifiziert dieselben Fachregeln wie der bisherige Teststand. |
| AC-23 | Migration und in-place Update von 0.1.3 werden mit bestehenden Zeitdaten, Berechnungsparametern, Alarmflags und Dropbox-Konfiguration erfolgreich getestet; keine Daten gehen verloren oder werden dupliziert. |
| AC-24 | Gemeinsamer Rust-Core und generierte Schnittstellen sind getrennt von Plattformhardware testbar; Android und iOS rufen dieselbe Fachlogik auf. iOS-Freigabe erst nach vollständiger eigener Prüfung. |
| AC-25 | Android-Zielbuild ohne Standortberechtigungen im Manifest und ohne Standort-Laufzeitdialog; keine GPS-Abfrage. Technische Eignung der Beacon-Präsenz über CDM einschließlich Hintergrundbetrieb, Ereignislatenz und Mehrfachbeacons auf realer Hardware geprüft. Bei Nichterfüllung Defizit offenhalten und keine standortberechtigungsfreie BLE-Erfassung behaupten. |
| AC-26 | Optionale Rechte nur für bewusst genutzte Funktionen; verweigerte Rechte führen zu transparenten Einschränkungen, nicht zu erfundenen Zeitdaten. iOS separat verifizieren. |
| AC-27 | Unterstützte, eindeutig zugeordnete Batterietelemetrie zeigt pro Beacon gültige Werte und löst konfigurierbare, nicht wiederholte lokale Warnungen aus; bei unbekannten/veralteten Daten eindeutiger Status ohne erfundene Prozentwerte. USB- und andere Beacons ohne Telemetrie bleiben uneingeschränkt nutzbar; kein Einfluss auf Zeitberechnung, keine zusätzlichen Standortrechte. |
| AC-28 | Wiederverwendbare iBeacon-Library ohne ATOM-/LED-Abhängigkeit: identische Präsenzkennung, Host-Projekt und WLAN-Betrieb bleiben funktionsfähig, Start/Stop und BLE-Ressourcenbesitz geprüft; separate Library-Lizenz, Version und Beispiele vor Veröffentlichung. |

## 12. Noch zu klärende Entwurfsentscheidungen

- Behandlung von Reiseunterbrechungen und Abgrenzung zwischen Reisedauer und arbeitszeitrelevanter Reisezeit.
- Automatische Zuordnung bei überlappenden Arbeitsorten, Einstellungen und Kalibrierung pro Beacon.
- Format und Migrationsstrategie für die neuen CSV-Spalten; genaue Behandlung von Tages-/Zeitzonenübergängen.
- SQLite-Schema, Backups/Wiederherstellung, UniFFI-Integrationsprüfung, tatsächliche Migration und optionaler Konfigurationsexport/-import.
- Detaillierte PDF-Vorlagen, Exportprofil-Schema, konkrete Zielsystem-Spezifikationen, Rundung und Datenminimierung.
- CDM-Machbarkeit mit bestehendem iBeacon, stabiler Identität, mehreren Arbeitsorten, Zeitgenauigkeit und iOS-Alternativen; siehe [Berechtigungskonzept](permissions.md).
- Unterstützte Batterietelemetrieformate, Zuordnung und Empfang unter CDM/iOS, gerätespezifische Schwellen bei Spannungsdaten.
- NFC- und Audio-Berechtigungen je Plattform, Format und maximale Länge von Audioaufnahmen.
- Verfahren zur späteren Transkription, Löschung und Exportfreigabe für sensible Projekte.
- Umfang der einfachen Änderungshistorie und rechtlich-organisatorische Eignung für konkrete Nachweiszwecke.
- Lizenz des öffentlich vorgesehenen Repositorys und realistische iOS-Releaseplanung.

Weitere Funktionen sollen erst auf Basis der praktischen Nutzung priorisiert werden.
