//! When a read that failed is sent again, the same for iOS and Android. The clients do the waiting and the sending (and only for
//! reads: a POST is never repeated); whether and after how long is decided here.
//!
//! - **Eligible.** A connection that could not be made or was lost, and the statuses that mean "not now": `408`, `429`, `500`,
//!   `502`, `503`, `504`. Not: other statuses (asking again would not change them), an unreadable answer, a certificate problem, a
//!   cancellation, and a timeout of the client (the user has already waited the whole time limit).
//! - **Bounded.** At most [`MAX_RETRIES`], with exponential backoff and jitter, so many devices do not come back at the same moment.
//! - **`Retry-After`.** The server's wait is honoured; when it is longer than [`MAX_DELAY_MS`] the request gives up instead of
//!   coming back earlier than asked (the screen's next refresh or the retry button asks again).
//!
//! The live game state has its own rule for a provider that answered with an error (`provider`): no retry, the other provider is asked.

use crate::{FailureKind, TransportFailure, failure_kind};
use chrono::DateTime;

/// How often one request is sent again at most.
pub const MAX_RETRIES: u32 = 2;
/// The longest wait before a retry (ms).
const MAX_DELAY_MS: u64 = 10_000;
/// The backoff before the first retry (ms), before jitter; it doubles with every retry.
const BASE_DELAY_MS: u64 = 500;
/// The most that is added to a `Retry-After` wait (ms).
const RETRY_AFTER_JITTER_MS: u64 = 500;

fn is_transient(failure: TransportFailure) -> bool {
  match &failure {
    TransportFailure::Status { status } => matches!(status, 408 | 429 | 500 | 502 | 503 | 504),
    // cannotFindHost, cannotConnectToHost, networkConnectionLost, dnsLookupFailed
    TransportFailure::UrlError { code } => matches!(code, -1006..=-1003),
    TransportFailure::Thrown { types } => {
      let certificate = types.iter().any(|name| name.ends_with(".SSLException"));
      !certificate && failure_kind(failure.clone()) == Some(FailureKind::Offline)
    }
    TransportFailure::Unreadable => false,
  }
}

/// The wait a `Retry-After` header asks for (ms): seconds or an HTTP date. `None` when there is no readable one.
fn asked_wait_ms(header: &str, now_unix: i64) -> Option<u64> {
  let header = header.trim();
  let seconds = match header.parse::<u64>() {
    Ok(seconds) => seconds,
    Err(_) => u64::try_from(DateTime::parse_from_rfc2822(header).ok()?.timestamp().saturating_sub(now_unix)).unwrap_or(0),
  };
  Some(seconds.saturating_mul(1000))
}

