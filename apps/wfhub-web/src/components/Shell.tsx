import type { ReactNode } from "react";

import { type Lang, LANGS, pathFor, useLang, useT } from "../i18n";
import { Button, cx, WRAP } from "./ui";

const IOS = "https://apps.apple.com/app/id6738619973";
const GITHUB = "https://github.com/cagatayldzz/wfhub";

function Brand({ home, footer }: { home?: boolean; footer?: boolean }) {
  const { lang } = useLang();
  return (
    <a
      className={cx(
        "flex items-center gap-3 font-semibold",
        footer ? "text-[15px]" : cx("text-[17px]", home && "mobile:text-[16px]")
      )}
      href={pathFor("home", lang)}>
      <img
        className={cx(
          "size-9 rounded-lg shadow-[0_0_0_1px_var(--color-line)]",
          home && "mobile:size-8"
        )}
        src="/assets/icon.png"
        alt=""
      />
      WFHub
    </a>
  );
}

/** The language switch: a menu that opens the same page in another language. */
function LanguageSelect({ className }: { className?: string }) {
  const { lang, page } = useLang();
  const t = useT();
  return (
    <select
      aria-label={t.nav.language}
      className={cx(
        "text-steel hover:text-fg rounded-md bg-transparent py-2 pr-1 pl-2 text-[14px] font-medium shadow-[inset_0_0_0_1px_var(--color-line)] [transition:color_.15s]",
        className
      )}
      value={lang}
      onChange={(e) => {
        location.href = pathFor(page ?? "home", e.target.value as Lang);
      }}>
      {LANGS.map(({ code, name }) => (
        <option className="bg-panel text-fg" key={code} value={code}>
          {name}
        </option>
      ))}
    </select>
  );
}

/**
 * The header sticks to the top of every page. `home` is the home page: its
 * small-screen rules are tighter.
 */
function Header({ home = false }: { home?: boolean }) {
  const { lang } = useLang();
  const t = useT();
  const base = pathFor("home", lang);
  const link = cx(
    "text-steel hover:text-fg rounded-md px-3.5 py-2 text-[14px] font-medium [transition:color_.15s]",
    home ? "mobile:hidden" : "tiny:hidden"
  );
  return (
    <header
      className={cx(
        "sticky top-0 z-20 flex w-full items-center justify-between border-b border-[rgba(29,63,80,.6)] bg-[rgba(6,18,26,.72)] px-[max(16px,calc((100%_-_1160px)/2))] py-5 backdrop-blur-[14px]",
        home && "mobile:py-3"
      )}>
      <Brand home={home} />
      <nav className="flex items-center gap-2">
        {home && (
          <>
            <a className={link} href={`${base}#features`}>
              {t.nav.features}
            </a>
            <a className={link} href={`${base}#how`}>
              {t.nav.how}
            </a>
            <a className={link} href={`${base}#faq`}>
              {t.nav.faq}
            </a>
          </>
        )}
        <a className={link} href="/legal/support">
          {t.footer.help}
        </a>
        <a className={link} href={pathFor("android", lang)}>
          {t.nav.android}
        </a>
        <a className={link} href={GITHUB}>
          {t.nav.github}
        </a>
        <LanguageSelect className={home ? "mobile:max-w-[104px]" : undefined} />
        <Button
          size="small"
          className={
            home
              ? "mobile:min-h-9 mobile:px-3.5 mobile:text-[14px] micro:px-2.5"
              : undefined
          }
          href={IOS}>
          {t.nav.getIos}
        </Button>
      </nav>
    </header>
  );
}

const FOOT_LINK = "block py-[5px] text-[15px] text-soft hover:text-accent-hi";
const FOOT_HEAD = "m-0 mb-3.5 text-[13px] font-medium text-steel";

function Footer({ home = false }: { home?: boolean }) {
  const { lang } = useLang();
  const t = useT();
  const base = pathFor("home", lang);
  return (
    <footer className={WRAP}>
      <div
        className={cx(
          "border-line tablet:grid-cols-2 narrow:grid-cols-1 mt-12 grid grid-cols-[2fr_repeat(4,1fr)] gap-8 border-t pt-14 pb-8",
          home && "mobile:gap-7 mobile:pt-10 mobile:pb-6"
        )}>
        <div>
          <Brand home={home} footer />
          <p className="text-steel m-0 mt-3 max-w-[34ch] text-[14px]">
            {t.footer.tagline}
          </p>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>{t.footer.product}</h5>
          <a className={FOOT_LINK} href={`${base}#features`}>
            {t.nav.features}
          </a>
          <a className={FOOT_LINK} href={`${base}#how`}>
            {t.nav.how}
          </a>
          <a className={FOOT_LINK} href={`${base}#faq`}>
            {t.nav.faq}
          </a>
          <a className={FOOT_LINK} href={IOS}>
            {t.footer.iosApp}
          </a>
          <a className={FOOT_LINK} href={pathFor("android", lang)}>
            {t.footer.androidTest}
          </a>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>{t.footer.project}</h5>
          <a className={FOOT_LINK} href={GITHUB}>
            {t.nav.github}
          </a>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>{t.footer.legal}</h5>
          <a className={FOOT_LINK} href="/legal/support">
            {t.footer.help}
          </a>
          <a className={FOOT_LINK} href="/legal/contact">
            {t.footer.contact}
          </a>
          <a className={FOOT_LINK} href="/legal/changelog">
            {t.footer.changelog}
          </a>
          <a className={FOOT_LINK} href="/legal/privacy-policy">
            {t.footer.privacy}
          </a>
          <a className={FOOT_LINK} href="/legal/privacy-choices">
            {t.footer.privacyChoices}
          </a>
          <a className={FOOT_LINK} href="/legal/terms-of-service">
            {t.footer.terms}
          </a>
          <a className={FOOT_LINK} href="/legal/credits">
            {t.footer.credits}
          </a>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>{t.footer.languages}</h5>
          {LANGS.map(({ code, name }) => (
            <a
              className={FOOT_LINK}
              hrefLang={code}
              href={pathFor("home", code)}
              key={code}>
              {name}
            </a>
          ))}
        </div>
      </div>
      <div className="text-steel flex flex-wrap justify-between gap-x-8 gap-y-4 pt-2 pb-12 text-[14px]">
        <span className="max-w-[640px]">{t.footer.disclaimer}</span>
      </div>
    </footer>
  );
}

export function Page({
  children,
  home = false,
  banner,
}: {
  children: ReactNode;
  home?: boolean;
  banner?: ReactNode;
}) {
  return (
    <>
      <div
        className="fixed inset-0 z-[-1] bg-[radial-gradient(900px_600px_at_80%_8%,rgba(240,170,66,.13),transparent_60%),radial-gradient(1100px_800px_at_10%_0%,#12394b,transparent_60%),linear-gradient(#071720,#050d13)]"
        aria-hidden="true"
      />
      {banner}
      <Header home={home} />
      {children}
      <Footer home={home} />
    </>
  );
}
