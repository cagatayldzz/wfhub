//! Why a request gave nothing to show, the same for iOS and Android. The clients report what they saw ([`TransportFailure`]); the
//! category and the text are decided here, so the words of the transport or the parser never reach the screen.

/// What a client saw.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum TransportFailure {
  /// An answer with a status that is not a success.
  Status { status: u16 },
  /// iOS: the code of a `URLError`.
  UrlError { code: i32 },
  /// Android: the class names of the thrown exception, its own first, then those of its superclasses.
  Thrown { types: Vec<String> },
  /// There was an answer, but it could not be read.
  Unreadable,
}

/// The categories of a failure the user is told about.
#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum FailureKind {
  /// The server took too long.
  Timeout,
  /// The server could not be reached.
  Offline,
  /// The server answered with an error.
  Http,
  /// The answer could not be read.
  Decoding,
  /// Only an old copy could be had. Not an error of a request: the clients learn it from the answer (`Verdict::AcceptStale`).
  Stale,
}

/// The category of a failure; `None` when the request was cancelled, which is not a failure and is not shown.
#[uniffi::export]
pub fn failure_kind(failure: TransportFailure) -> Option<FailureKind> {
  match failure {
    TransportFailure::Status { status: 408 | 504 } => Some(FailureKind::Timeout),
    TransportFailure::Status { .. } => Some(FailureKind::Http),
    TransportFailure::UrlError { code } => match code {
      -999 => None,                                 // cancelled
      -1001 => Some(FailureKind::Timeout),          // timedOut
      -1011 => Some(FailureKind::Http),             // badServerResponse
      -1017..=-1015 => Some(FailureKind::Decoding), // cannot decode or parse the response
      _ => Some(FailureKind::Offline),              // no network, unknown host, lost connection, TLS, ...
    },
    TransportFailure::Thrown { types } => {
      // The most specific known class decides: a `SocketTimeoutException` is also an `InterruptedIOException` and an `IOException`.
      for name in &types {
        match name.rsplit('.').next().unwrap_or(name) {
          "CancellationException" | "InterruptedException" => return None,
          "SocketTimeoutException" | "InterruptedIOException" => return Some(FailureKind::Timeout),
          "IOException" => return Some(FailureKind::Offline),
          _ => {}
        }
      }
      // Everything else was thrown while reading the answer (`JSONException`, `CoreException`).
      Some(FailureKind::Decoding)
    }
    TransportFailure::Unreadable => Some(FailureKind::Decoding),
  }
}

/// The translation key of the text shown for a category.
#[uniffi::export]
pub fn failure_message_key(kind: FailureKind) -> String {
  match kind {
    FailureKind::Timeout => "networkTimeout",
    FailureKind::Offline => "networkOffline",
    FailureKind::Http => "networkHttp",
    FailureKind::Decoding => "networkDecoding",
    FailureKind::Stale => "showingLastKnownData",
  }
  .to_string()
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn every_category_has_a_text_in_every_language() {
    use FailureKind::*;
    for kind in [Timeout, Offline, Http, Decoding, Stale] {
      let key = failure_message_key(kind);
      for language in crate::languages() {
        let text = crate::translate(language.code.clone(), key.clone());
        assert_ne!(text, key, "{kind:?} has no text");
        if language.code != "en" {
          assert_ne!(text, crate::translate("en".into(), key.clone()), "{kind:?} is not translated to {}", language.code);
        }
      }
    }
  }
}
