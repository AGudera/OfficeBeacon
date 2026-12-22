package de.gudera.officebeacon.migration

import de.gudera.officebeacon.core.*
import java.nio.file.Files
import org.json.JSONObject

fun main() {
    val first = 1798268400000L
    val day = LegacyDay("2026-12-21", first, first + 23*60000, 45, 360, 570, false, false)
    check(summarizeDay(day).netMs == 23*60000L)
    println("PASS Kotlin -> Rust legacy net calculation (23 min)")
    val long = day.copy(lastMs = first + 615*60000L)
    check(summarizeDay(long).warningDue)
    println("PASS Kotlin -> Rust warning at 9:30 net")
    val rows = monthlyCsv(listOf(ExportDay(day, "08:00:00", "08:23:00")))
    check(rows.single().csv.contains(";23;0;23;"))
    println("PASS Kotlin -> Rust monthly CSV")
    val legacy = JSONObject().put("first",first).put("last",long.lastMs)
        .put("pause",45).put("limit",570).put("alarm",true).put("mail",true)
    val snapshot = mapOf("day:2026-12-21" to legacy.toString(), "dropboxKey" to "not-imported")
    val temp = Files.createTempDirectory("ob-smoke-")
    val path = temp.resolve("core.sqlite")
    try {
        TimeStore.open(path.toString()).use { store ->
            check(LegacySnapshot.migrate(store, snapshot) == 1L)
            val imported = store.days().single()
            check(imported.pauseAfterMin == 360L && imported.alarm && imported.mail)
            val corrected = store.correctLegacy(imported.date, first, first+480*60000L, long.lastMs, "test")
            check(summarizeDay(corrected).netMs == 435*60000L)
            check(store.correctionCount() == 1L)
            LegacySnapshot.migrate(store, snapshot)
            check(store.days().single() == corrected)
        }
        TimeStore.open(path.toString()).use { store ->
            check(store.days().single().lastMs == first + 480*60000L)
        }
        println("PASS Kotlin migration -> SQLite -> correction -> reopen")
        check(runCatching { LegacySnapshot.decode(mapOf("day:2026-12-21" to "broken")) }.isFailure)
        println("PASS corrupted legacy entry rejected")
        TimeStore.open(":memory:").use { store ->
            val zone = java.time.ZoneId.of("Europe/Berlin")
            val engine = KotlinTimeEngine(store, zone)
            val start = java.time.LocalDateTime.of(2026, 12, 21, 8, 0).atZone(zone).toInstant().toEpochMilli()
            check(!engine.observe(start, 45, 360, 570).alarmTriggered)
            check(engine.observe(start + 615*60000L, 45, 360, 570).alarmTriggered)
            check(!engine.observe(start + 616*60000L, 45, 360, 570).alarmTriggered)
            engine.correct("2026-12-21", " 8:00 ", "16:00", start+616*60000L, "correction")
            check(engine.monthlyFiles().single().csv.contains("08:00:00;16:00:00;480;45;435;"))
            check(engine.corrections().single().reason == "correction")
            check(runCatching { engine.correct("2026-03-29","02:30","04:00",start,null) }.isFailure)
            check(runCatching { engine.correct("2026-10-25","02:30","04:00",start,null) }.isFailure)
        }
        println("PASS Kotlin clock adapter: observe, alarm once, history, CSV, DST ambiguity rejection")
    } finally {
        Files.deleteIfExists(path)
        Files.deleteIfExists(temp)
    }
}
