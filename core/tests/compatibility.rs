use officebeacon_core::*;

fn d(date: &str, minutes: i64) -> LegacyDay {
    let first = 1_798_268_400_000;
    LegacyDay { date: date.into(), first_ms: first, last_ms: first+minutes*MINUTE,
        pause_min:45, pause_after_min:360, limit_min:570, alarm:false, mail:false }
}
fn e(day: LegacyDay, last: &str) -> ExportDay {
    ExportDay { day, first_local:"08:00:00".into(), last_local:last.into() }
}

#[test]
fn no_negative_or_premature_pause() {
    for min in [0,23,359] {
        let s=summarize_day(d("2026-12-21",min)).unwrap();
        assert_eq!(s.net_ms,min*MINUTE);
        assert_eq!(s.deducted_pause_min,0);
    }
}
#[test]
fn threshold_exact_millisecond() {
    let mut day=d("2026-12-21",360);
    day.last_ms-=1;
    assert_eq!(summarize_day(day.clone()).unwrap().net_ms,360*MINUTE-1);
    day.last_ms+=1;
    assert_eq!(summarize_day(day.clone()).unwrap().net_ms,315*MINUTE);
    day.last_ms+=MINUTE;
    assert_eq!(summarize_day(day).unwrap().net_ms,316*MINUTE);
}
#[test]
fn custom_pause_threshold() {
    let mut day=d("2026-12-21",419);
    day.pause_after_min=420;
    assert_eq!(summarize_day(day.clone()).unwrap().net_ms,419*MINUTE);
    day.last_ms+=MINUTE;
    assert_eq!(summarize_day(day).unwrap().net_ms,375*MINUTE);
}
#[test]
fn warning_before_pause_threshold_and_at_threshold() {
    let mut day=d("2026-12-21",300);
    day.limit_min=300;
    assert_eq!(summarize_day(day.clone()).unwrap().warning_deadline_ms,day.first_ms+300*MINUTE);
    assert!(summarize_day(day.clone()).unwrap().warning_due);
    day.limit_min=360;
    assert_eq!(summarize_day(day.clone()).unwrap().warning_deadline_ms,day.first_ms+405*MINUTE);
    assert!(!summarize_day(day).unwrap().warning_due);
}
#[test]
fn warning_exactly_9h30_net() {
    let mut day=d("2026-12-21",615);
    let s=summarize_day(day.clone()).unwrap();
    assert_eq!(s.net_ms,570*MINUTE);
    assert_eq!(s.gross_ms,615*MINUTE);
    assert!(s.warning_due);
    assert_eq!(s.warning_deadline_ms,day.last_ms);
    day.last_ms-=1;
    assert!(!summarize_day(day.clone()).unwrap().warning_due);
    day.last_ms+=1;
    day.alarm=true;
    assert!(!summarize_day(day).unwrap().warning_due);
}
#[test]
fn pause_bigger_than_gross_clamps_net() {
    let mut day=d("2026-12-21",10);
    day.pause_after_min=0;
    assert_eq!(summarize_day(day).unwrap().net_ms,0);
}
#[test]
fn invalid_inputs_fail_without_overflow() {
    let mut day=d("2026-02-31",10);
    assert!(summarize_day(day.clone()).is_err());
    day.date="2026-12-21".into();
    day.pause_min=i64::MAX;
    assert!(summarize_day(day.clone()).is_err());
    day.pause_min=45;
    day.last_ms=i64::MAX;
    assert!(summarize_day(day.clone()).is_err());
    day.last_ms=day.first_ms-1;
    assert!(summarize_day(day).is_err());
}
#[test]
fn csv_exact_reference() {
    let rows=monthly_csv(vec![e(d("2026-12-21",23),"08:23:00"),e(d("2026-12-22",615),"18:15:00")]).unwrap();
    assert_eq!(rows.len(),1);
    assert_eq!(rows[0].path,"/2026/OfficeBeacon_2026-12.csv");
    assert_eq!(rows[0].csv,format!("{CSV_HEADER}2026-12-21;08:00:00;08:23:00;23;0;23;0;0\n2026-12-22;08:00:00;18:15:00;615;45;570;0;0\n"));
}
#[test]
fn month_sorting_year_transition_and_duplicate_policy() {
    let dec=e(d("2026-12-22",330),"13:30:00");
    let jan=e(d("2027-01-01",540),"17:00:00");
    let dec2=e(d("2026-12-21",615),"18:15:00");
    let before=monthly_csv(vec![jan.clone(),dec.clone(),dec2.clone(),dec2.clone()]).unwrap();
    assert_eq!(before.len(),2);
    assert_eq!(before[0].path,"/2026/OfficeBeacon_2026-12.csv");
    assert_eq!(before[1].path,"/2027/OfficeBeacon_2027-01.csv");
    assert_eq!(before[0].csv.lines().count(),3);
    assert_eq!(before,monthly_csv(vec![dec2.clone(),dec.clone(),jan.clone()]).unwrap());
    assert!(monthly_csv(vec![dec2.clone(),e(d("2026-12-21",480),"16:00:00")]).is_err());
    assert!(monthly_csv(vec![]).unwrap().is_empty());
    let after=monthly_csv(vec![e(d("2026-12-21",480),"16:00:00"),dec,jan]).unwrap();
    assert_ne!(before[0],after[0]);
    assert_eq!(before[1],after[1]);
    assert!(after[0].csv.contains(";480;45;435;"));
}
#[test]
fn rejects_csv_injection_via_clock_or_date() {
    assert!(monthly_csv(vec![e(d("2026-12-21",10),"07:00;hello")]).is_err());
    assert!(monthly_csv(vec![e(d("2026-12-21\n",10),"08:10:00")]).is_err());
}
#[test]
fn union_overlapping_and_adjacent_intervals() {
    assert_eq!(union_duration_ms(vec![
        Interval{start_ms:20,end_ms:50},Interval{start_ms:0,end_ms:30},
        Interval{start_ms:50,end_ms:60},Interval{start_ms:70,end_ms:100},
        Interval{start_ms:5,end_ms:10}
    ]).unwrap(),90);
    assert_eq!(union_duration_ms(vec![]).unwrap(),0);
    assert!(union_duration_ms(vec![Interval{start_ms:10,end_ms:9}]).is_err());
}
#[test]
fn migration_preserves_flags_and_custom_parameters() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    let mut day=d("2026-12-21",30);
    day.alarm=true;day.mail=true;day.pause_after_min=420;
    assert_eq!(store.import_legacy(vec![day.clone()]).unwrap(),1);
    assert_eq!(store.days().unwrap(),vec![day]);
}
#[test]
fn invalid_import_rolls_back_all_rows() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    let valid=d("2026-12-21",30);
    let bad=d("invalid",30);
    assert!(store.import_legacy(vec![valid.clone(),bad]).is_err());
    assert!(store.days().unwrap().is_empty());
    assert_eq!(store.import_legacy(vec![valid]).unwrap(),1);
}
#[test]
fn duplicate_import_rolls_back_all_rows() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    assert!(store.import_legacy(vec![d("2026-12-21",30),d("2026-12-21",40)]).is_err());
    assert!(store.days().unwrap().is_empty());
}
#[test]
fn correction_is_transactional_and_migration_is_idempotent() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    let mut old=d("2026-12-21",30);
    old.alarm=true;old.mail=true;
    store.import_legacy(vec![old.clone()]).unwrap();
    let new_end=old.first_ms+480*MINUTE;
    let corrected=store.correct_legacy(old.date.clone(),old.first_ms,new_end,new_end+1,Some("manual".into())).unwrap();
    assert_eq!(summarize_day(corrected.clone()).unwrap().net_ms,435*MINUTE);
    assert!(corrected.alarm&&corrected.mail);
    assert_eq!(store.correction_count().unwrap(),1);
    store.import_legacy(vec![old]).unwrap();
    assert_eq!(store.days().unwrap(),vec![corrected.clone()]);
    assert!(store.correct_legacy(corrected.date.clone(),corrected.first_ms,new_end+1,new_end,None).is_err());
    assert_eq!(store.correction_count().unwrap(),1);
    assert_eq!(store.days().unwrap(),vec![corrected]);
}
#[test]
fn persistent_store_survives_reopen() {
    let path=std::env::temp_dir().join(format!("officebeacon-test-{}-{}.sqlite",std::process::id(),std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap().as_nanos()));
    let name=path.to_str().unwrap().to_string();
    {
        let store=TimeStore::open(name.clone()).unwrap();
        store.import_legacy(vec![d("2026-12-21",120)]).unwrap();
    }
    {
        let store=TimeStore::open(name.clone()).unwrap();
        assert_eq!(store.days().unwrap(),vec![d("2026-12-21",120)]);
        assert_eq!(store.import_legacy(vec![]).unwrap(),1);
    }
    std::fs::remove_file(path).unwrap();
}

