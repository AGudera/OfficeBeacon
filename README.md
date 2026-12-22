# OfficeBeacon

**Arbeitsschutz im Alltag – persönliche, BLE-basierte Anwesenheitserfassung und Arbeitszeitwarnung.**

OfficeBeacon ist ein kleiner Zeitgeber für das Büro – kein GPS-Tracker, keine zentrale Mitarbeiterüberwachung und keine Stempeluhr, die einen Server benötigt. Ein stationärer ESP32 sendet regelmäßig eine iBeacon-Kennung aus. Das eigene Smartphone erkennt diese Kennung und erfasst lokal den ersten und letzten Empfang eines Kalendertags. Die Zeitmessung erfolgt also am Smartphone, nicht am ESP32.

Ursprünglich entstand das Projekt, um die eigene Anwesenheit im Büro möglichst unaufdringlich aufzuzeichnen und rechtzeitig an den Feierabend erinnert zu werden. Es benötigt weder Home Assistant noch Node-RED oder eine externe Automatisierungs-App.

## Motivation: Arbeitsschutz statt Mitarbeiterüberwachung

Der Kerngedanke von OfficeBeacon ist nicht die Optimierung der Arbeitsleistung oder die Kontrolle von Mitarbeitenden, sondern der **präventive Schutz vor überlangen Arbeitszeiten**. Arbeitszeitgrenzen, Pausen und ausreichende Erholungszeiten sind keine bloßen administrativen Vorgaben. Sie dienen dem Schutz der Gesundheit und der Sicherheit der Beschäftigten. Gerade im Büro und im Homeoffice können klare zeitliche Grenzen im Arbeitsalltag leicht aus dem Blick geraten.

