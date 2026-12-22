//! Transactional compatibility store. The Android adapter must import the old
//! preferences before switching active storage. Original preferences are retained.
use crate::{invalid, CoreError, LegacyDay};
use rusqlite::{params, Connection, OptionalExtension, Row};
use std::sync::{Arc, Mutex, MutexGuard};

#[derive(Debug, uniffi::Object)]
pub struct TimeStore {
    db: Mutex<Connection>,
}

fn read_day(r: &Row<'_>) -> rusqlite::Result<LegacyDay> {
    Ok(LegacyDay {
        date: r.get(0)?, first_ms: r.get(1)?, last_ms: r.get(2)?,
        pause_min: r.get(3)?, pause_after_min: r.get(4)?, limit_min: r.get(5)?,
        alarm: r.get(6)?, mail: r.get(7)?,
    })
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct CorrectionRecord {
    pub date: String,
    pub original_first_ms: i64,
    pub original_last_ms: i64,
    pub corrected_first_ms: i64,
    pub corrected_last_ms: i64,
    pub changed_ms: i64,
    pub reason: Option<String>,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct Observation {
    pub day: LegacyDay,
    pub summary: crate::DaySummary,
    pub alarm_triggered: bool,
}

const SELECT_DAY: &str = "SELECT day,first_ms,last_ms,pause_min,pause_after_min,limit_min,alarm,mail FROM legacy_day";

impl TimeStore {
    fn lock(&self) -> Result<MutexGuard<'_, Connection>, CoreError> {
        self.db.lock().map_err(|_| CoreError::Storage)
    }
}

#[uniffi::export]
impl TimeStore {
    #[uniffi::constructor]
    pub fn open(path: String) -> Result<Arc<Self>, CoreError> {
        let mut db = Connection::open(path).map_err(|_| CoreError::Storage)?;
        db.busy_timeout(std::time::Duration::from_secs(5)).map_err(|_| CoreError::Storage)?;
        db.execute_batch("PRAGMA foreign_keys = ON;").map_err(|_| CoreError::Storage)?;
        let tx = db.transaction().map_err(|_| CoreError::Storage)?;
        let version: i64 = tx.query_row("PRAGMA user_version", [], |r| r.get(0)).map_err(|_| CoreError::Storage)?;
        if version > 1 {
            return Err(CoreError::Conflict { detail: "database version is newer than core".into() });
        }
        if version == 0 {
            tx.execute_batch(
                "CREATE TABLE legacy_day (
                  day TEXT PRIMARY KEY NOT NULL,
                  first_ms INTEGER NOT NULL, last_ms INTEGER NOT NULL,
                  pause_min INTEGER NOT NULL, pause_after_min INTEGER NOT NULL, limit_min INTEGER NOT NULL,
                  alarm INTEGER NOT NULL CHECK(alarm IN (0,1)), mail INTEGER NOT NULL CHECK(mail IN (0,1)),
                  CHECK(first_ms>0 AND last_ms>=first_ms)
                );
                CREATE TABLE migration (name TEXT PRIMARY KEY NOT NULL, item_count INTEGER NOT NULL);
                CREATE TABLE correction (
                  id INTEGER PRIMARY KEY, day TEXT NOT NULL REFERENCES legacy_day(day),
                  old_first_ms INTEGER NOT NULL, old_last_ms INTEGER NOT NULL,
                  new_first_ms INTEGER NOT NULL, new_last_ms INTEGER NOT NULL,
                  changed_ms INTEGER NOT NULL, reason TEXT
                );
                PRAGMA user_version=1;"
            ).map_err(|_| CoreError::Storage)?;
        }
        tx.commit().map_err(|_| CoreError::Storage)?;
        Ok(Arc::new(Self { db: Mutex::new(db) }))
    }

    /// The caller must pass the complete legacy snapshot. Validate first, then
    /// import atomically. The marker is committed only with the imported data.
    /// When marked, never overwrite edits with old Preferences again.
    pub fn import_legacy(&self, days: Vec<LegacyDay>) -> Result<i64, CoreError> {
        let mut db = self.lock()?;
        let tx = db.transaction().map_err(|_| CoreError::Storage)?;
        let count = tx.query_row("SELECT item_count FROM migration WHERE name='android-0.1.3'", [],
            |r| r.get::<_, i64>(0)).optional().map_err(|_| CoreError::Storage)?;
        if let Some(existing) = count { return Ok(existing); }
        let mut seen = std::collections::BTreeSet::new();
        for day in &days {
            day.validate()?;
            if !seen.insert(day.date.as_str()) {
                return Err(CoreError::Conflict { detail: "duplicate legacy calendar day".into() });
            }
            tx.execute("INSERT INTO legacy_day VALUES (?1,?2,?3,?4,?5,?6,?7,?8)",
                params![day.date, day.first_ms, day.last_ms, day.pause_min, day.pause_after_min,
                    day.limit_min, day.alarm, day.mail]).map_err(|_| CoreError::Storage)?;
        }
        let count = i64::try_from(days.len()).map_err(|_| invalid("too many rows"))?;
        tx.execute("INSERT INTO migration VALUES ('android-0.1.3',?1)", [count])
            .map_err(|_| CoreError::Storage)?;
        tx.commit().map_err(|_| CoreError::Storage)?;
        Ok(count)
    }

    pub fn days(&self) -> Result<Vec<LegacyDay>, CoreError> {
        let db = self.lock()?;
        let mut stmt = db.prepare(&format!("{SELECT_DAY} ORDER BY day"))
            .map_err(|_| CoreError::Storage)?;
        let rows = stmt.query_map([], read_day).map_err(|_| CoreError::Storage)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(|_| CoreError::Storage)
    }

    /// Update the legacy day from a new observation, using host-supplied local
    /// day and settings. The alarm flag and timestamps commit atomically.
    pub fn observe_legacy(&self, date: String, observed_ms: i64, pause_min: i64,
                          pause_after_min: i64, limit_min: i64) -> Result<Observation, CoreError> {
        let mut db = self.lock()?;
        let tx = db.transaction().map_err(|_| CoreError::Storage)?;
        let prior = tx.query_row(&format!("{SELECT_DAY} WHERE day=?1"), [&date], read_day)
            .optional().map_err(|_| CoreError::Storage)?;
        let mut day = prior.unwrap_or(LegacyDay {
            date, first_ms: observed_ms, last_ms: observed_ms, pause_min, pause_after_min,
            limit_min, alarm: false, mail: false,
        });
        if observed_ms <= 0 { return Err(invalid("invalid observation time")); }
        day.first_ms = day.first_ms.min(observed_ms);
        day.last_ms = day.last_ms.max(observed_ms);
        day.pause_min = pause_min;
        day.pause_after_min = pause_after_min;
        day.limit_min = limit_min;
        let summary = crate::summarize_day(day.clone())?;
        let alarm_triggered = summary.warning_due;
        if alarm_triggered { day.alarm = true; }
        tx.execute(
            "INSERT INTO legacy_day VALUES (?1,?2,?3,?4,?5,?6,?7,?8)
             ON CONFLICT(day) DO UPDATE SET first_ms=excluded.first_ms,last_ms=excluded.last_ms,
             pause_min=excluded.pause_min,pause_after_min=excluded.pause_after_min,
             limit_min=excluded.limit_min,alarm=excluded.alarm,mail=excluded.mail",
            params![day.date, day.first_ms, day.last_ms, day.pause_min, day.pause_after_min,
                    day.limit_min, day.alarm, day.mail]).map_err(|_| CoreError::Storage)?;
        tx.commit().map_err(|_| CoreError::Storage)?;
        Ok(Observation { day, summary, alarm_triggered })
    }

    /// Update today's rule parameters without fabricating a beacon observation.
    pub fn configure_legacy(&self, date: String, pause_min: i64, pause_after_min: i64,
                            limit_min: i64) -> Result<(), CoreError> {
        let db = self.lock()?;
        if let Some(mut day) = db.query_row(&format!("{SELECT_DAY} WHERE day=?1"), [&date], read_day)
            .optional().map_err(|_| CoreError::Storage)? {
            day.pause_min = pause_min;
            day.pause_after_min = pause_after_min;
            day.limit_min = limit_min;
            day.validate()?;
            db.execute("UPDATE legacy_day SET pause_min=?1,pause_after_min=?2,limit_min=?3 WHERE day=?4",
                params![pause_min,pause_after_min,limit_min,date]).map_err(|_| CoreError::Storage)?;
        }
        Ok(())
    }

    /// The platform marks the notification only after confirmed delivery.
    pub fn mark_mail_sent(&self, date: String) -> Result<(), CoreError> {
        let count = self.lock()?.execute("UPDATE legacy_day SET mail=1 WHERE day=?1", [&date])
            .map_err(|_| CoreError::Storage)?;
        if count == 0 { return Err(CoreError::NotFound); }
        Ok(())
    }

    pub fn corrections(&self) -> Result<Vec<CorrectionRecord>, CoreError> {
        let db = self.lock()?;
        let mut stmt = db.prepare("SELECT day,old_first_ms,old_last_ms,new_first_ms,new_last_ms,changed_ms,reason
                                   FROM correction ORDER BY id").map_err(|_| CoreError::Storage)?;
        let rows = stmt.query_map([], |r| Ok(CorrectionRecord {
            date: r.get(0)?, original_first_ms: r.get(1)?, original_last_ms: r.get(2)?,
            corrected_first_ms: r.get(3)?, corrected_last_ms: r.get(4)?,
            changed_ms: r.get(5)?, reason: r.get(6)?,
        })).map_err(|_| CoreError::Storage)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(|_| CoreError::Storage)
    }

    /// Timezone/day coherence must be checked by the adapter against the
    /// historical local-day context. The store preserves warning flags.
    pub fn correct_legacy(&self, date: String, first_ms: i64, last_ms: i64,
                          changed_ms: i64, reason: Option<String>) -> Result<LegacyDay, CoreError> {
        if changed_ms < last_ms { return Err(invalid("corrected end is in the future")); }
        let mut db = self.lock()?;
        let tx = db.transaction().map_err(|_| CoreError::Storage)?;
        let mut day = tx.query_row(&format!("{SELECT_DAY} WHERE day=?1"), [&date], read_day)
            .optional().map_err(|_| CoreError::Storage)?.ok_or(CoreError::NotFound)?;
        let old_first = day.first_ms;
        let old_last = day.last_ms;
        day.first_ms = first_ms;
        day.last_ms = last_ms;
        day.validate()?;
        if first_ms != old_first || last_ms != old_last {
            tx.execute("UPDATE legacy_day SET first_ms=?1,last_ms=?2 WHERE day=?3",
                params![first_ms,last_ms,date]).map_err(|_| CoreError::Storage)?;
            tx.execute("INSERT INTO correction(day,old_first_ms,old_last_ms,new_first_ms,new_last_ms,changed_ms,reason)
                        VALUES (?1,?2,?3,?4,?5,?6,?7)",
                params![date,old_first,old_last,first_ms,last_ms,changed_ms,reason])
                .map_err(|_| CoreError::Storage)?;
        }
        tx.commit().map_err(|_| CoreError::Storage)?;
        Ok(day)
    }

    pub fn correction_count(&self) -> Result<i64, CoreError> {
        self.lock()?.query_row("SELECT COUNT(*) FROM correction", [], |r| r.get(0))
            .map_err(|_| CoreError::Storage)
    }
}
