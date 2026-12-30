package com.wfhub.cagatayldzz.data

import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.wfhub_core.TransportFailure
import uniffi.wfhub_core.failureKind
import uniffi.wfhub_core.failureMessageKey
import uniffi.wfhub_core.retryDelayMs

/** The transport. What the answers mean is the business of the Rust core (`uniffi.wfhub_core`). */
object Http {
  private const val TIMEOUT_MS = 30_000

  class StatusException(val status: Int) : Exception("HTTP $status")

  /** The translation key of the text for a failed load; `null` for a cancellation, which is not shown (the core decides). */
  fun messageKey(error: Throwable): String? = failureKind(transportFailure(error))?.let(::failureMessageKey)

  private fun transportFailure(error: Throwable): TransportFailure =
    if (error is StatusException) TransportFailure.Status(error.status.coerceAtLeast(0).toUShort())
    else TransportFailure.Thrown(generateSequence<Class<*>>(error.javaClass) { it.superclass }.map { it.name }.toList())

  /** Identical reads that run at the same time share one request. */
  private val reads = SingleFlight<Pair<String, Boolean>, Answer>(CoroutineScope(SupervisorJob() + Dispatchers.IO))

  suspend fun get(url: String): String {
    val answer = request(url)
    return answer.body ?: throw answer.failure()
  }

  /**
   * One answer, whatever it is: `status` is `null` when there was none (timeout, no network). `stale` is the first-party API's flag that its
   * copy of the game state is old. `body` is only there for a 2xx status.
   */
  class Answer(val status: Int?, val body: String?, val stale: Boolean, val error: Exception?, val retryAfter: String? = null) {
    fun failure(): Exception = error ?: StatusException(status ?: -1)
  }

  /**
   * The one way a read goes out. A transient failure is sent again after a wait (which failures and how long: `retry_delay_ms` of the
   * core). With `retryStatuses = false` an error status is returned at once and only a request that got no answer is sent again (the
   * live game state, where the core asks the other provider instead). The key is the address (the core builds them, so equal resources
   * have equal addresses) and that choice; every read sends the same headers.
   */
  suspend fun request(url: String, retryStatuses: Boolean = true): Answer =
    reads.run(url to retryStatuses) {
      var answer = send(url)
      var retries = 0u
      while (answer.body == null && (retryStatuses || answer.status == null)) {
        val failure = transportFailure(answer.failure())
        val wait = retryDelayMs(failure, retries, answer.retryAfter, System.currentTimeMillis() / 1000, Random.nextDouble()) ?: break
        delay(wait.toLong())
        answer = send(url)
        retries++
      }
      answer
    }

  private suspend fun send(url: String): Answer = withContext(Dispatchers.IO) {
    try {
      val connection = URL(url).openConnection() as HttpURLConnection
      try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Accept", "application/json")
        val status = connection.responseCode
        val stale = connection.getHeaderField("x-worldstate-stale") == "1"
        if (status in 200..299) Answer(status, connection.inputStream.bufferedReader().use { it.readText() }, stale, null)
        else Answer(status, null, stale, StatusException(status), connection.getHeaderField("Retry-After"))
      } finally {
        connection.disconnect()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Answer(null, null, false, e)
    }
  }

  /** `get`, but a failure is `null` (one failed request must not fail a whole screen). */
  suspend fun getOrNull(url: String): String? =
    try {
      get(url)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }

  /** POSTs JSON and returns the HTTP status. */
  suspend fun post(url: String, body: String): Int = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
      connection.requestMethod = "POST"
      connection.connectTimeout = TIMEOUT_MS
      connection.readTimeout = TIMEOUT_MS
      connection.doOutput = true
      connection.setRequestProperty("Content-Type", "application/json")
      connection.outputStream.use { it.write(body.toByteArray()) }
      connection.responseCode
    } finally {
      connection.disconnect()
    }
  }
}
