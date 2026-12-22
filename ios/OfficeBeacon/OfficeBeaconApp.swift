import SwiftUI
import CoreLocation
import UserNotifications

/// Experimental: uses region events in the background, ranging only while
/// active. Exit timestamps are estimates, not the last advertisement.
struct Attendance: Codable, Identifiable {
    var id: String
    var first: Date
    var last: Date
    var estimatedExit = false
    var pause = 45
    var pauseAfter = 360
    var warning = 570
    var notified = false
    var gross: Int { max(0, Int(last.timeIntervalSince(first) / 60)) }
    var deducted: Int { gross >= pauseAfter ? pause : 0 }
    var net: Int { max(0, gross - deducted) }
    var deadline: Date { first.addingTimeInterval(Double(warning + (warning >= pauseAfter ? pause : 0)) * 60) }
}

final class Monitor: NSObject, ObservableObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private let constraint = CLBeaconIdentityConstraint(uuid: UUID(uuidString: "42A00000-2026-4000-8000-000000000001")!, major: 1, minor: 1)
    private lazy var region = CLBeaconRegion(beaconIdentityConstraint: constraint, identifier: "OfficeBeacon")
    @Published var days: [Attendance] = []
    @Published var present = false
    @Published var enabled = UserDefaults.standard.bool(forKey: "enabled")
    @Published var status = "Nicht gestartet"
    @Published var pause = UserDefaults.standard.object(forKey: "pause") as? Int ?? 45
    @Published var pauseAfter = UserDefaults.standard.object(forKey: "pauseAfter") as? Int ?? 360
    @Published var warning = UserDefaults.standard.object(forKey: "warning") as? Int ?? 570
    private var active = false
    private var rangedAt: Date?
    private let dayFormatter: DateFormatter = {
        let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd"; return f
    }()
    override init() {
        super.init()
        if let d = UserDefaults.standard.data(forKey: "days"),
           let restored = try? JSONDecoder().decode([Attendance].self, from: d) { days = restored }
        manager.delegate = self
        if enabled { beginMonitoring() }
    }
    private func persist() {
        if let data = try? JSONEncoder().encode(days) { UserDefaults.standard.set(data, forKey: "days") }
    }
    private func day(_ date: Date) -> String { dayFormatter.string(from: date) }
    var today: Attendance? { days.first { $0.id == day(Date()) } }
    func saveSettings() {
        UserDefaults.standard.set(pause, forKey: "pause")
        UserDefaults.standard.set(pauseAfter, forKey: "pauseAfter")
        UserDefaults.standard.set(warning, forKey: "warning")
        if let index = days.firstIndex(where: { $0.id == day(Date()) }) {
            days[index].pause = pause; days[index].pauseAfter = pauseAfter; days[index].warning = warning
            persist()
            if present { schedule(days[index]) }
        }
    }
    func start() {
        enabled = true; UserDefaults.standard.set(true, forKey: "enabled")
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { _, _ in }
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse: manager.requestAlwaysAuthorization()
        default: break
        }
        beginMonitoring()
    }
    private func beginMonitoring() {
        guard enabled, CLLocationManager.isMonitoringAvailable(for: CLBeaconRegion.self) else { return }
        guard manager.authorizationStatus == .authorizedAlways || manager.authorizationStatus == .authorizedWhenInUse else {
            status = "Standortberechtigung erforderlich"; return
        }
        region.notifyOnEntry = true; region.notifyOnExit = true
        manager.startMonitoring(for: region); manager.requestState(for: region)
        if active { manager.startRangingBeacons(satisfying: constraint) }
        status = "Suche nach OfficeBeacon"
    }
    func stop() {
        enabled = false; UserDefaults.standard.set(false, forKey: "enabled")
        manager.stopMonitoring(for: region); manager.stopRangingBeacons(satisfying: constraint)
        present = false; status = "Erfassung gestoppt"; cancelWarning()
    }
    func setActive(_ value: Bool) {
        active = value
        if value && enabled { beginMonitoring() }
        else { manager.stopRangingBeacons(satisfying: constraint) }
    }
    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        if enabled { beginMonitoring() }
    }
    private func positive(_ now: Date) {
        guard enabled else { return }
        let wasPresent = present
        present = true; status = "Im Büro"
        let key = day(now)
        let isNewDay = !days.contains(where: { $0.id == key })
        if let i = days.firstIndex(where: { $0.id == key }) {
            days[i].last = max(days[i].last, now); days[i].estimatedExit = false
        } else {
            days.append(Attendance(id: key, first: now, last: now, pause: pause, pauseAfter: pauseAfter, warning: warning))
        }
        persist()
        if let record = today, !wasPresent || isNewDay { schedule(record) }
    }
    private func leave() {
        guard enabled else { return }
        // iOS reports region transitions with latency. Record the event
        // explicitly as an estimate; do not pretend it is a packet timestamp.
        if present, let i = days.firstIndex(where: { $0.id == day(Date()) }) {
            if Date() >= days[i].deadline { days[i].notified = true }
            days[i].last = max(days[i].last, Date()); days[i].estimatedExit = true; persist()
        }
        present = false; status = "Außer Reichweite"; cancelWarning()
    }
    func locationManager(_ manager: CLLocationManager, didEnterRegion region: CLRegion) {
        if region.identifier == self.region.identifier { positive(Date()) }
    }
    func locationManager(_ manager: CLLocationManager, didExitRegion region: CLRegion) {
        if region.identifier == self.region.identifier { leave() }
    }
    func locationManager(_ manager: CLLocationManager, didDetermineState state: CLRegionState, for region: CLRegion) {
        guard enabled, region.identifier == self.region.identifier else { return }
        if state == .inside { positive(Date()) }
        else if state == .outside { leave() }
    }
    func locationManager(_ manager: CLLocationManager, didRange beacons: [CLBeacon], satisfying beaconConstraint: CLBeaconIdentityConstraint) {
        let now = Date()
        if beacons.contains(where: { $0.rssi != 0 }), rangedAt.map({ now.timeIntervalSince($0) >= 5 }) ?? true {
            rangedAt = now; positive(now)
        }
    }
    func locationManager(_ manager: CLLocationManager, monitoringDidFailFor region: CLRegion?, withError error: Error) {
        status = "Regionserkennung fehlgeschlagen: " + error.localizedDescription
    }
    private func cancelWarning() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["office-warning"])
    }
    private func schedule(_ record: Attendance) {
        cancelWarning()
        guard present, !record.notified else { return }
        // Best effort: local notification may still fire if an exit event is
        // late or absent. Background ranging is not continuous on iOS.
        let delay = max(1, record.deadline.timeIntervalSinceNow)
        let content = UNMutableNotificationContent()
        content.title = "OfficeBeacon"
        content.body = "Geschätzte Warnzeit erreicht. Bitte Anwesenheit prüfen."
        content.sound = .default
        let request = UNNotificationRequest(identifier: "office-warning", content: content, trigger: UNTimeIntervalNotificationTrigger(timeInterval: delay, repeats: false))
        UNUserNotificationCenter.current().add(request) { _ in }
    }
    func exportCSV() -> String {
        let time = DateFormatter(); time.dateFormat = "HH:mm:ss"
        return "Datum;FirstSeen;LastSeen;Anwesenheit_min;Pause_min;Netto_min;Exit_geschaetzt\n" +
            days.sorted { $0.id < $1.id }.map { "\($0.id);\(time.string(from: $0.first));\(time.string(from: $0.last));\($0.gross);\($0.deducted);\($0.net);\($0.estimatedExit ? 1 : 0)" }.joined(separator: "\n")
    }
}

