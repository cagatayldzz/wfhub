import Foundation

/// Keeps the Tenno name, the platform and the market favorites in iCloud key-value storage, as the mastery checklist does with
/// its marks. The values stay in `UserDefaults` (every screen reads them from there); this only carries them across.
/// A default (nothing chosen yet) is never written over a choice, on this device or in iCloud.
/// Android has Auto Backup for the same preferences (`backup_rules.xml`).
@MainActor
final class ProfileSync {
  static let shared = ProfileSync()

  private struct Field {
    let key: String
    /// What the app shows while nothing was chosen.
    let fallback: String
    /// Whether going back to `fallback` is a choice to carry over: picking PC or removing every favorite is, an emptied name is not.
    let sendsFallback: Bool
    /// Joins two lists of a device that syncs for the first time.
    var isList = false
  }

  private let fields = [
    Field(key: "tennoName", fallback: "Tenno", sendsFallback: false),
    Field(key: "platform", fallback: "pc", sendsFallback: true),
    Field(key: "marketFavorites", fallback: "", sendsFallback: true, isList: true),
  ]
  private let cloud = NSUbiquitousKeyValueStore.default
  private let defaults = UserDefaults.standard
  private var observers: [NSObjectProtocol] = []
  private var syncing = false

  func start() {
    guard observers.isEmpty else { return }
    let center = NotificationCenter.default
    observers = [
      center.addObserver(forName: NSUbiquitousKeyValueStore.didChangeExternallyNotification, object: cloud, queue: .main) { [weak self] note in
        let reason = note.userInfo?[NSUbiquitousKeyValueStoreChangeReasonKey] as? Int
        Task { @MainActor in
          // Another Apple Account: what was agreed with the old one says nothing about this one.
          if reason == NSUbiquitousKeyValueStoreAccountChange { self?.forget() }
          self?.sync()
        }
      },
      center.addObserver(forName: UserDefaults.didChangeNotification, object: defaults, queue: .main) { [weak self] _ in
        Task { @MainActor in self?.sync() }
      },
    ]
    cloud.synchronize()
    sync()
  }

  private func forget() {
    for field in fields {
      defaults.removeObject(forKey: seenKey(field))
      defaults.removeObject(forKey: timeKey(field))
    }
  }

  private func seenKey(_ field: Field) -> String { "cloudsync.seen." + field.key }
  private func timeKey(_ field: Field) -> String { "cloudsync.time." + field.key }
  private func cloudKey(_ field: Field) -> String { "profile.v1." + field.key }

  private func sync() {
    guard !syncing else { return }
    syncing = true
    defer { syncing = false }
    var changed = false
    for field in fields where sync(field) { changed = true }
    if changed { WidgetPublisher.publish() }
  }

  /// Whether the value of this device was replaced by the one of iCloud.
  private func sync(_ field: Field) -> Bool {
    let local = defaults.string(forKey: field.key)
    let seen = defaults.string(forKey: seenKey(field))
    let time = defaults.double(forKey: timeKey(field))
    let stored = cloud.dictionary(forKey: cloudKey(field))
    let remote = (stored?["value"] as? String).map { (value: $0, time: stored?["time"] as? Double ?? 0) }
    let chosen = local != nil && local != field.fallback

    // First time on this device.
    guard let seen else {
      guard let remote else {
        if chosen, let local { send(field, local, at: Date().timeIntervalSince1970) }
        return false
      }
      if field.isList, chosen, let local, local != remote.value {
        var slugs: [String] = []
        for slug in (local + "," + remote.value).split(separator: ",").map(String.init) where !slugs.contains(slug) { slugs.append(slug) }
        let joined = slugs.prefix(20).joined(separator: ",")  // The core's `FAVORITE_LIMIT`.
        defaults.set(joined, forKey: field.key)
        send(field, joined, at: Date().timeIntervalSince1970)
        return true
      }
      return take(field, remote.value, at: remote.time, replacing: local)
    }

    // Changed here since the last time.
    if let local, local != seen, local != field.fallback || field.sendsFallback {
      send(field, local, at: Date().timeIntervalSince1970)
      return false
    }
    // Changed on another device.
    if let remote, remote.time > time { return take(field, remote.value, at: remote.time, replacing: local) }
    // iCloud lost the value or has an older one.
    if remote == nil || remote!.time < time, local == seen, let local { send(field, local, at: time) }
    return false
  }

  private func send(_ field: Field, _ value: String, at time: Double) {
    cloud.set(["value": value, "time": time] as [String: Any], forKey: cloudKey(field))
    defaults.set(value, forKey: seenKey(field))
    defaults.set(time, forKey: timeKey(field))
  }

  private func take(_ field: Field, _ value: String, at time: Double, replacing local: String?) -> Bool {
    defaults.set(value, forKey: seenKey(field))
    defaults.set(time, forKey: timeKey(field))
    guard value != local else { return false }
    defaults.set(value, forKey: field.key)
    return true
  }
}
