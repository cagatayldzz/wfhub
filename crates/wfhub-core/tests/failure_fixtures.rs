//! The same failures as each client sees them must end up in the same category (`fixtures/network_failures.json`).

use serde_json::Value;
use wfhub_core::{FailureKind, TransportFailure, failure_kind};

/// One client's side of a fixture row, as the client would report it.
fn seen(side: &Value) -> TransportFailure {
  if let Some(status) = side["status"].as_u64() {
    TransportFailure::Status { status: status as u16 }
  } else if let Some(code) = side["urlError"].as_i64() {
    TransportFailure::UrlError { code: code as i32 }
  } else if let Some(types) = side["thrown"].as_array() {
    TransportFailure::Thrown { types: types.iter().map(|name| name.as_str().unwrap().to_string()).collect() }
  } else {
    assert_eq!(side, "unreadable", "unknown fixture side");
    TransportFailure::Unreadable
  }
}

#[test]
fn both_clients_map_each_failure_alike() {
  let rows: Vec<Value> = serde_json::from_str(include_str!("fixtures/network_failures.json")).unwrap();
  assert!(!rows.is_empty());
  for row in rows {
    let expected = match row["kind"].as_str() {
      None => None,
      Some("timeout") => Some(FailureKind::Timeout),
      Some("offline") => Some(FailureKind::Offline),
      Some("http") => Some(FailureKind::Http),
      Some("decoding") => Some(FailureKind::Decoding),
      Some(other) => panic!("unknown kind {other}"),
    };
    for client in ["ios", "android"] {
      assert_eq!(failure_kind(seen(&row[client])), expected, "{} on {client}", row["name"]);
    }
  }
}
