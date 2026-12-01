//! Makes the static data files of the WFHub API (`apps/wfhub-next/data`): the Codex catalogue (`catalogue`) and the name tables of the
//! worldState parser (`export-worldstate`). The API itself is TypeScript (`apps/wfhub-next/server`); the names here must stay the same as
//! `server/routes.ts` (the categories and the bucket of a slug) and `server/worldstate/names.ts` (the shard of a path).

pub mod catalogue;

/// The Codex categories (the lowercase names of the WFCD files).
pub const CATALOGUE_CATEGORIES: [&str; 24] = [
  "arcanes",
  "arch-gun",
  "arch-melee",
  "archwing",
  "enemy",
  "fish",
  "gear",
  "glyphs",
  "melee",
  "misc",
  "mods",
  "node",
  "pets",
  "primary",
  "quests",
  "railjack",
  "relics",
  "resources",
  "secondary",
  "sentinels",
  "sentinelweapons",
  "sigils",
  "skins",
  "warframes",
];

/// The first character of a slug names the file its item is in: `data/catalogue/{category}/{character}.json`.
pub fn bucket_name(slug: &str) -> Option<char> {
  slug.chars().next().filter(|c| c.is_ascii_lowercase() || c.is_ascii_digit())
}

/// The name files are split into this many shards, by the hash of the (normalised) path.
pub const SHARDS: u32 = 32;

/// The key under which a path is stored: lowercase, and without `/StoreItems` (the store has its own path for an item).
pub fn normalize(path: &str) -> String {
  let lower = path.to_ascii_lowercase();
  match lower.strip_prefix("/lotus/storeitems/") {
    Some(rest) => format!("/lotus/{rest}"),
    None => lower,
  }
}

/// The shard (FNV-1a) of a normalised path.
pub fn shard_of(normalized: &str) -> u32 {
  let mut hash: u32 = 0x811c_9dc5;
  for byte in normalized.bytes() {
    hash ^= u32::from(byte);
    hash = hash.wrapping_mul(0x0100_0193);
  }
  hash % SHARDS
}

/// The key of a description next to a name (`{path}|desc`).
pub fn desc_key(normalized: &str) -> String {
  format!("{normalized}|desc")
}

#[cfg(test)]
mod tests {
  use super::*;
  use crate::catalogue::slug;

  #[test]
  fn slugs_match_the_published_ones() {
    assert_eq!(slug("Excalibur Prime"), "excalibur-prime");
    assert_eq!(slug("Héllo, Wörld!"), "hello-world");
    assert_eq!(slug("  --A  B-- "), "a-b");
    assert_eq!(slug("!!!"), "");
  }

  #[test]
  fn shards_match_the_typescript_parser() {
    // The same values `server/worldstate/names.ts` computes (the TypeScript tests hold them against the data files).
    assert_eq!(normalize("/Lotus/StoreItems/Upgrades/Mods/X"), "/lotus/upgrades/mods/x");
    assert!(shard_of("/lotus/x") < SHARDS);
  }

  #[test]
  fn buckets_are_named_by_the_first_character() {
    assert_eq!(bucket_name("excalibur"), Some('e'));
    assert_eq!(bucket_name("9x"), Some('9'));
    assert_eq!(bucket_name("-x"), None);
  }
}