@main
struct OfficeBeaconApp: App {
    @StateObject private var monitor = Monitor()
    @Environment(\.scenePhase) private var phase
    var body: some Scene {
        WindowGroup {
            NavigationStack {
                Form {
                    Section("Anwesenheit") {
                        Text(monitor.status)
                        if let day = monitor.today {
                            Text(String(format: "%d:%02d h netto", day.net / 60, day.net % 60)).font(.largeTitle).foregroundStyle(.green)
                            LabeledContent("First Seen", value: day.first.formatted(date: .omitted, time: .standard))
                            LabeledContent(day.estimatedExit ? "Letzter Austritt (geschätzt)" : "Letzter Empfang / Eintritt", value: day.last.formatted(date: .omitted, time: .standard))
                            LabeledContent("Warnzeit", value: day.deadline.formatted(date: .omitted, time: .shortened))
                        }
                        Button(monitor.enabled ? "Erfassung stoppen" : "Erfassung starten") {
                            if monitor.enabled { monitor.stop() } else { monitor.start() }
                        }
                    }
                    Section("Arbeitszeit") {
                        Stepper("Pause: \(monitor.pause) min", value: $monitor.pause, in: 0...240, step: 5)
                        Stepper("Pause ab: \(monitor.pauseAfter) min", value: $monitor.pauseAfter, in: 0...1200, step: 15)
                        Stepper("Warnung netto: \(monitor.warning) min", value: $monitor.warning, in: 15...1200, step: 15)
                        Button("Speichern") { monitor.saveSettings() }
                    }
                    Section("Verlauf") {
                        ForEach(monitor.days.sorted { $0.id > $1.id }) { day in
                            LabeledContent(day.id, value: "\(day.net) min netto")
                        }
                        ShareLink(item: monitor.exportCSV(), subject: Text("OfficeBeacon CSV"), message: Text("Anwesenheitsprotokoll"))
                    }
                    Section("Entwicklungsstand") { Text("Experimenteller iOS-Prototyp. Hintergrundereignisse sind nicht mit einem kontinuierlichen BLE-Scan gleichzusetzen.").foregroundStyle(.secondary) }
                }.navigationTitle("OfficeBeacon")
            }
            .onAppear { monitor.setActive(phase == .active) }
            .onChange(of: phase) { monitor.setActive($0 == .active) }
        }
    }
}
