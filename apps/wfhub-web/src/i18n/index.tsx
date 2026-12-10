import { createContext, type ReactNode, useContext } from "react";

import { de } from "./de";
import { type Dict, en } from "./en";
import { es } from "./es";
import { fr } from "./fr";
import { it } from "./it";
import { ja } from "./ja";
import { ko } from "./ko";
import { pl } from "./pl";
import { pt } from "./pt";
import { ru } from "./ru";
import { th } from "./th";
import { tr } from "./tr";
import { uk } from "./uk";
import { zh } from "./zh";
import { zhHant } from "./zh-Hant";

/** The languages of the site, with their name in their own language. English is the default (the root of the site), the others live under `/<code>`. */
export const LANGS = [
  { code: "en", name: "English" },
  { code: "tr", name: "Türkçe" },
  { code: "de", name: "Deutsch" },
  { code: "fr", name: "Français" },
  { code: "es", name: "Español" },
  { code: "it", name: "Italiano" },
  { code: "pt", name: "Português" },
  { code: "ru", name: "Русский" },
  { code: "pl", name: "Polski" },
  { code: "uk", name: "Українська" },
  { code: "ja", name: "日本語" },
  { code: "ko", name: "한국어" },
  { code: "th", name: "ไทย" },
  { code: "zh", name: "简体中文" },
  { code: "zh-Hant", name: "繁體中文" },
] as const;

export type Lang = (typeof LANGS)[number]["code"];

export const DEFAULT_LANG: Lang = "en";

const dicts: Record<Lang, Dict> = {
  en,
  tr,
  de,
  fr,
  es,
  it,
  pt,
  ru,
  pl,
  uk,
  ja,
  ko,
  th,
  zh,
  "zh-Hant": zhHant,
};

/** The pages that exist in every language (the legal pages are English only). */
export type PageKey = "home" | "android";

/** The address of a page in a language: `/`, `/tr`, `/android-test`, `/tr/android-test`. */
export function pathFor(page: PageKey, lang: Lang): string {
  const prefix = lang === DEFAULT_LANG ? "" : `/${lang}`;
  return page === "home" ? prefix || "/" : `${prefix}/android-test`;
}

type Value = { lang: Lang; page?: PageKey };

const LangContext = createContext<Value>({ lang: DEFAULT_LANG });

/** Makes a page know its language (and which page it is, for the language switch). */
export function LangProvider({
  lang,
  page,
  children,
}: Value & { children: ReactNode }) {
  return (
    <LangContext.Provider value={{ lang, page }}>
      {children}
    </LangContext.Provider>
  );
}

export const useLang = () => useContext(LangContext);

/** The texts of the language of the page. */
export const useT = (): Dict => dicts[useLang().lang];

/** The texts of a language, for the head of a page. */
export const dict = (lang: Lang): Dict => dicts[lang];
