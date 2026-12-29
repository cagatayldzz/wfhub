//! Makes the crafting recipe dataset from the WFCD `warframe-items` files: the items of the catalogue categories, which list
//! their ingredients as `{uniqueName, itemCount}`, and `Components.json`, which names the parts that are not items themselves.
//!
//! ```text
//! recipes.json (index.json)    provenance, the number of recipes of each category, everything that was flagged
//! recipes/{category}.json      [{"name","imageName","slug"}, ...]
//! recipes/{category}/{c}.json  {"<slug>": {...recipe...}, ...}   (slugs that start with c)
//! ```
//!
//! A component with a `recipe` ("category/slug") has to be crafted first: these are the prerequisite relationships. The source
//! has no recipes for the parts in `Components.json` (a Warframe's Chassis, a weapon's barrel, ...), so they are leaves.

use crate::catalogue::{Published, assign_slugs, image_url};
use crate::routes::bucket_name;
use serde_json::{Map, Value, json};
use std::collections::{BTreeMap, BTreeSet, HashMap, HashSet};

/// Fields of the crafted item that are copied into its recipe (`null` when the source has none).
const FIELDS: [&str; 8] = ["masteryReq", "buildPrice", "buildTime", "skipBuildTimePrice", "buildQuantity", "consumeOnBuild", "bpCost", "marketCost"];

#[derive(Default)]
pub struct Category {
  pub list: Vec<Value>,
  /// First character of the slug -> slug -> recipe.
  pub buckets: BTreeMap<char, Map<String, Value>>,
}

pub struct Dataset {
  /// One entry for every category given, also those without recipes.
  pub categories: BTreeMap<String, Category>,
  /// Missing references, bad quantities, cycles and recipes that were left out.
  pub issues: Vec<Value>,
}

struct Recipe<'a> {
  category: &'a str,
  slug: String,
  id: &'a str,
  item: &'a Value,
  /// Component id -> quantity, in the order of the source. `None` when the source has no usable quantity.
  parts: Vec<(&'a str, Option<u64>)>,
}

fn text<'a>(value: &'a Value, field: &str) -> Option<&'a str> {
  value.get(field).and_then(Value::as_str).filter(|text| !text.is_empty())
}

/// The source may list a component more than once (Akbolto: two entries of one Bolto), so quantities are added up.
fn parts(components: &[Value]) -> Vec<(&str, Option<u64>)> {
  let mut parts: Vec<(&str, Option<u64>)> = Vec::new();
  for component in components {
    let id = text(component, "uniqueName").unwrap_or_default();
    let quantity = component.get("itemCount").and_then(Value::as_u64).filter(|count| *count > 0);
    match parts.iter_mut().find(|part| part.0 == id) {
      Some(part) => part.1 = part.1.zip(quantity).map(|(a, b)| a + b),
      None => parts.push((id, quantity)),
    }
  }
  parts
}

/// The ids that can be reached from `start` by following the craftable components.
fn reachable<'a>(start: &str, graph: &HashMap<&'a str, Vec<&'a str>>) -> HashSet<&'a str> {
  let mut seen = HashSet::new();
  let mut queue = graph.get(start).cloned().unwrap_or_default();
  while let Some(id) = queue.pop() {
    if seen.insert(id) {
      queue.extend(graph.get(id).into_iter().flatten().copied());
    }
  }
  seen
}

