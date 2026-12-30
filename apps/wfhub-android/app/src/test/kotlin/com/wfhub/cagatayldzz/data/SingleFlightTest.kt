package com.wfhub.cagatayldzz.data

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleFlightTest {
  private val flights = SingleFlight<String, String>(CoroutineScope(SupervisorJob()))

  @Test
  fun concurrentReadsShareOneOperation() = runBlocking {
    var runs = 0
    val gate = CompletableDeferred<String>()
    val callers = List(3) { async(start = CoroutineStart.UNDISPATCHED) { flights.run("a") { runs++; gate.await() } } }
    val other = async(start = CoroutineStart.UNDISPATCHED) { flights.run("b") { "other" } }
    gate.complete("answer")
    assertEquals(List(3) { "answer" }, callers.awaitAll())
    assertEquals("other", other.await())
    assertEquals(1, runs)
    // Nothing is kept: the next read asks again.
    assertEquals("new", flights.run("a") { "new" })
  }

  @Test
  fun aCallerThatLeavesDoesNotEndItForTheOthers() = runBlocking {
    val gate = CompletableDeferred<String>()
    val first = async(start = CoroutineStart.UNDISPATCHED) { flights.run("a") { gate.await() } }
    val second = async(start = CoroutineStart.UNDISPATCHED) { flights.run("a") { "not started" } }
    first.cancelAndJoin()
    gate.complete("answer")
    assertEquals("answer", second.await())
  }

  @Test
  fun whenTheLastCallerLeavesTheOperationIsCancelled() = runBlocking {
    val cancelled = CompletableDeferred<Unit>()
    val started = CompletableDeferred<Unit>()
    val caller = async {
      flights.run("a") {
        try {
          started.complete(Unit)
          awaitCancellation()
        } finally {
          cancelled.complete(Unit)
        }
      }
    }
    started.await()
    caller.cancelAndJoin()
    cancelled.await()
    assertEquals("new", flights.run("a") { "new" })
  }

  @Test
  fun aFailureIsSharedAndCanBeTriedAgain() = runBlocking {
    val gate = CompletableDeferred<Unit>()
    val scope = CoroutineScope(SupervisorJob())
    val callers = List(2) { scope.async(start = CoroutineStart.UNDISPATCHED) { flights.run("a") { gate.await(); throw IOException("down") } } }
    yield()
    gate.complete(Unit)
    for (caller in callers) assertTrue(runCatching { caller.await() }.exceptionOrNull() is IOException)
    assertEquals("back", flights.run("a") { "back" })
  }
}
