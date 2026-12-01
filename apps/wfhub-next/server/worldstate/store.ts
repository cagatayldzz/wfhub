// Trade: Baro Ki'Teer, daily deals, flash sales and the Steel Path honors. Port of store.rs.
import type { Names } from "./names";
import {
  array,
  bool,
  divEuclid,
  iso,
  type J,
  ms,
  number,
  oid,
  remEuclid,
  text,
  timed,
} from "./value";

export function voidTrader(raw: J, now: number, names: Names): J {
  const trader = array(raw, "VoidTraders")[0];
  if (!trader) return {};
  const activation = ms(trader.Activation);
  const expiry = ms(trader.Expiry);
  const map = timed(oid(trader), activation, expiry);
  const node = text(trader, "Node");
  const character = text(trader, "Character").includes("Baro")
    ? "Baro Ki'Teer"
    : text(trader, "Character");
  const inventory = (Array.isArray(trader.Manifest) ? trader.Manifest : []).map(
    (entry: J) => ({
      item: names.text(text(entry, "ItemType")),
      ducats: number(entry, "PrimePrice"),
      credits: number(entry, "RegularPrice"),
    })
  );
  const started = activation !== undefined && activation <= now;
  map.character = character;
  map.location = names.node(node);
  map.nodeKey = node;
  map.inventory = started ? inventory : [];
  return map;
}

export function dailyDeals(raw: J, names: Names): J {
  return array(raw, "DailyDeals").map((deal) => {
    const expiry = ms(deal.Expiry);
    const map = timed(`dailyDeal${expiry ?? 0}`, ms(deal.Activation), expiry);
    map.item = names.text(text(deal, "StoreItem"));
    map.sku = text(deal, "StoreItem");
    map.originalPrice = number(deal, "OriginalPrice");
    map.salePrice = number(deal, "SalePrice");
    map.discount = number(deal, "Discount");
    map.total = number(deal, "AmountTotal");
    map.sold = number(deal, "AmountSold");
    return map;
  });
}

export function flashSales(raw: J, now: number, names: Names): J {
  const list: J[] = [];
  for (const sale of array(raw, "FlashSales")) {
    const activation = ms(sale.StartDate);
    const expiry = ms(sale.EndDate);
    if (
      (expiry !== undefined && expiry < now) ||
      (activation !== undefined && activation > now)
    )
      continue;
    const map = timed(
      `${text(sale, "TypeName")}${expiry ?? 0}`,
      activation,
      expiry
    );
    map.item = names.text(text(sale, "TypeName"));
    map.discount = number(sale, "Discount");
    map.regularOverride = number(sale, "RegularOverride");
    map.premiumOverride = number(sale, "PremiumOverride");
    map.isShownInMarket = bool(sale, "ShowInMarket");
    map.isFeatured = bool(sale, "Featured");
    map.isPopular = bool(sale, "Popular");
    list.push(map);
  }
  return list;
}

export function steelPath(now: number, names: Names): J {
  const START = 1_605_484_800_000; // 2020-11-16T00:00:00Z, a Monday
  const WEEK = 604_800_000;
  const steel = names.tables?.steelPath ?? null;
  const rotation: J[] = Array.isArray(steel?.rotation) ? steel.rotation : [];
  const evergreens = steel?.evergreen ?? [];
  const weeks = divEuclid(now - START, WEEK);
  const index = rotation.length === 0 ? 0 : remEuclid(weeks, rotation.length);
  const activation = START + weeks * WEEK;
  const expiry = activation + WEEK - 1000;
  const day = divEuclid(now, 86_400_000) * 86_400_000;
  return {
    currentReward: rotation[index] ?? null,
    activation: iso(activation),
    expiry: iso(expiry),
    rotation,
    evergreens,
    incursions: {
      id: `spi:${day}`,
      activation: iso(day),
      expiry: iso(day + 86_399_000),
    },
  };
}
