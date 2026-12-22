# OfficeBeacon 0.2.0 – Zielkonzept und Entwicklungsplan

**Status: vorläufiges Zielkonzept, noch nicht implementiert.** Der verfügbare Android-Teststand bleibt 0.1.3 (Build 4). Der iOS-Prototyp ist experimentell und nicht kompiliert. Die folgenden Funktionsbeschreibungen sind Anforderungen bzw. Entwurfsentscheidungen; sie sind keine Zusicherung über den derzeitigen Funktionsumfang.

## 1. Zweck und Leitprinzipien

OfficeBeacon soll Beschäftigte beim persönlichen Arbeitsschutz und bei der Dokumentation ihrer Anwesenheits-, Arbeits- und optionalen Projektzeiten unterstützen. Der Ausgangspunkt sind die Schutzziele des [Arbeitsschutzgesetzes](https://www.gesetze-im-internet.de/arbschg/__1.html) und [Arbeitszeitgesetzes](https://www.gesetze-im-internet.de/arbzg/). Die Anwendung dient der Prävention überlanger Arbeitszeiten und nicht der Kontrolle der Arbeitsleistung.

- Freiwillige, selbstbestimmte Nutzung auf dem eigenen Smartphone, lokale Datenhoheit und keine zentrale Mitarbeiterüberwachung. Keine automatische Arbeitgeberübermittlung. Bei einem betrieblichen Rollout oder Arbeitgeberzugriff sind Mitbestimmung und Datenschutz im Einzelfall zu prüfen; siehe [Projektbeschreibung](../README.md#eigenes-smartphone-eigene-daten).
- Gemeinsame Infrastruktur (ein Beacon für viele Mobiltelefone), aber individuelle Zeitdaten. Kein Beacon muss die Identität seiner Empfänger kennen.
- Keine Kopplung an Home Assistant, Node-RED oder einen Projektserver.
- Möglichst automatische Erfassung und diskreter Hintergrundbetrieb innerhalb der Betriebssystemgrenzen.
- Optionale Funktionen erscheinen nur bei aktivierter bzw. vorhandener Konfiguration. Die bisherige einfache Zeiterfassung bleibt als Standard erhalten.
- Manuelle Korrekturen sind ein regulärer Bestandteil des Systems, nicht ein Ausnahmefall.
- Anwesenheit, tatsächliche Arbeitszeit, Reisezeit, Projektzeit und Pausen sind fachlich unterschiedliche Größen. Die App darf keine Arbeitsleistung oder rechtskonforme Arbeitszeit aus bloßer Funkanwesenheit ableiten.

## 2. Systemarchitektur: vier Module

| Modul | Aufgabe | Aktivierung |
|---|---|---|
| Presence | Anwesenheit, Arbeitsorte, Zeitintervalle, Korrekturen | Grundfunktion |
| Protection | Persönliche Warnprofile, Pausen- und Ruhezeithinweise | Konfigurierbar, standardmäßig aktiv |
| Projects | Unabhängige Projektintervalle, Projektwechsel und Tätigkeitsbeschreibungen | Nur bei Projektkonfiguration und Aktivierung |
| Journal | Beliebig viele Text- und Audio-Projektnotizen, spätere Transkription | Optional pro Nutzung |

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
  W --> T["Lokaler Alarm / optionale E-Mail"]
```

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

### 9.3 Nachweismodus: manipulationsanzeigendes Ereignisprotokoll (geplant)

Ziel ist eine nachvollziehbare persönliche Dokumentation, die bei Bedarf als ergänzender Nachweis vorgelegt und unabhängig technisch überprüft werden kann. Der Nachweismodus darf das Recht auf Korrektur von fehlerhaften Daten nicht aufheben oder eine zentrale Arbeitgeberkontrolle einführen.

- Erfassungen, Start/Stopp, Pausen, relevante Einstellungen, Zeitkorrekturen und erkannte Uhrzeitänderungen werden als fortlaufende, eindeutig nummerierte Ereignisse mit Quelle und Zeitinformation dokumentiert.
- Änderungen erfolgen fachlich durch neue Korrekturereignisse mit Verweis auf den ursprünglichen Eintrag, nicht durch stilles Überschreiben des Ereignisverlaufs.
- Vorgesehen ist eine deterministische Serialisierung, kryptografische Hash-Verkettung (z. B. SHA-256) und digitale Signaturen mit individuellem, möglichst hardwaregeschütztem Geräteschlüssel. Der private Schlüssel verbleibt im Betriebssystem-Schlüsselspeicher und wird nicht in Dropbox oder Git abgelegt.
- Gerätezeit, Zeitzone, monotone Zeitbasis soweit verfügbar sowie Neustart-/Datenlückenindikatoren helfen, Zeitänderungen und Unterbrechungen sichtbar zu machen. Eine verlässliche absolute Uhrzeit ist damit allein nicht garantiert.
- Ein optionaler Nachweisexport enthält Ereignisprotokoll bzw. erforderliche Projekt-/Arbeitszeitdaten, Prüfmanifest mit Dateihashes, Kettenstand, Signatur, öffentlichem Schlüssel bzw. dessen Fingerabdruck, Softwareversion und Prüfanleitung. Die gewöhnliche überschreibbare Monats-CSV bleibt eine lesbare Auswertung; alte signierte Nachweisstände werden nicht still durch korrigierte ersetzt.
- Eine lokale, unabhängige Prüfroutine soll geänderte Einträge, fehlende Ereignisse innerhalb einer Kette, inkonsistente Signaturen und falsche Exportdateihashes erkennen.
- Eine selbstverwaltete Hash-Kette kann ohne extern bekannten Prüfwert vollständig neu begonnen, gekürzt oder ersetzt werden. Deshalb ist ein optionaler, vom Nutzer separat verwahrter oder extern vertrauenswürdig zeitverankerter Prüfwert für belastbarere Nachweise vorzusehen. Ein externer Dienst ist keine Voraussetzung für die normale Nutzung; keine automatische Weitergabe an Dritte.
- Schlüsselwechsel, Gerätewechsel, Neuinstallation, Datenverlust, bewusste Löschung und nicht lückenlose Erfassung bleiben transparent. Der Nutzer behält Kontrolle über Aufbewahrung, Export und Löschung.

**Grenze des Nachweises:** Die Unverändertheit eines einmal signierten Datensatzes ist nicht mit der Wahrheit oder Vollständigkeit des Erfassungsereignisses gleichzusetzen. iBeacon-Kennungen können nachgebildet, NFC-Sessions vergessen und tatsächliche Arbeit außerhalb der registrierten Orte geleistet werden. Auf manipulierten oder kompromittierten Geräten ist auch die vertrauenswürdige Erzeugung von Ereignissen eingeschränkt. Eine digitale Signatur ist kein automatischer Beweis der arbeitsrechtlichen Anerkennung. Die Eignung eines freiwillig weitergegebenen Nachweises und die betriebliche Nutzung sind organisatorisch und rechtlich getrennt zu bewerten.

## 10. Entwicklungsreihenfolge (Vorschlag, keine zugesagten Releases)

| Zielstand | Schwerpunkt |
|---|---|
| 0.1.4 | App-Version im Dashboard, Beacon-Suche, Registrierung und Mehrfachkonfiguration |
| 0.1.5 | Arbeitsorte/Zonen, Homeoffice, unabhängige Zeitintervalle und migrationsfähiger CSV-Export |
| 0.1.6 | NFC-Zuordnungen, manuelle Dienstreisen und Pausen, zweistufige Warnprofile |
| 0.1.7 | Optionale Projektzeiten, NFC-Projektwechsel, getrennte Korrekturen und Projekt-CSV |
| 0.1.8 | Text- und Audio-Projekttagebuch, Markdown-Export und optionale Audiodateien |
| 0.1.9 | Ereignisprotokoll, Nachweismodus, signierte Exporte und Prüfroutine |
| 0.2.0 | Konsolidierte, getestete Module, Datenmigration, Dokumentation und Release |
| Nachgelagert | Automatische Transkription, weitere Schutzprüfungen, iOS-Funktionsparität je nach Machbarkeit |

Die tatsächliche Plattformumsetzung muss verifiziert werden. Android-Hintergrundbetrieb, NFC-Erkennung und Audioaufnahme dürfen nicht mit einer pauschalen Funktionsgarantie gleichgesetzt werden. iOS hat eigene technische und organisatorische Voraussetzungen; der vorliegende Prototyp ist keine veröffentlichungsfähige App.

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
| AC-15 | Änderungen an einer exportierten Datei oder einem verketteten Ereignis lösen einen Prüffehler aus. Eine legitime Korrektur erzeugt ein nachvollziehbares Folgeereignis und einen neuen signierten Nachweisstand. |
| AC-16 | Schlüsselwechsel, Erfassungslücken und Uhrzeitsprünge bleiben sichtbar; eine fehlende externe Verankerung wird nicht als vollständiger Nachweis ausgegeben. |
| AC-17 | Nachweisexport erfolgt ausschließlich unter Kontrolle des Nutzers, ohne automatische Arbeitgeberübermittlung. |

## 12. Noch zu klärende Entwurfsentscheidungen

- Behandlung von Reiseunterbrechungen und Abgrenzung zwischen Reisedauer und arbeitszeitrelevanter Reisezeit.
- Automatische Zuordnung bei überlappenden Arbeitsorten, Einstellungen und Kalibrierung pro Beacon.
- Format und Migrationsstrategie für die neuen CSV-Spalten; genaue Behandlung von Tages-/Zeitzonenübergängen.
- Datenbanktechnologie, Backup/Wiederherstellung und optionaler Konfigurationsexport/-import.
- NFC- und Audio-Berechtigungen je Plattform, Format und maximale Länge von Audioaufnahmen.
- Verfahren zur späteren Transkription, Löschung und Exportfreigabe für sensible Projekte.
- Bedrohungsmodell, Signatur-/Schlüssellebenszyklus, optionaler Vertrauensanker und rechtlich-organisatorische Eignung für konkrete Nachweiszwecke.
- Lizenz des öffentlich vorgesehenen Repositorys und realistische iOS-Releaseplanung.

Weitere Funktionen sollen erst auf Basis der praktischen Nutzung priorisiert werden.
