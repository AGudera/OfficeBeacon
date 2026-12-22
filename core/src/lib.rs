//! Shared OfficeBeacon domain logic. The host supplies clock and local calendar
//! context; this crate does not scan Bluetooth or invoke OS services.
#![forbid(unsafe_code)]
use chrono::NaiveDate;
use std::collections::BTreeMap;

mod store;
pub use store::{CorrectionRecord, Observation, TimeStore};

uniffi::setup_scaffolding!();

pub const MINUTE: i64 = 60_000;
pub const CSV_HEADER: &str =
    "Datum;FirstSeen;LastSeen;Anwesenheit_min;Pause_min;Netto_min;Alarm;Mail\n";

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CoreError {
    #[error("Invalid input: {detail}")]
    Invalid { detail: String },
    #[error("Storage operation failed")]
    Storage,
    #[error("Not found")]
    NotFound,
    #[error("Migration conflict: {detail}")]
    Conflict { detail: String },
}

fn invalid(message: impl Into<String>) -> CoreError {
    CoreError::Invalid { detail: message.into() }
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct LegacyDay {
    pub date: String,
    pub first_ms: i64,
    pub last_ms: i64,
    pub pause_min: i64,
    pub pause_after_min: i64,
    pub limit_min: i64,
    pub alarm: bool,
    pub mail: bool,
}

impl LegacyDay {
    fn validate(&self) -> Result<(), CoreError> {
        if self.date.len() != 10
            || NaiveDate::parse_from_str(&self.date, "%Y-%m-%d").is_err()
        {
            return Err(invalid("date must be a real ISO calendar day"));
        }
        if self.first_ms <= 0 || self.last_ms < self.first_ms {
            return Err(invalid("invalid start or end timestamp"));
        }
        let max_epoch = 253_402_300_799_999_i64; // 9999-12-31
        if self.last_ms > max_epoch {
            return Err(invalid("timestamp exceeds supported range"));
        }
        // Match the controls of the 0.1.3 Android app.
        if !(0..=240).contains(&self.pause_min)
            || !(0..=1439).contains(&self.pause_after_min)
            || !(1..=1200).contains(&self.limit_min)
            || self.pause_min + self.limit_min >= 1440
        {
            return Err(invalid("invalid pause or limit setting"));
        }
        Ok(())
    }
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct DaySummary {
    pub gross_ms: i64,
    pub deducted_pause_min: i64,
    pub net_ms: i64,
    pub warning_deadline_ms: i64,
    pub warning_due: bool,
}

/// Compatibility calculation for historical First Seen / Last Seen records.
/// Preserve the 0.1.3 threshold behavior; explicit pause intervals are a
/// separate future mode. Do not equate elapsed presence with actual work.
#[uniffi::export]
pub fn summarize_day(day: LegacyDay) -> Result<DaySummary, CoreError> {
    day.validate()?;
    let gross = day.last_ms - day.first_ms;
    let pause = if gross >= day.pause_after_min * MINUTE { day.pause_min } else { 0 };
    let net = (gross - pause * MINUTE).max(0);
    let deadline = day.first_ms
        + (day.limit_min + if day.limit_min >= day.pause_after_min { day.pause_min } else { 0 }) * MINUTE;
    Ok(DaySummary {
        gross_ms: gross,
        deducted_pause_min: pause,
        net_ms: net,
        warning_deadline_ms: deadline,
        warning_due: !day.alarm && net >= day.limit_min * MINUTE,
    })
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct ExportDay {
    pub day: LegacyDay,
    /// Host supplies local clock labels in HH:mm:ss, not the current timezone.
    pub first_local: String,
    pub last_local: String,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct MonthlyFile {
    pub path: String,
    pub csv: String,
}

fn valid_clock(s: &str) -> bool {
    s.len() == 8 && chrono::NaiveTime::parse_from_str(s, "%H:%M:%S").is_ok()
}

/// Generate the same Dropbox month layout as 0.1.3. Identical duplicate
/// records are harmless; conflicting duplicates are rejected, not silently lost.
#[uniffi::export]
pub fn monthly_csv(days: Vec<ExportDay>) -> Result<Vec<MonthlyFile>, CoreError> {
    let mut sorted = BTreeMap::<String, ExportDay>::new();
    for row in days {
        row.day.validate()?;
        if !valid_clock(&row.first_local) || !valid_clock(&row.last_local) {
            return Err(invalid("invalid local clock format"));
        }
        if let Some(old) = sorted.get(&row.day.date) {
            if old != &row {
                return Err(CoreError::Conflict { detail: "duplicate calendar day".into() });
            }
        } else {
            sorted.insert(row.day.date.clone(), row);
        }
    }
    let mut months = BTreeMap::<String, String>::new();
    for (date, row) in sorted {
        let s = summarize_day(row.day.clone())?;
        let path = format!("/{}/OfficeBeacon_{}.csv", &date[..4], &date[..7]);
        let csv = months.entry(path).or_insert_with(|| CSV_HEADER.to_owned());
        use std::fmt::Write as _;
        writeln!(
            csv, "{};{};{};{};{};{};{};{}",
            date, row.first_local, row.last_local, s.gross_ms / MINUTE,
            s.deducted_pause_min, s.net_ms / MINUTE, u8::from(row.day.alarm), u8::from(row.day.mail)
        ).map_err(|_| CoreError::Storage)?;
    }
    Ok(months.into_iter().map(|(path, csv)| MonthlyFile { path, csv }).collect())
}

/// Basic interval union for upcoming zone/session mode. Normalized UTC intervals
/// are half-open, [start,end); overlapping or adjacent ranges are counted once.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct Interval {
    pub start_ms: i64,
    pub end_ms: i64,
}

#[uniffi::export]
pub fn union_duration_ms(mut intervals: Vec<Interval>) -> Result<i64, CoreError> {
    if intervals.iter().any(|i| i.start_ms < 0 || i.end_ms < i.start_ms) {
        return Err(invalid("invalid interval"));
    }
    intervals.sort_by_key(|i| (i.start_ms, i.end_ms));
    let mut merged: Option<Interval> = None;
    let mut total = 0_i64;
    for i in intervals {
        match merged.as_mut() {
            None => merged = Some(i),
            Some(last) if i.start_ms <= last.end_ms => last.end_ms = last.end_ms.max(i.end_ms),
            Some(last) => {
                total = total.checked_add(last.end_ms - last.start_ms)
                    .ok_or_else(|| invalid("duration overflow"))?;
                merged = Some(i);
            }
        }
    }
    if let Some(last) = merged {
        total = total.checked_add(last.end_ms - last.start_ms)
            .ok_or_else(|| invalid("duration overflow"))?;
    }
    Ok(total)
}