/// `categories` are (name, items) of the catalogue, `components` the items of `Components.json`, `published` the slugs of the
/// published catalogue by category, so that a recipe has the slug of its Codex entry.
pub fn make(categories: &[(&str, Vec<Value>)], components: &[Value], published: &BTreeMap<String, Published>) -> Dataset {
  let mut issues = Vec::new();

  // Every id a component can refer to. The items come last, so they win over a component of the same id.
  let mut known: HashMap<&str, &Value> = HashMap::new();
  for item in components.iter().chain(categories.iter().flat_map(|(_, items)| items)) {
    if let (Some(id), Some(_)) = (text(item, "uniqueName"), text(item, "name")) {
      known.insert(id, item);
    }
  }

  let mut recipes: Vec<Recipe> = Vec::new();
  let none = Published::new();
  for (category, items) in categories {
    for (item, slug) in items.iter().zip(assign_slugs(items, published.get(*category).unwrap_or(&none))) {
      let Some(list) = item.get("components").and_then(Value::as_array).filter(|list| !list.is_empty()) else { continue };
      let (Some(id), Some(_)) = (text(item, "uniqueName"), text(item, "name")) else {
        issues.push(json!({ "type": "unnamed-recipe", "category": category, "id": item.get("uniqueName") }));
        continue;
      };
      let Ok(slug) = slug else {
        issues.push(json!({ "type": "no-slug", "category": category, "id": id }));
        continue;
      };
      recipes.push(Recipe { category, slug, id, item, parts: parts(list) });
    }
  }

  // An item can be in two categories; a component then points to the first recipe.
  let mut paths: HashMap<&str, String> = HashMap::new();
  for recipe in &recipes {
    paths.entry(recipe.id).or_insert_with(|| format!("{}/{}", recipe.category, recipe.slug));
  }
  let graph: HashMap<&str, Vec<&str>> =
    recipes.iter().map(|recipe| (recipe.id, recipe.parts.iter().map(|part| part.0).filter(|id| paths.contains_key(id)).collect())).collect();

  let reach: HashMap<&str, HashSet<&str>> = graph.keys().map(|id| (*id, reachable(id, &graph))).collect();
  let mut cycles = BTreeSet::new();
  for (id, seen) in &reach {
    if seen.contains(id) {
      let mut members: Vec<&str> = seen.iter().copied().filter(|other| reach[other].contains(id)).collect();
      members.sort_unstable();
      cycles.insert(members);
    }
  }
  let cyclic: HashSet<&str> = cycles.iter().flatten().copied().collect();
  issues.extend(cycles.iter().map(|members| json!({ "type": "cycle", "ids": members })));

  let mut dataset = Dataset { categories: categories.iter().map(|(name, _)| (name.to_string(), Category::default())).collect(), issues };
  for recipe in recipes {
    let mut flags = BTreeSet::new();
    if cyclic.contains(recipe.id) {
      flags.insert("cycle");
    }
    let components: Vec<Value> = recipe
      .parts
      .iter()
      .map(|&(id, quantity)| {
        let part = known.get(id).copied();
        for (flag, bad) in [("missing-reference", part.is_none()), ("invalid-quantity", quantity.is_none())] {
          if bad {
            flags.insert(flag);
            dataset.issues.push(json!({ "type": flag, "recipe": recipe.id, "component": id }));
          }
        }
        json!({
          "id": id,
          "name": part.and_then(|part| text(part, "name")),
          "imageName": part.map(image_url).unwrap_or_default(),
          "quantity": quantity,
          "recipe": paths.get(id),
        })
      })
      .collect();

    let name = text(recipe.item, "name");
    let image = image_url(recipe.item);
    let mut detail = Map::new();
    detail.insert("id".into(), json!(recipe.id));
    detail.insert("name".into(), json!(name));
    detail.insert("category".into(), json!(recipe.category));
    detail.insert("slug".into(), json!(recipe.slug));
    detail.insert("imageName".into(), json!(image));
    for field in FIELDS {
      detail.insert(field.into(), recipe.item.get(field).cloned().unwrap_or(Value::Null));
    }
    detail.insert("components".into(), Value::Array(components));
    detail.insert("flags".into(), json!(flags));

    let Some(category) = dataset.categories.get_mut(recipe.category) else { continue };
    let Some(bucket) = bucket_name(&recipe.slug) else { continue };
    category.list.push(json!({ "name": name, "imageName": image, "slug": recipe.slug }));
    category.buckets.entry(bucket).or_default().insert(recipe.slug, Value::Object(detail));
  }
  dataset
}