Das Projekt orientiert sich daher an den Schutzzielen des deutschen [Arbeitsschutzgesetzes (ArbSchG), § 1](https://www.gesetze-im-internet.de/arbschg/__1.html), und insbesondere des [Arbeitszeitgesetzes (ArbZG), § 1](https://www.gesetze-im-internet.de/arbzg/__1.html). Dazu gehören im gesetzlichen Regelfall:

| Schutzziel | Gesetzliche Grundlage | Bezug zu OfficeBeacon |
|---|---|---|
| Begrenzung der werktäglichen Arbeitszeit | [§ 3 ArbZG](https://www.gesetze-im-internet.de/arbzg/__3.html): grundsätzlich 8 Stunden, Verlängerung bis 10 Stunden unter Ausgleichsbedingung | Persönliche, konfigurierbare Vorwarnung, standardmäßig bei 9:30 Stunden geschätzter Netto-Anwesenheit |
| Erholung während der Arbeit | [§ 4 ArbZG](https://www.gesetze-im-internet.de/arbzg/__4.html): mindestens 30 Minuten bei mehr als 6 bis 9 Stunden Arbeitszeit, 45 Minuten bei mehr als 9 Stunden; maximal 6 Stunden ununterbrochen | Derzeit konfigurierbarer pauschaler Abzug als Rechenhilfe, keine Messung tatsächlicher Pausen |
| Erholung zwischen Arbeitstagen | [§ 5 ArbZG](https://www.gesetze-im-internet.de/arbzg/__5.html): grundsätzlich 11 Stunden ununterbrochene Ruhezeit | Prüfung und Vorwarnung als mögliche zukünftige Funktion; derzeit nicht implementiert |

OfficeBeacon soll rechtzeitig dazu anregen, die eigene Arbeitsbelastung zu reflektieren und gegebenenfalls Feierabend zu machen. Die Warnschwelle von 9:30 Stunden ist eine bewusst gewählte Vorwarnung, keine gesetzliche Arbeitszeitgrenze. Die geltenden Ausnahmen, abweichenden Regelungen und Ausgleichszeiträume werden von der App derzeit nicht ausgewertet.

**Abgrenzung:** Anwesenheit ist nicht automatisch Arbeitszeit. Ein iBeacon erkennt weder tatsächlich erbrachte Arbeit noch die Einhaltung einer Ruhepause. Ein pauschaler Abzug von 45 Minuten belegt keine tatsächlich gewährte oder genommene Pause. Auch Arbeitszeiten außerhalb der Funkreichweite, bei anderen Arbeitgebern oder bei nicht erfasstem Homeoffice können fehlen. Die aktuelle Version ist daher eine persönliche Präventions- und Erinnerungshilfe, kein vollständiger arbeitsrechtlicher Konformitätsnachweis und kein Ersatz für die arbeitgeberseitigen Pflichten zur Arbeitszeiterfassung und zum Arbeitsschutz.

Das technische Prinzip ist bewusst dezentral: Der Beacon liefert lediglich eine Ortsreferenz; persönliche Zeitdaten und Warnungen werden auf dem Smartphone der jeweiligen Person verarbeitet. Freiwillige, selbstbestimmte Nutzung und persönliche Datenhoheit stehen im Vordergrund.

## Eigenes Smartphone, eigene Daten

OfficeBeacon ist ausdrücklich zur freiwilligen persönlichen Nutzung auf dem **eigenen, vorzugsweise privaten Smartphone** der Beschäftigten konzipiert. Das Gerät ist das persönliche Zeitkonto. Ein gemeinsam genutzter Beacon kennt weder die Identität seiner Empfänger noch deren Anwesenheits- und Projektzeiten. Es gibt keine zentrale Arbeitgeberansicht und keine automatische Übermittlung von Zeitdaten an einen Arbeitgeber. Ein optionaler persönlicher Dropbox-Export oder eine bewusst eingerichtete E-Mail-Funktion dient zunächst dem Anwender selbst.

Die private, eigeninitiierte Nutzung ohne Arbeitgeberzugriff ist grundsätzlich anders zu beurteilen als die betriebliche Einführung eines Überwachungssystems. Das Eigentum am Smartphone allein schließt jedoch Mitbestimmungs- oder Datenschutzpflichten nicht aus. Wird OfficeBeacon betrieblich vorgegeben, werden Daten für Arbeitgeberzwecke ausgewertet oder in betriebliche Systeme übernommen, ist der konkrete Einsatz unter anderem im Hinblick auf [§ 87 BetrVG](https://www.gesetze-im-internet.de/betrvg/__87.html) und die datenschutzrechtlichen Anforderungen zu prüfen.

Die Beschäftigten sollen selbst entscheiden, ob sie eine Arbeitszeitdokumentation an Dritte weitergeben. Bei vertraulichen Projektinhalten bleiben betriebliche Vertraulichkeits- und Datenschutzvorgaben maßgeblich. Eine mögliche Delegation der Aufzeichnung entbindet den Arbeitgeber nicht von seiner Arbeitsschutzverantwortung (siehe [BMAS: Fragen und Antworten zur Arbeitszeiterfassung](https://www.bmas.de/DE/Arbeit/Arbeitsrecht/Arbeitnehmerrechte/Regelungen-zur-Arbeitszeit/Fragen-und-Antworten/faq-arbeitszeiterfassung.html)).

### Nachvollziehbarkeit statt aufwendiger Kryptografie

Im Zuge der Konzeptentwicklung wurde erwogen, Zeitbuchungen kryptografisch zu verketten und Exporte digital zu signieren, um Manipulationen nachträglich erkennbar zu machen. Dieser Ansatz wird bewusst nicht weiterverfolgt: Er würde die lokale Anwendung um Schlüsselverwaltung, Prüfsoftware und zusätzliche Vertrauensannahmen erweitern, ohne die entscheidende fachliche Frage zu lösen, ob ein erfasster Zeitraum tatsächlich Arbeitszeit war. Eine vorgetäuschte Beacon-Kennung, vergessene Buchungen oder unvollständige Angaben wären auch mit einer Signatur nicht ausgeschlossen.

Stattdessen setzt das Zielkonzept auf verständliche Zeitdaten, transparente Erfassungsquellen und eine einfache Änderungshistorie, in der ursprüngliche Einträge und nachträgliche Korrekturen nachvollziehbar bleiben. Die freiwillig weitergegebene Dokumentation kann als ergänzender persönlicher Nachweis dienen; ihre Eignung im konkreten Fall ist gesondert zu beurteilen. Sie wird nicht als manipulationssicher oder als automatischer Beleg tatsächlicher Arbeit bezeichnet. Die bestehende APK-Signatur, der Schutz lokaler Zugangsdaten und die technische Änderungserkennung für Dropbox bleiben davon unberührt.

## Komponenten und Stand

| Komponente | Version | Status / Download |
|---|---|---|
| [Beacon (ESP32)](beacon/) | 0.1.0-heart | [Flash-Image](beacon/firmware/OfficeBeacon-heart.bin), auf M5Stack Atom Matrix erprobt |
| [Android](android/) | 0.1.3 (Build 4) | [Signierte APK](android/releases/OfficeBeacon-0.1.3.apk), Android 12+ |
| [Android Kotlin/Rust](android-kotlin/) | 0.1.4-dev (Build 5) | [ARM64-Test-APK](android-kotlin/releases/OfficeBeacon-0.1.4-dev.apk), noch kein Gerätetest |
| [iOS](ios/) | 0.1.0-dev | Experimenteller SwiftUI/CoreLocation-Prototyp; noch kein verifiziertes iOS-Build |

## Aktiver Entwicklungsstand 0.1.4-dev

Die [Android-Migrations-App](android-kotlin/) ist vollständig in Kotlin implementiert und verwendet den [Rust-Core](core/) über UniFFI für Berechnung, SQLite-Datenhaltung, Monats-CSV und Korrekturen. Der native Hintergrunddienst und Cloud-Adapter sind eingebunden. 19 Rust-Tests sind erfolgreich; die ARM64-Zielbibliothek und die signierte Build-5-Test-APK sind erstellt. Der alte Java-Teststand 0.1.3 bleibt als bisheriger Referenzstand verfügbar. **Vor einem Update CSV sichern, Dropbox synchronisieren und Erfassung stoppen.** Die Migration auf einem realen Smartphone und die Regression von BLE, Alarm und Cloud sind noch nicht verifiziert. Der nächste öffentliche Funktionsrelease bleibt 0.2.0.

## Ausblick: OfficeBeacon 0.2.0 (Zielkonzept)

Der derzeitige Teststand bleibt bewusst eine einfache persönliche Anwesenheitserfassung. Für eine erste konsolidierte Version 0.2.0 ist der modulare Ausbau geplant:

| Modul | Geplanter Funktionsumfang |
|---|---|
| Presence | Freie Beacon-Suche, mehrere Arbeitsorte und Erfassungszonen, NFC für Dienstreisen sowie manuelle Zeitintervalle |
| Protection | Konfigurierbare zweistufige Arbeitszeit- und Dienstreisewarnungen; übergreifendes Zeitkonto, Pausen- und Ruhezeithinweise |
| Projects (optional) | Frei konfigurierbare NFC-Projektwechsel, unabhängige Projektzeiten, Tätigkeitsbeschreibungen und separate Korrekturen |
| Journal (optional) | Beliebig viele Text- und Sprachnotizen je Projekt, Markdown-Export und spätere Transkription |
| Exchange (optional) | Anpassbare PDF-Arbeitszeit-/Tätigkeitsnachweise und frei konfigurierbarer CSV-Export für Importe in bestehende Systeme |

**Zielarchitektur:** Für den nächsten öffentlichen Funktionsrelease 0.2.0 wird ein gemeinsamer Rust-Kern mit nativer Kotlin-App (statt Java) und einer Swift-/SwiftUI-Anbindung für iOS geplant. Die erprobte ESP32-Firmware bleibt in C++. Der Rust-Kern bündelt die Fachlogik und das gemeinsame Daten-/Exportmodell; Bluetooth, NFC, Audio und die Betriebssystemintegration bleiben in den nativen Plattformadaptern. Die technische Integration, Datenmigration und tatsächliche Plattformfreigabe sind noch zu verifizieren. Siehe [Zielarchitektur und Migrationsentscheidung](docs/target-architecture.md).

Exchange ergänzt die normale Monats-CSV-Sicherung um benannte Exportprofile mit Feldzuordnung, Zielfeldnamen, Datums-/Zeitformat, Vorschau und manueller Freigabe. PDF und konfigurierbare CSV sind im Zielrelease vorgesehen; spezielle Anbieterformate werden erst anhand realer Importspezifikationen geprüft. Persönliche Notizen und Audioinhalte bleiben standardmäßig von Arbeitgeber- und Kundenausgaben ausgeschlossen.

Ohne aktivierte Projektfunktionen bleibt die bisherige einfache Zeiterfassungsansicht erhalten. Das Dashboard soll die aktuelle Version und Buildnummer anzeigen. Die Arbeitszeit bleibt die führende Größe für den Arbeitsschutz; Projektwechsel ändern sie nicht.

**[Zielkonzept 0.2.0: Anforderungen, Architektur, Datenmodell, Roadmap und Akzeptanzkriterien](docs/concept-0.2.0.md)**

Alle dort beschriebenen Erweiterungen sind geplant, nicht Bestandteil der verfügbaren APK 0.1.3.

### Optionale Batterie- und Beacon-Zustandsüberwachung (geplant)

Bei batteriebetriebenen Beacons soll OfficeBeacon – soweit der jeweilige Beacon verwertbare Batteriedaten liefert – den Ladezustand bzw. die Batteriespannung anzeigen und vor einer erschöpften Batterie warnen. Das iBeacon-Signal selbst enthält kein standardisiertes Batteriefeld; nutzbar sind zusätzliche BLE-Telemetriedaten (z. B. Eddystone-TLM), dokumentierte Herstellerdaten oder der optionale Bluetooth Battery Service. Vorgesehen sind ein dezentes Batteriesymbol im Dashboard-Header, Status je Beacon und konfigurierbare Warnschwellen. Die USB-versorgte aktuelle ESP32-Firmware benötigt diese Funktion nicht. Fehlende Batteriedaten beeinträchtigen die Zeiterfassung nicht; eine Funkunterbrechung wird nicht automatisch als leere Batterie interpretiert. Siehe [Konzept zur Beacon-Zustandsüberwachung](docs/beacon-health.md). Noch nicht implementiert.

### Wiederverwendbare ESP32-Library (geplanter Spin-off)

Auch bestehende BLE-fähige ESP32-Projekte – etwa Bilderrahmen, Wetterstationen oder Raumluftsensoren – sollen neben ihrer eigentlichen Aufgabe als OfficeBeacon dienen können. Dafür wird die reine iBeacon-Funktion perspektivisch als eigenständige C++-Library aus der ATOM-Matrix-Firmware extrahiert, ohne LED-, Display- oder Sensorabhängigkeiten. Die Host-Anwendung behält Kontrolle über BLE-Ressourcen und Lebenszyklus. Geplant ist ein unabhängig versioniertes Library-Teilprojekt (kein Fork der gesamten Smartphone-App). Keine neue Hardware erforderlich, sofern ein geeigneter ESP32 bereits vorhanden ist und die Koexistenz verifiziert wurde. Siehe [Library-Konzept](docs/beacon-library.md). Noch nicht implementiert oder als separates Repository veröffentlicht.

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

## Ein Beacon für viele Mitarbeitende

**Ein einziger OfficeBeacon kann als gemeinsamer Anwesenheitszeitgeber für eine grundsätzlich beliebige Zahl von Mitarbeitenden dienen.** Der ESP32 sendet dieselbe iBeacon-Kennung per verbindungslosem BLE-Advertising an alle empfangsbereiten Smartphones in Funkreichweite (One-to-many-Broadcast). Es gibt keine Kopplung, keine Anmeldung am Beacon und keine feste Anzahl von Verbindungsplätzen. Der Beacon übermittelt dabei keine Uhrzeit: Jedes Smartphone verwendet seine eigene Uhr und führt unabhängig seine persönliche Anwesenheitserfassung.

```mermaid
flowchart LR
  B["Ein OfficeBeacon<br/>gemeinsame iBeacon-Kennung"]
  B -. "BLE Broadcast" .-> A["Smartphone A<br/>eigene Zeitdaten"]
  B -. "BLE Broadcast" .-> C["Smartphone B<br/>eigene Zeitdaten"]
  B -. "BLE Broadcast" .-> D["Smartphone N<br/>eigene Zeitdaten"]
  A --> X["Persönlicher Export A"]
  C --> Y["Persönlicher Export B"]
  D --> Z["Persönlicher Export N"]
```

Die Zahl der Empfangsgeräte ist durch das Verbindungsmodell nicht begrenzt; eine garantierte Teilnehmerzahl oder Empfangsqualität unter hoher Funklast wurde allerdings nicht getestet. Reichweite, Gebäudestruktur, Störungen und die Hintergrundrestriktionen der Smartphones bleiben maßgeblich. Alle Mitarbeitenden verwenden dieselbe Beacon-Kennung, jedoch ihre eigenen Geräte, Einstellungen und Zeitdaten. Der Beacon weiß nicht, wer ihn empfängt, und speichert keine Anwesenheitsdaten.

Bei optionalem Dropbox-Export müssen die Mitarbeitenden **getrennte Dropbox-Konten oder getrennte App-Ordner** verwenden. Die Android-App überschreibt Monatsdateien anhand ihres Datums und führt derzeit keine Daten mehrerer Smartphones zusammen. Ein gemeinsamer Dropbox-Zielordner würde zu gegenseitigem Überschreiben führen. Die Nutzung eines gemeinsamen Funk-Beacons ist damit ausdrücklich nicht gleichbedeutend mit einer zentralen betrieblichen Zeiterfassung.

Technischer Hintergrund: [Bluetooth SIG, Bluetooth LE – Regulatory Aspects, Abschnitt 7.6.2: LE Advertising Broadcast](https://www.bluetooth.com/wp-content/uploads/2023/03/bluetooth-le-regulatory-aspects-document.pdf).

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

### Bekanntes Defizit: Standortberechtigungen trotz fehlender GPS-Ortung

OfficeBeacon soll nur die Präsenz einer lokalen Funkreferenz erkennen, nicht die geografische Position des Smartphones bestimmen. Die Android-Versionen 0.1.3 und 0.1.4-dev verwenden keine GPS-Koordinaten, benötigen für den bisherigen iBeacon-Scan aber Standortberechtigungen einschließlich Hintergrundstandort. Das ist eine technisch bedingte, unerwünschte Ausweitung der App-Rechte. Das Minimalprinzip (Least Privilege) wird deshalb als eigenständige Architekturanforderung verankert.

**Lösungsansatz für 0.1.5 / Zielrelease 0.2.0:** Androids Companion Device Manager soll die systemseitige Überwachung bewusst zugeordneter BLE-Geräte ermöglichen, ohne dass OfficeBeacon selbst Standortberechtigungen anfordert. Ob dies mit dem bestehenden iBeacon, mehreren Arbeitsorten und ausreichender zeitlicher Genauigkeit funktioniert, wird zunächst geprüft. Das Flag `neverForLocation` allein ist keine belastbare Lösung, da es bestimmte Beacon-Signale herausfiltert und nur bei fehlender Ableitung physischer Standorte zulässig ist. Der heutige APK-Stand ist unverändert. Bei fehlender technischer Machbarkeit wird die Einschränkung transparent dokumentiert; manuelle/NFC-Erfassung ohne Standortrechte bleibt der bevorzugte Ausweichweg.

Siehe [Berechtigungskonzept, Lösungsweg und Abnahmekriterien](docs/permissions.md).

### Weitere Datenschutzmerkmale und Grenzen

- Kein Personenname, kein Konto oder personenbezogener Zeitstempel im Beacon.
- Tagesdaten bleiben zunächst auf dem Smartphone, Export und Netzwerkfunktionen sind optional.
- Keine Tracking-Infrastruktur, kein Projektserver, keine App-Telemetrie.
- iBeacon ist ein unverschlüsseltes, nicht authentifiziertes Werbesignal; es kann empfangen, nachgebildet oder gestört werden.
- Unterbrechungen durch Funkreichweite, Betriebssystem, Berechtigungen oder Akkuoptimierung können die Erfassung beeinflussen.
- Keine privaten Signaturschlüssel oder Zugangsdaten im Repository. Die Android-APK ist signiert; selbst gebaute APKs können andere Signaturen haben.
- Siehe [Architektur und Datenmodell](docs/architecture.md), [Versionshistorie](CHANGELOG.md) und die jeweiligen Installationsanleitungen.

Die Lizenz für eine Weiterverwendung des Quellcodes ist noch festzulegen.