/// How long to wait (ms) before sending a failed read again; `None` when it is not sent again. `retries` is how often it was
/// already sent again, `retry_after` the header of the answer and `random` a number from 0 to 1 (the jitter).
#[uniffi::export]
pub fn retry_delay_ms(failure: TransportFailure, retries: u32, retry_after: Option<String>, now_unix: i64, random: f64) -> Option<u64> {
  if retries >= MAX_RETRIES || !is_transient(failure) {
    return None;
  }
  let random = if random.is_finite() { random.clamp(0.0, 1.0) } else { 0.5 };
  // Between half and all of the doubled base.
  let backoff = ((BASE_DELAY_MS << retries) as f64 * (0.5 + random / 2.0)) as u64;
  match retry_after.and_then(|header| asked_wait_ms(&header, now_unix)) {
    Some(asked) if asked > MAX_DELAY_MS => None,
    Some(asked) => Some(backoff.max(asked + (RETRY_AFTER_JITTER_MS as f64 * random) as u64).min(MAX_DELAY_MS)),
    None => Some(backoff),
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  const NOW: i64 = 1_445_412_470; // Wed, 21 Oct 2015 07:27:50 GMT

  fn status(status: u16) -> TransportFailure {
    TransportFailure::Status { status }
  }

  fn delay(failure: TransportFailure, retries: u32, retry_after: Option<&str>, random: f64) -> Option<u64> {
    retry_delay_ms(failure, retries, retry_after.map(str::to_string), NOW, random)
  }

  fn thrown(names: &[&str]) -> TransportFailure {
    TransportFailure::Thrown { types: names.iter().map(|name| name.to_string()).collect() }
  }

  #[test]
  fn the_wait_doubles_with_jitter_and_ends() {
    assert_eq!((delay(status(503), 0, None, 0.0), delay(status(503), 0, None, 1.0)), (Some(250), Some(500)));
    assert_eq!((delay(status(503), 1, None, 0.0), delay(status(503), 1, None, 1.0)), (Some(500), Some(1000)));
    assert_eq!(delay(status(503), MAX_RETRIES, None, 0.5), None);
    assert_eq!(delay(status(503), u32::MAX, None, 0.5), None);
    assert_eq!(delay(status(503), 0, None, f64::NAN), Some(375));
  }

  #[test]
  fn only_transient_failures_are_sent_again() {
    for code in [408, 429, 500, 502, 503, 504] {
      assert!(delay(status(code), 0, None, 0.5).is_some(), "{code}");
    }
    for code in [200, 301, 400, 401, 403, 404, 410, 422, 501] {
      assert_eq!(delay(status(code), 0, None, 0.5), None, "{code}");
    }
    for code in [-1003, -1004, -1005, -1006] {
      assert!(delay(TransportFailure::UrlError { code }, 0, None, 0.5).is_some(), "{code}");
    }
    // cancelled, timed out, not connected to the internet, untrusted certificate
    for code in [-999, -1001, -1009, -1202] {
      assert_eq!(delay(TransportFailure::UrlError { code }, 0, None, 0.5), None, "{code}");
    }
    assert!(delay(thrown(&["java.net.UnknownHostException", "java.io.IOException"]), 0, None, 0.5).is_some());
    assert!(delay(thrown(&["java.net.ConnectException", "java.net.SocketException", "java.io.IOException"]), 0, None, 0.5).is_some());
    for names in [
      &["java.net.SocketTimeoutException", "java.io.InterruptedIOException", "java.io.IOException"][..],
      &["javax.net.ssl.SSLHandshakeException", "javax.net.ssl.SSLException", "java.io.IOException"],
      &["java.util.concurrent.CancellationException"],
      &["org.json.JSONException"],
    ] {
      assert_eq!(delay(thrown(names), 0, None, 0.5), None, "{names:?}");
    }
    assert_eq!(delay(TransportFailure::Unreadable, 0, None, 0.5), None);
  }

  #[test]
  fn retry_after_is_honoured_or_the_request_gives_up() {
    assert_eq!(delay(status(429), 0, Some("3"), 0.0), Some(3000));
    assert_eq!(delay(status(429), 1, Some(" 3 "), 1.0), Some(3500));
    assert_eq!(delay(status(503), 0, Some("Wed, 21 Oct 2015 07:27:55 GMT"), 0.0), Some(5000));
    // Already over, or "now": the backoff still applies.
    assert_eq!(delay(status(503), 0, Some("Wed, 21 Oct 2015 07:00:00 GMT"), 1.0), Some(500));
    assert_eq!(delay(status(429), 0, Some("0"), 0.0), Some(250));
    assert_eq!(delay(status(429), 0, Some("10"), 1.0), Some(MAX_DELAY_MS));
    for long in ["11", "3600", "18446744073709551615", "Wed, 21 Oct 2015 08:00:00 GMT"] {
      assert_eq!(delay(status(429), 0, Some(long), 0.5), None, "{long}");
    }
    assert_eq!(delay(status(429), 0, Some("soon"), 0.0), Some(250), "an unreadable header is ignored");
    assert_eq!(delay(status(404), 0, Some("1"), 0.5), None);
  }
}
