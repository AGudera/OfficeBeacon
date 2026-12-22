# OfficeBeacon 0.1.3 – Android

Native Android-App für den stationären M5Stack Atom Matrix.
Android 12 (API 31) oder neuer. Kein Automate, Tasker, Home Assistant oder Node-RED.

## Arbeitsschutz als Projektziel

Die App ist eine persönliche Erinnerungshilfe zum Schutz vor überlangen Arbeitszeiten, orientiert an den Schutzzielen von ArbSchG und ArbZG. Standardmäßig warnt sie bei 9:30 Stunden geschätzter Netto-Anwesenheit. Diese Vorwarnung ist keine gesetzliche Grenze. Die pauschale Pausenberechnung ermöglicht lediglich eine Schätzung, nicht den Nachweis tatsächlich genommener Ruhepausen. Die App prüft derzeit weder die gesetzlichen Arbeitszeit-Ausgleichszeiträume noch die tägliche Ruhezeit. Weitere Hintergründe und Gesetzesverweise in der [Projektbeschreibung](../README.md#motivation-arbeitsschutz-statt-mitarbeiterüberwachung).

## Update von 0.1.0

APK direkt über die installierte App installieren (nicht deinstallieren).
Paketname und Signatur sind identisch; versionCode wurde auf 4 erhöht.
Die neue App liest vorhandene Tagesdaten, Einstellungen und verschlüsselte
Zugangsdaten unverändert. Für alte Tagesdaten ohne Pausenschwelle gilt
der Standard 360 Minuten, weshalb Nettozeiten rückwirkend neu berechnet
werden können. Die Originalzeitstempel und Alarm-/Mailflags bleiben erhalten.
Geänderte Monats-CSV-Dateien werden beim nächsten Sync überschrieben.
Die neue Einstellung wirkt auf den laufenden Tag und künftige Tage.
Nach dem Update App öffnen und laufende Erfassung prüfen.

## Schnellstart

1. OfficeBeacon-0.1.3.apk auf dem Pixel herunterladen und öffnen. Falls Android
   fragt, der verwendeten App (z. B. Dateien oder Browser) die Installation
   unbekannter Apps erlauben; nach der Installation kann die Freigabe zurückgenommen werden.
2. OfficeBeacon öffnen, „Erfassung starten“ drücken, Bluetooth-/Standort- und
   Benachrichtigungsberechtigungen erteilen. Bluetooth muss eingeschaltet sein.
3. Wenn vorgeschlagen, in den App-Berechtigungen Standort „Immer zulassen“
   und „Genauen Standort verwenden“ wählen (Android behandelt iBeacon als
   standortrelevante Bluetooth-Erkennung). Keine GPS-Abfragen durch die App.
   Akku-Nutzung in den Android-App-Einstellungen möglichst uneingeschränkt zulassen.
4. Zum Atom Matrix gehen: Nach erfolgreichem Empfang erscheinen „Im Büro“,
   First Seen und Last Seen. Im gesperrten Bildschirm testen und wieder öffnen.
5. Über das Zahnrad lassen sich Warnzeit, Pause, Pausenschwelle, Mindest-RSSI und Alarmtest einstellen.
   Standardwerte: 45 Minuten Pause **ab 360 Minuten Anwesenheit**, 570 Minuten
   (9 h 30 min) Netto-Warnschwelle.
   Bei Ankunft 08:00 Uhr ist die Warnzeit 18:15 Uhr.

Der Beacon ist bereits fest hinterlegt:
- UUID: 42A00000-2026-4000-8000-000000000001
- Major / Minor: 1 / 1
- Apple Manufacturer ID: 0x004C
- Keine Kopplung erforderlich; keine Firmwareänderung.

## Gemeinsamer Beacon, getrennte Zeitdaten

Mehrere Mitarbeitende können dieselbe iBeacon-Kennung auf ihren jeweiligen Smartphones erfassen. Sie benötigen weder einen eigenen Beacon noch eine Kopplung mit dem ESP32. Die App speichert Zeiten, Pausenparameter und Warnungen unabhängig je Smartphone. Bei Dropbox-Nutzung sind separate Konten oder App-Ordner erforderlich, da die Monatsdateien pro Datum benannt werden und nicht geräteübergreifend zusammengeführt werden.

## Dropbox (einmaliges Setup, ohne zusätzlichen Sync-Dienst)

1. https://www.dropbox.com/developers/apps besuchen, anmelden, „Create app wählen“.
2. Scoped access, **App folder** (nicht Full Dropbox) wählen, einen eindeutigen
   Namen vergeben, z. B. OfficeBeacon (Namensverfügbarkeit beachten).
3. Unter Permissions **files.content.write** aktivieren und Änderungen speichern.
   Falls erforderlich in den OAuth-Einstellungen öffentliche Clients erlauben.
4. Den App-Key (nicht App-Secret) kopieren, in OfficeBeacon unter Einstellungen
   → Dropbox eintragen und „1. Dropbox autorisieren“ drücken.
5. Im Browser Dropbox-Zugriff erlauben. Der OAuth-Code wird ohne Redirect-URI
   angezeigt; ihn kopieren und in die App im Feld „Autorisierungscode“ einfügen.
   „2. Code übernehmen“ drücken. Die App nutzt PKCE/S256 und Offline-Refresh.
6. In Dropbox unter Apps → Name deiner Dropbox-App sollten nach der Synchronisation
   Monatsdateien erscheinen, z. B. 2026/OfficeBeacon_2026-12.csv.
   „Jetzt synchronisieren“ erlaubt einen direkten Test.

Die App generiert aus den lokalen Tagesdaten pro Kalendermonat eine CSV mit
Kopfzeile und genau einer Zeile pro Tag, chronologisch sortiert. Beispielpfad:
`2026/OfficeBeacon_2026-12.csv`. Geänderte Monate werden vollständig überschrieben,
unveränderte übersprungen (SHA-256). Der Upload nutzt die Pfadstruktur des
Dropbox-App-Ordners. Die App erzeugt keine separaten neuen Tagesdateien.
Alte Tagesdateien bleiben unangetastet; bestehende lokale Daten werden übernommen.
Solange die Erfassung aktiv ist, erfolgt alle 15 Minuten ein Sync-Versuch, außerdem
zu Beginn eines neuen erkannten Tages, bei Alarm und nach ca. zwei Minuten ohne
Beacon-Empfang. Nach manueller Zeitkorrektur, Änderung der Berechnungsparameter
oder manuellem Stopp wird ein sofortiger Hintergrund-Upload versucht.
„Jetzt synchronisieren“ lädt sämtliche lokal vorhandenen Monate neu hoch.
Bei fehlender Verbindung bleiben die Daten lokal; der nächste Sync-Versuch
bei laufendem Dienst oder manuell holt sie nach. Keine Rücksynchronisation
und keine Mehrgeräte-Zusammenführung: nicht mehrere Geräte mit demselben
Dropbox-App-Ordner synchronisieren lassen.
„Dropbox lokal trennen“ löscht lokale OAuth-Zugangsdaten; für einen vollständigen
Widerruf die Verbindung zusätzlich in den Dropbox-Kontoeinstellungen entfernen.

## E-Mail (einmaliges Setup)

Absender und Empfänger müssen bei einer Neuinstallation selbst eingegeben werden. Vorhandene gespeicherte Einstellungen bleiben bei einem Upgrade erhalten. Gmail benötigt für diese SMTP-Variante ein App-Passwort:
https://myaccount.google.com/apppasswords
Voraussetzung ist i. d. R. die Zwei-Faktor-Authentifizierung; bei manchen
Konten erlaubt Google die Funktion nicht. **Kein normales Google-Passwort eingeben.**
Das App-Passwort nur auf dem Telefon eintragen, niemals an Dritte senden.
Die App speichert es mit Android Keystore (AES/GCM); der Versand erfolgt direkt
an smtp.gmail.com:465 via TLS mit Hostnamenprüfung. Es gibt keinen externen
Mailserver neben Gmail und keine Klartext-Fallback-Verbindung.
Über „Testmail senden“ lässt sich die Funktion unabhängig von der Wartezeit testen.

Bei erreichtem Alarm wird die Mail als ausstehend gespeichert. Der aktive
Erfassungsdienst versucht den Versand etwa minütlich, auch für älteren ausstehenden
Alarm nach einer Offline-Phase. Sobald SMTP die Mail akzeptiert, wird sie als
versendet markiert. Im Grenzfall eines Prozessabbruchs zwischen Annahme durch
SMTP und Markierung kann eine Mail doppelt gesendet werden.
Ohne Einrichtung der Mailverbindung ist der lokale Alarm trotzdem aktiv.
Wenn App-Passwörter für das Konto nicht verfügbar sind, ist in dieser Version
kein automatischer Mailversand möglich.

## Verhalten und Datenspeicherung

- Exakter iBeacon-Filter: UUID + Major + Minor; RSSI-Grenzwert konfigurierbar.
- Erster positiver Empfang am lokalen Kalendertag ist First Seen.
- Last Seen wird bei positivem Empfang aktualisiert (persistiert etwa alle 5 s).
- Das Verlassen des Büros setzt First Seen nicht zurück. Nach ca. 2 Minuten ohne
  Empfang wechselt die Anzeige auf außerhalb der Reichweite. Last Seen bleibt
  der letzte gespeicherte positive Empfang, nicht der Ablauf des Timeouts.
- Bruttoanwesenheit = Last Seen – First Seen. Netto entspricht bis zur
  eingestellten Pausenschwelle der Bruttoanwesenheit. Ab exakt der Schwelle
  wird die volle pauschale Pause abgezogen (Netto mindestens null).
  Die CSV-Spalte Pause_min enthält den tatsächlich angewendeten Pauschalabzug.
- Die Warnzeit bleibt bei Standardwerten First Seen + 10 h 15 min.
  Liegt die konfigurierte Netto-Warnschwelle unter der Pausenschwelle,
  wird die Warnzeit ohne Pausenabzug berechnet.
- Ein lokaler akustischer Alarm / Benachrichtigung je Kalendertag. Warnung
  nur bei neuem positivem Empfang, nicht nach Verlassen des Büros.
- Erfassungsdienst mit dauerhafter Statusmeldung und gefiltertem BLE-Scan.
  Ein Neustart des Telefons versucht den aktivierten Dienst wieder zu starten.
- Tagesdaten verbleiben in privaten App-Daten; CSV kann jederzeit manuell
  über Androids Dateiauswahl exportiert werden. Deinstallation löscht lokale Daten.
- Wochen- und Monatsanzeige, manuelle Korrektur historischer Zeiten.
- Keine automatische Lokalisierung außerhalb der BLE-Reichweite, keine
  fremden personenbezogenen Daten, keine Telemetrie der App.
- Zeitstempel richten sich nach lokaler Zeitzone des Telefons. Kein Schutz gegen
  bewusstes Verstellen der Gerätezeit. Anwesenheit ist nicht automatisch Arbeitszeit;
  tatsächliche Pausen und Arbeit außerhalb des Büros werden nicht gemessen.

## Kurzer Praxistest

- Erfassung starten, Gerät in Beacon-Reichweite halten, Bildschirm sperren.
- Nach einigen Minuten First Seen unverändert, Last Seen aktualisiert überprüfen.
- Gerät länger als zwei Minuten aus Reichweite entfernen; die Anzeige sollte
  wechseln und Last Seen darf nicht weiterlaufen.
- Wieder in Reichweite gehen: First Seen bleibt gleich.
- Alarm über „Alarm testen“ prüfen. Alternativ für einen echten Test Pause auf 0
  und Schwelle auf 2 Minuten stellen. Dieser echte Test markiert den aktuellen
  Tag als gewarnt (!) und kann bei konfiguriertem Mailversand eine echte Warnmail
  erzeugen. Danach Standards wiederherstellen. Der Alarmstatus bleibt für den Tag
  gespeichert; daher vorzugsweise an einem Testtag ausführen.
- Dropbox und Gmail erst nach dem lokalen BLE-Test einrichten.

## Build und Teststatus

APK mit Android SDK 35, Eclipse ECJ, D8, AAPT2 und apksigner gebaut. APK-Signatur
geprüft; 40 JVM-Prüfungen für Filter, CSV, Kalendertag und Zeitberechnung erfolgreich.
Kein Android-Emulator oder physisches Gerät in diesem Build getestet; insbesondere
Hintergrundempfang, Android-Berechtigungen, Alarmton, Gmail und Dropbox müssen
auf dem Pixel erprobt werden. Betriebssystem, Akkuoptimierungen oder fehlende
Berechtigungen können den Scan bzw. eine Warnung verhindern. Nicht als einziges
Mittel für verbindliche Zeiterfassung verwenden.

Der vollständige Java-Quellcode liegt im Projekt. Android-Studio-Projekt mit
Gradle 8.7.3 Android-Plugin, SDK 35; alternativ build-local.sh mit ECJ und
Android-Build-Tools. Es ist kein Gradle Wrapper enthalten.
Private Signaturschlüssel werden bewusst nicht im Repository mitgeliefert.
Die beigefügte APK ist vom Projekt signiert. Selbst gebaute Debug-APKs mit
einem anderen Schlüssel können nicht als Update installiert werden. Vor
einem Schlüsselwechsel die CSV exportieren. Für den lokalen CLI-Build
die Signaturparameter über Umgebungsvariablen bereitstellen; siehe build-local.sh.

## Primärdokumentation
- Android-Diensttypen: https://developer.android.com/develop/background-work/services/fgs/service-types
- Dropbox OAuth: https://docs.dropboxapi.com/dropbox-api/docs/oauth
- Gmail App-Passwörter: https://support.google.com/accounts/answer/185833
