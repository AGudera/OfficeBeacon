package de.gudera.officebeacon.migration

import de.gudera.officebeacon.core.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Thin native-language adapter: the host supplies time and time zone. Business
 * calculation, persistence, warning decisions and CSV grouping stay in Rust.
 * Not yet connected to the released UI or foreground service.
 */
class KotlinTimeEngine(private val store: TimeStore, private val zone: ZoneId) {
    private val clockFormat = DateTimeFormatter.ofPattern("HH:mm:ss")
    private fun localDay(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()
    private fun localClock(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(zone).format(clockFormat)

    fun observe(nowMs: Long, pause: Long, pauseAfter: Long, warning: Long): Observation =
        store.observeLegacy(localDay(nowMs), nowMs, pause, pauseAfter, warning)

    // Reject invalid or ambiguous local wall-clock times rather than silently
    // shifting a correction during a daylight-saving transition.
    private fun parseLocal(date: String, clock: String): Long {
        val fields = clock.trim().split(":")
        require(fields.size in 2..3 && fields.all { it.matches(Regex("[0-9]{1,2}")) }) {
            "HH:mm oder HH:mm:ss"
        }
        val dt = LocalDate.parse(date).atTime(
            LocalTime.of(fields[0].toInt(), fields[1].toInt(), fields.getOrNull(2)?.toInt() ?: 0)
        )
        val offsets = zone.rules.getValidOffsets(dt)
        require(offsets.size == 1) { "Nicht eindeutige oder ungültige Ortszeit" }
        return dt.toInstant(offsets.single()).toEpochMilli()
    }

    fun correct(date: String, start: String, end: String, changedMs: Long, reason: String?): LegacyDay {
        val first = parseLocal(date, start)
        val last = parseLocal(date, end)
        require(localDay(first) == date && localDay(last) == date && first <= last && last <= changedMs)
        return store.correctLegacy(date, first, last, changedMs, reason)
    }

    fun monthlyFiles(): List<MonthlyFile> =
        monthlyCsv(store.days().map {
            ExportDay(it, localClock(it.firstMs), localClock(it.lastMs))
        })

    fun markMailSent(date: String) = store.markMailSent(date)
    fun days(): List<LegacyDay> = store.days()
    fun corrections(): List<CorrectionRecord> = store.corrections()
}
