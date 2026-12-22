package de.gudera.officebeacon

import android.content.Context
import de.gudera.officebeacon.core.*
import de.gudera.officebeacon.migration.AndroidLegacyBridge
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Preferences hold configuration only; Rust SQLite owns all attendance records. */
class Store private constructor(context: Context) {
    val p = context.applicationContext.getSharedPreferences("office", 0)
    private val db = AndroidLegacyBridge.migrate(context)
    data class Day(val record: LegacyDay) {
        private val summary = summarizeDay(record)
        val date get() = record.date
        val first get() = record.firstMs
        val last get() = record.lastMs
        val alarm get() = record.alarm
        val mail get() = record.mail
        val pause get() = record.pauseMin
        val pauseAfter get() = record.pauseAfterMin
        val limit get() = record.limitMin
        fun net() = summary.netMs
        fun presence() = summary.grossMs
        fun appliedPause() = summary.deductedPauseMin
        fun deadline() = summary.warningDeadlineMs
    }
    fun pause() = p.getLong("pause",45)
    fun pauseAfter() = p.getLong("pauseAfter",360)
    fun limit() = p.getLong("limit",570)
    fun rssiLimit() = p.getInt("rssi",-100)
    fun sender() = p.getString("sender","").orEmpty()
    fun recipient() = p.getString("recipient","").orEmpty()
    fun days() = db.days().map(::Day).asReversed()
    fun read(date: String) = days().firstOrNull { it.date == date }
    @Synchronized fun observe(now: Long) = db.observeLegacy(day(now),now,pause(),pauseAfter(),limit()).alarmTriggered
    @Synchronized fun configure(pause: Long, after: Long, warning: Long, rssi: Int) {
        require(pause in 0..240 && after in 0..1439 && warning in 1..1200 && pause+warning<1440 && rssi in -127..0)
        db.configureLegacy(day(System.currentTimeMillis()),pause,after,warning)
        check(p.edit().putLong("pause",pause).putLong("pauseAfter",after).putLong("limit",warning).putInt("rssi",rssi).commit())
    }
    fun markMail(date: String) = db.markMailSent(date)
    fun monthlyCsv() = de.gudera.officebeacon.core.monthlyCsv(db.days().map { ExportDay(it,time(it.firstMs),time(it.lastMs)) }).associate { it.path to it.csv }
    fun export(): String {
        val files = monthlyCsv().toSortedMap().values
        return (files.firstOrNull() ?: "Datum;FirstSeen;LastSeen;Anwesenheit_min;Pause_min;Netto_min;Alarm;Mail\n") + files.drop(1).joinToString("") { it.substringAfter('\n') }
    }
    fun edit(date: String, first: Long, last: Long) {
        val now = System.currentTimeMillis()
        require(day(first)==date && day(last)==date && first<=last && last<=now)
        db.correctLegacy(date,first,last,now,null)
    }
    companion object {
        const val UUID = "42A00000-2026-4000-8000-000000000001"
        const val VERSION = "0.1.4-dev"
        private var instance: Store? = null
        @Synchronized fun get(c: Context) = instance ?: Store(c).also { instance=it }
        fun day(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        fun time(t: Long) = if(t<=0) "—" else Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        fun duration(ms: Long): String { val m=(ms/60000).coerceAtLeast(0); return String.format(Locale.GERMANY,"%d:%02d h",m/60,m%60) }
        fun parseEditTime(date: String, value: String): Long {
            val a=value.trim().split(":")
            require(a.size in 2..3 && a.all { it.matches(Regex("[0-9]{1,2}")) })
            val dt=LocalDate.parse(date).atTime(LocalTime.of(a[0].toInt(),a[1].toInt(),a.getOrNull(2)?.toInt()?:0))
            return dt.toInstant(ZoneId.systemDefault().rules.getValidOffsets(dt).single()).toEpochMilli()
        }
    }
}
