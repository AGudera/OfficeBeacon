# Kotlin-Migrationsadapter (0.1.4-dev)

Diese Quellen sind bewusst **nicht** Teil der aktiven Java-APK 0.1.3. Sie bilden den ersten Schritt zur nativen Kotlin-App:

- LegacySnapshot übersetzt alte SharedPreferences-Tagesdatensätze in die vom Rust-Kern erwarteten typisierten Records. Beschädigte Einträge brechen den Import ab und werden nicht übersprungen.
- AndroidLegacyBridge öffnet den SQLite-Store im privaten App-Verzeichnis und importiert den Tagesdatenbestand. Kein Löschen der alten Daten. Im separaten Kotlin-Testbuild wird dieser Import vor der aktiven Erfassung ausgeführt.
- KotlinTimeEngine übersetzt lokale Zeitstempel, übergibt Beobachtungen und Korrekturen an den Rust-Core und liefert den Monats-CSV-Export. Die Arbeitszeit-Berechnung wird nicht in Kotlin dupliziert.

## Host-Prüfung

Bei installiertem Kotlin-Compiler 2.1, Rust 1.85.1 und JDK sowie JNA 5.14.0 und org.json 20240303:

```sh
JNA_JAR=/path/jna-5.14.0.jar \
JSON_JAR=/path/json-20240303.jar \
ANDROID_JAR=/path/platforms/android-35/android.jar \
./test-host.sh
```

ANDROID_JAR ist optional; wenn gesetzt, wird zusätzlich der Android-SharedPreferences-Adapter kompiliert. Der Host-Test führt die echten Kotlin/UniFFI/Rust/SQLite-Aufrufe auf Linux aus, nicht die Android-Betriebssystemintegration. Native ARM64-Bibliothek und Kotlin-APK sind in [android-kotlin](../../android-kotlin/) erstellt; der Integrationstest auf dem Zielgerät ist noch erforderlich. Der Swift-Binding-Code ist generiert, aber auf dieser Linux-Umgebung nicht mit Xcode kompiliert.
