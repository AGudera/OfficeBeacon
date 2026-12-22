# Android / Kotlin + Rust — 0.1.4-dev (Build 5)

**Entwicklungs- und Migrationstest, kein stabiler Funktionsrelease.** Die native Kotlin-Oberfläche, der BLE-Foreground-Service, Dropbox und SMTP verwenden den gemeinsamen Rust-Core als führende Zeitdatenhaltung. Keine handgeschriebenen Java-Quellen in diesem Build. Die 0.1.3-Quellen und die bisherige APK bleiben unverändert unter [android/](../android/).

## Testinstallation

- Android 12 oder höher, ARM64 (arm64-v8a). APK: [OfficeBeacon-0.1.4-dev.apk](releases/OfficeBeacon-0.1.4-dev.apk).
- Vor dem Update Erfassung stoppen, Daten als CSV exportieren und Dropbox synchronisieren. CSV ist eine Dokumentation, kein vollständiges Wiederherstellungsformat.
- APK direkt als Update installieren; Paketname und Signatur entsprechen 0.1.3. **Nicht deinstallieren**, dadurch würden lokale Daten und Keystore-Zugangsdaten verloren gehen.
- Android kann regionale Hintergrund-/Akku-Beschränkungen anwenden. Foreground-Dienst bleibt mit Statusbenachrichtigung sichtbar; keine verdeckte Erfassung.
- Beim ersten Start importiert der Rust-Core die vorhandenen Tageseinträge atomar aus SharedPreferences in eine private SQLite-Datenbank. Alte Tageseinträge bleiben unangetastet. Konfiguration und Android-Keystore-Alias bleiben gleich.
- Nach Migration werden neue Tage und Korrekturen ausschließlich in SQLite gespeichert. Ein Downgrade auf 0.1.3 ist weder vorgesehen noch verlustfrei; Android verweigert üblicherweise die Installation mit niedrigerem versionCode. Kein Rückwechsel ohne gesondertes Migrationsverfahren.
- Bei Migrationsfehler: nicht deinstallieren, Fehler melden. Der alte Datenbestand bleibt erhalten.

## Architektur

```mermaid
flowchart TD
    B[BLE iBeacon] --> S[Kotlin Foreground Service]
    U[Kotlin Dashboard / Einstellungen] --> A[Kotlin Plattformadapter]
    S --> A
    A --> F[UniFFI / JNA]
    F --> R[Rust: Berechnung / Warnung / CSV]
    R --> D[(SQLite)]
    P[Alte Tagesdaten] -->|einmaliger Import| D
    A --> C[Kotlin Cloud Adapter]
    C --> DB[Dropbox Monats-CSV]
    C --> M[Gmail SMTP]
```

Der Umfang entspricht weitgehend 0.1.3: ein Beacon, First/Last Seen, pauschaler konfigurierbarer Pausenabzug, Nettozeit, Warnung (Ton und Benachrichtigung), Mail, Monats-CSV, Zeitkorrektur. Versionsanzeige im Dashboard und Korrekturhistorie im Core sind neu. Bewusst noch keine Mehrfachbeacons, NFC, Projekte, Journal, PDF oder frei konfigurierbare Importschemata; diese folgen gemäß [0.2.0-Konzept](../docs/concept-0.2.0.md).

## Build

Rust 1.85.1, NDK r27c, Android SDK 35 / Build Tools 35.0.0, Kotlin 2.1.0, JNA 5.14.0 (Android AAR), kotlinx-coroutines-core-jvm 1.6.4, JDK, zip/unzip. Rust-Ziel installieren: `rustup target add aarch64-linux-android`. Der Build erzeugt UniFFI-Bindings neu und bindet die native ARM64-Rust-Bibliothek sowie JNA in die APK ein. Alle lokalen Pfade absolut setzen:

```sh
export ANDROID_JAR=/path/android-35/android.jar
export BUILD_TOOLS=/path/build-tools/35.0.0
export NDK_LLVM=/path/ndk/toolchains/llvm/prebuilt/linux-x86_64
export KOTLIN_COMPILER_CP=/path/kotlin/compiler-and-dependencies-classpath
export KOTLIN_STDLIB=/path/kotlin-stdlib-2.1.0.jar
export COROUTINES_JAR=/path/kotlinx-coroutines-core-jvm-1.6.4.jar
export JNA_AAR=/path/jna-5.14.0.aar
export SIGNING_KEYSTORE=/private/path/key.p12
export SIGNING_ALIAS=your-alias
# SIGNING_STOREPASS und SIGNING_KEYPASS sicher in der Shell setzen.
./build-local.sh
```

Der Signaturschlüssel des bereitgestellten Teststands ist nicht im Repository. Andere Schlüssel erzeugen kein installierbares Update auf den bestehenden Teststand.

## Bekanntes Defizit: Standortberechtigungen

Build 5 fordert für den vorhandenen iBeacon-Scanner weiterhin Android-Standortberechtigungen an; er erhebt keine GPS-Koordinaten. Der geplante Wechsel auf systemseitige BLE-Präsenz via Companion Device Manager soll die Rechte reduzieren. Der Lösungsweg ist noch nicht erprobt, die APK unverändert. Siehe [Berechtigungskonzept](../docs/permissions.md).

## Prüfumfang und offene Punkte

Rust-Tests: 19 erfolgreich. Kotlin vollständig gegen Android SDK 35 übersetzt. Rust für ARM64-Android gebaut. APK signiert und statisch geprüft; tatsächlicher Geräte- und Migrationstest steht aus. D8 35 meldet Kotlin-2.1-Metadatenwarnungen; der Dex-Build ist dennoch erfolgreich. Für die spätere Freigabe ist eine abgestimmte Build-Toolchain vorzusehen. Ein kompletter Regressionstest mit Hintergrundbetrieb, Neustart, Alarm, Mail und Dropbox ist Voraussetzung für den Wechsel vom bisherigen Teststand. Für iOS liegt weiterhin nur der experimentelle Prototyp vor.

Laufzeitabhängigkeiten: Kotlin Standard Library und kotlinx.coroutines (Apache-2.0), JNA (LGPL-2.1-or-later oder Apache-2.0), Rust-Abhängigkeiten gemäß Cargo.lock und deren upstream-Lizenzdateien; SQLite ist Public Domain. Die Bibliotheken werden aus ihren jeweiligen Originalprojekten bezogen. Keine Arbeitnehmer- oder Nutzerdaten in diesem Repository.
