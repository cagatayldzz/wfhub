package com.wfhub.cagatayldzz.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * One operation per key at a time: callers that arrive while it runs wait for the same result. It runs in `scope`, not in a caller, so a
 * caller that is cancelled leaves without ending it for the others; when the last one leaves, it is cancelled. Nothing is kept after it
 * is over, so the next call (after a failure too) starts a new one.
 */
class SingleFlight<K, V>(private val scope: CoroutineScope) {
  private class Flight<V>(val result: Deferred<V>) {
    var waiting = 0
  }

  private val flights = HashMap<K, Flight<V>>()

  suspend fun run(key: K, block: suspend () -> V): V {
    val flight = synchronized(flights) {
      val running = flights[key]?.takeUnless { it.result.isCompleted }
      val flight = running ?: Flight(scope.async(start = CoroutineStart.LAZY) { block() }).also { flights[key] = it }
      flight.waiting++
      flight
    }
    try {
      return flight.result.await()
    } finally {
      synchronized(flights) {
        flight.waiting--
        if (flight.waiting == 0 || flight.result.isCompleted) {
          if (flights[key] === flight) flights.remove(key)
        }
        if (flight.waiting == 0) flight.result.cancel()
      }
    }
  }
}
