import Foundation

/// One operation per key at a time: callers that arrive while it runs wait for the same result. It runs in its own task, not in a
/// caller's, so a caller that is cancelled leaves (with nil) without ending it for the others; when the last one leaves, it is
/// cancelled. Nothing is kept after it is over, so the next call (after a failure too) starts a new one.
actor SingleFlight<Key: Hashable & Sendable, Value: Sendable> {
  private struct Flight {
    let id: UUID
    var task: Task<Void, Never>?
    var waiting: [UUID: CheckedContinuation<Value?, Never>] = [:]
  }

  private var flights: [Key: Flight] = [:]

  /// The result of the operation for `key`, starting `work` when none runs; nil when this caller was cancelled.
  func run(_ key: Key, _ work: @escaping @Sendable () async -> Value) async -> Value? {
    let caller = UUID()
    return await withTaskCancellationHandler {
      await withCheckedContinuation { continuation in
        join(key, caller, continuation, work)
      }
    } onCancel: {
      Task { await self.leave(key, caller) }
    }
  }

  private func join(
    _ key: Key, _ caller: UUID, _ continuation: CheckedContinuation<Value?, Never>, _ work: @escaping @Sendable () async -> Value
  ) {
    // `leave` cannot run before this: it waits for the actor.
    guard !Task.isCancelled else { return continuation.resume(returning: nil) }
    if flights[key] != nil {
      flights[key]?.waiting[caller] = continuation
      return
    }
    let id = UUID()
    flights[key] = Flight(id: id, waiting: [caller: continuation])
    flights[key]?.task = Task {
      let value = await work()
      finish(key, id, value)
    }
  }

  private func finish(_ key: Key, _ id: UUID, _ value: Value) {
    // A flight everybody left is gone already, and another one may have its key.
    guard let flight = flights[key], flight.id == id else { return }
    flights[key] = nil
    for continuation in flight.waiting.values { continuation.resume(returning: value) }
  }

  private func leave(_ key: Key, _ caller: UUID) {
    guard let continuation = flights[key]?.waiting.removeValue(forKey: caller) else { return }
    continuation.resume(returning: nil)
    if flights[key]?.waiting.isEmpty == true {
      flights[key]?.task?.cancel()
      flights[key] = nil
    }
  }
}