#[test]
fn persisted_observation_triggers_only_once() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    let day=d("2026-12-21",0);
    let at=day.first_ms;
    let date=day.date.clone();
    assert!(!store.observe_legacy(date.clone(),at,45,360,570).unwrap().alarm_triggered);
    assert!(!store.observe_legacy(date.clone(),at+615*MINUTE-1,45,360,570).unwrap().alarm_triggered);
    let obs=store.observe_legacy(date.clone(),at+615*MINUTE,45,360,570).unwrap();
    assert!(obs.alarm_triggered&&obs.day.alarm);
    assert!(!store.observe_legacy(date.clone(),at+616*MINUTE,45,360,570).unwrap().alarm_triggered);
    store.mark_mail_sent(date.clone()).unwrap();
    assert!(store.days().unwrap()[0].mail);
    let obs=store.observe_legacy(date,at+617*MINUTE,45,360,570).unwrap();
    assert!(obs.day.mail && !obs.alarm_triggered);
}
#[test]
fn correction_history_keeps_original_values() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    let day=d("2026-12-21",30);
    store.import_legacy(vec![day.clone()]).unwrap();
    let end=day.first_ms+45*MINUTE;
    store.correct_legacy(day.date.clone(),day.first_ms,end,end+1,Some("manual".into())).unwrap();
    let history=store.corrections().unwrap();
    assert_eq!(history.len(),1);
    assert_eq!(history[0].original_last_ms,day.last_ms);
    assert_eq!(history[0].corrected_last_ms,end);
    assert_eq!(history[0].reason.as_deref(),Some("manual"));
}

#[test]
fn configure_does_not_fabricate_presence_or_clear_flags() {
    let store=TimeStore::open(":memory:".into()).unwrap();
    let mut day=d("2026-12-21",420);
    day.alarm=true;day.mail=true;
    store.import_legacy(vec![day.clone()]).unwrap();
    store.configure_legacy(day.date.clone(),30,360,600).unwrap();
    let result=store.days().unwrap().remove(0);
    assert_eq!((result.first_ms,result.last_ms),(day.first_ms,day.last_ms));
    assert!(result.alarm&&result.mail);
    assert_eq!(summarize_day(result).unwrap().net_ms,390*MINUTE);
    store.configure_legacy("2026-12-22".into(),45,360,570).unwrap();
    assert_eq!(store.days().unwrap().len(),1);
}
