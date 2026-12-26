package com.wfhub.cagatayldzz.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.wfhub_core.TransportFailure
import uniffi.wfhub_core.failureKind
import uniffi.wfhub_core.failureMessageKey

/** The transport. What the answers mean is the business of the Rust core (`uniffi.wfhub_core`). */
object Http {
  private const val TIMEOUT_MS = 30_000

  class StatusException(val status: Int) : Exception("HTTP $status")

  /** The translation key of the text for a failed load; `null` for a cancellation, which is not shown (the core decides). */
  fun messageKey(error: Throwable): String? {
    val failure =
      if (error is StatusException) TransportFailure.Status(error.status.coerceAtLeast(0).toUShort())
      else TransportFailure.Thrown(generateSequence<Class<*>>(error.javaClass) { it.superclass }.map { it.name }.toList())
    return failureKind(failure)?.let(::failureMessageKey)
  }

  suspend fun get(url: String): String = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
      connection.connectTimeout = TIMEOUT_MS
      connection.readTimeout = TIMEOUT_MS
      connection.setRequestProperty("Accept", "application/json")
      val status = connection.responseCode
      if (status !in 200..299) throw StatusException(status)
      connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
      connection.disconnect()
    }
  }

  /**
   * One answer, whatever it is: `status` is `null` when there was none (timeout, no network). `stale` is the first-party API's flag that its
   * copy of the game state is old. `body` is only there for a 2xx status.
   */
  class Answer(val status: Int?, val body: String?, val stale: Boolean, val error: Exception?) {
    fun failure(): Exception = error ?: StatusException(status ?: -1)
  }

  suspend fun request(url: String): Answer = withContext(Dispatchers.IO) {
    try {
      val connection = URL(url).openConnection() as HttpURLConnection
      try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Accept", "application/json")
        val status = connection.responseCode
        val stale = connection.getHeaderField("x-worldstate-stale") == "1"
        if (status in 200..299) Answer(status, connection.inputStream.bufferedReader().use { it.readText() }, stale, null)
        else Answer(status, null, stale, StatusException(status))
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
