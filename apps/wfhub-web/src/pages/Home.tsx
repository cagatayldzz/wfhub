import { Page } from "../components/Shell";
import { Button, cx, Eyebrow, WRAP } from "../components/ui";
import { pathFor, useLang, useT } from "../i18n";

const IOS = "https://apps.apple.com/app/id6738619973";

const FEATURE_IMGS = [
  "activities/sortie.png",
  "activities/fissures.png",
  "activities/cycles.png",
  "activities/void-trader.png",
  "activities/nightwave.png",
  "activities/market.png",
];

// The showcase: the image, the name and the time stay the same in every language, the line below the name is translated.
const SHOWCASE = [
  { img: "activities/cycles.png", t: "Cetus", time: "42m" },
  { img: "activities/void-trader.png", t: "Baro Ki'Teer", time: "2d 4h" },
  { img: "activities/sortie.png", t: "Sortie", time: "11h" },
  { img: "activities/nightwave.png", t: "Nightwave", time: "5d" },
];

const SCREENS = [1, 2, 3, 4, 5];

const STAT_VALUES = ["17+", "15", "MIT", "0"];

// What the sections of the page share.
const SECTION = "py-24 tablet:py-[72px] mobile:py-14";
const HEAD = "reveal mx-auto mb-12 max-w-[900px] text-center mobile:mb-9";
const H2 =
  "m-0 text-[clamp(28px,3.4vw,44px)] leading-[1.12] font-semibold tracking-[-.03em] text-balance [&:lang(ja,ko,zh,th)]:tracking-normal";
const LEAD =
  "mx-auto m-0 mt-4 max-w-[56ch] text-[clamp(16px,1.4vw,19px)] leading-normal text-steel";
const LINK =
  "mt-5 inline-flex gap-1.5 text-[17px] font-medium text-accent-hi hover:underline hover:underline-offset-4";
const TILE = "reveal bg-panel rounded-card";

export default function Home() {
  const t = useT().home;
  const { lang } = useLang();
  return (
    <Page home>
      <main>
        <section
          className={cx(
            WRAP,
            "tablet:pt-16 mobile:pt-10 flex flex-col items-center pt-24 text-center"
          )}>
          <a
            className="bg-panel text-fg group rounded-control inline-flex flex-wrap items-center justify-center gap-x-2 px-4 py-2 text-[14px] font-medium shadow-[inset_0_0_0_1px_var(--color-line)]"
            href={IOS}>
            <span className="bg-accent size-1.5 rounded-full" />
            {t.banner}
            <span className="text-accent-hi group-hover:underline">
              {t.bannerCta}
            </span>
          </a>
          <h1 className="mobile:text-[clamp(32px,9.5vw,42px)] micro:text-[30px] mt-8 mb-0 max-w-[18ch] text-[clamp(40px,5vw,68px)] leading-[1.05] font-semibold tracking-[-.035em] text-balance [&:lang(ja,ko,zh,th)]:max-w-[24ch] [&:lang(ja,ko,zh,th)]:leading-[1.15] [&:lang(ja,ko,zh,th)]:tracking-normal">
            {t.h1a} <em className="text-accent-hi not-italic">{t.h1b}</em>
          </h1>
          <p className="text-steel mobile:text-[17px] mt-7 mb-0 max-w-[54ch] text-[clamp(17px,1.5vw,20px)] leading-normal text-balance">
            {t.lead}
          </p>
          <div className="mobile:w-full mobile:flex-col mobile:gap-2.5 mt-9 flex flex-wrap justify-center gap-3">
            <Button size="hero" className="mobile:w-full" href={IOS}>
              {t.getIos}
            </Button>
            <Button
              variant="ghost"
              size="hero"
              className="mobile:w-full"
              href="#features">
              {t.seeInside}
            </Button>
          </div>
          <p className="text-steel mt-5 mb-0 text-[14px]">{t.free}</p>
          <a
            className="text-accent-hi mt-2 text-[15px] font-medium hover:underline hover:underline-offset-4"
            href={pathFor("android", lang)}>
            {t.androidLink}
          </a>
        </section>

        {/* The App Store pictures of the app: a row that scrolls sideways on a small screen. */}
        <div
          className="tablet:justify-start tablet:overflow-x-auto mobile:mt-10 mt-20 flex snap-x snap-mandatory [scrollbar-width:none] justify-center gap-5 px-[max(16px,calc((100%_-_1400px)/2))] pb-4"
          aria-hidden="true">
          {SCREENS.map((n) => (
            <img
              className="tablet:w-[240px] tablet:flex-none tablet:translate-y-0 mobile:w-[68vw] tablet:[&:nth-child(even)]:translate-y-0 rounded-card h-auto w-[19%] min-w-0 snap-center shadow-[0_0_0_1px_var(--color-line),0_40px_80px_rgba(0,0,0,.6)] [&:nth-child(even)]:translate-y-8"
              src={`/screens/${n}.webp`}
              width="600"
              height="1301"
              alt=""
              key={n}
            />
          ))}
        </div>

        <section className={cx(WRAP, "mobile:pt-10 pt-24")}>
          <div className="reveal mobile:grid-cols-2 mobile:gap-y-8 grid grid-cols-4 text-center">
            {t.stats.map((label, i) => (
              <div key={label}>
                <b className="block text-[clamp(30px,3.6vw,46px)] leading-none font-semibold tracking-[-.04em]">
                  {STAT_VALUES[i]}
                </b>
                <span className="text-steel mt-2 block text-[15px]">
                  {label}
                </span>
              </div>
            ))}
          </div>
          <div className="reveal mobile:mt-14 mt-20 text-center">
            <p className="text-steel m-0 mb-4 text-[13px] font-medium">
              {t.builtWith}
            </p>
            <ul className="mobile:gap-x-7 m-0 flex list-none flex-wrap justify-center gap-x-12 gap-y-2 p-0">
              {["Rust", "SwiftUI", "Cloudflare", "WFCD"].map((n) => (
                <li
                  className="text-steel/70 hover:text-fg text-[20px] font-semibold [transition:color_.2s]"
                  key={n}>
                  {n}
                </li>
              ))}
            </ul>
          </div>
        </section>

        <section className={cx(WRAP, SECTION)} id="features">
          <div className={HEAD}>
            <Eyebrow tone="section" className="mb-4">
              {t.live}
            </Eyebrow>
            <h2 className={H2}>{t.liveH2}</h2>
            <p className={LEAD}>{t.liveLead}</p>
            <a className={LINK} href={IOS}>
              {t.liveLink}
            </a>
          </div>
          <div
            className={cx(TILE, "mobile:mb-3.5 mb-5 overflow-hidden")}
            aria-hidden="true">
            <div className="border-line flex items-center gap-2 border-b px-6 py-4">
              <i className="bg-line size-3 rounded-full" />
              <i className="bg-line size-3 rounded-full" />
              <i className="bg-line size-3 rounded-full" />
              <b className="text-steel ml-3 text-[13px] font-medium">
                WFHub · Live
              </b>
            </div>
            <div className="tablet:grid-cols-1 mobile:p-3 grid grid-cols-2 gap-3 p-5">
              {SHOWCASE.map((r, i) => (
                <div
                  className="bg-bg mobile:gap-3 mobile:px-4 rounded-control flex items-center gap-4 px-6 py-5"
                  key={r.t}>
                  <img
                    className="mobile:size-11 rounded-control size-14 flex-none"
                    src={"/" + r.img}
                    alt=""
                  />
                  <div>
                    <h4 className="mobile:text-[15px] m-0 text-[18px] font-semibold">
                      {r.t}
                    </h4>
                    <p className="text-steel m-0 text-[14px]">
                      {t.showcase[i]}
                    </p>
                  </div>
                  <time className="text-accent-hi mobile:text-[16px] ml-auto text-[22px] font-semibold tabular-nums">
                    {r.time}
                  </time>
                </div>
              ))}
            </div>
          </div>
          <div className="tablet:grid-cols-2 mobile:grid-cols-1 mobile:gap-3.5 grid grid-cols-3 gap-5">
            {t.features.map((f, i) => (
              <article
                className={cx(TILE, "group overflow-hidden text-center")}
                key={f.title}>
                <div className="px-7 pt-8">
                  <h3 className="m-0 mb-2 text-[24px] leading-tight font-semibold tracking-[-.02em]">
                    {f.title}
                  </h3>
                  <p className="text-steel m-0 text-[15px]">{f.text}</p>
                </div>
                <img
                  className="mobile:h-[180px] h-[240px] w-full object-contain p-8 [transition:scale_.4s] group-hover:scale-110"
                  src={"/" + FEATURE_IMGS[i]}
                  alt=""
                  loading="lazy"
                />
              </article>
            ))}
          </div>
        </section>

        <section className={cx("theme-light", SECTION)} id="how">
          <div className={WRAP}>
            <div className={HEAD}>
              <Eyebrow tone="section" className="mb-4">
                {t.how}
              </Eyebrow>
              <h2 className={H2}>{t.howH2}</h2>
            </div>
            <ol className="tablet:grid-cols-2 mobile:grid-cols-1 m-0 grid list-none grid-cols-4 gap-5 p-0">
              {t.steps.map((s, i) => (
                <li className={cx(TILE, "px-7 py-8")} key={s.t}>
                  <span className="bg-accent text-ink grid size-11 place-items-center rounded-full text-[17px] font-semibold">
                    {i + 1}
                  </span>
                  <h3 className="mobile:mt-6 m-0 mt-16 mb-2 text-[24px] leading-tight font-semibold tracking-[-.02em]">
                    {s.t}
                  </h3>
                  <p className="text-steel m-0 text-[15px]">{s.p}</p>
                </li>
              ))}
            </ol>
          </div>
        </section>

        <section className={cx(WRAP, SECTION)} id="open">
          <div className={HEAD}>
            <Eyebrow tone="section" className="mb-4">
              {t.open}
            </Eyebrow>
            <h2 className={H2}>{t.openH2}</h2>
            <a className={LINK} href="https://github.com/cagatayldzz/wfhub">
              {t.openLink}
            </a>
          </div>
          <div className="mobile:grid-cols-1 grid grid-cols-2 gap-5">
            {t.principles.map((item) => (
              <div className={cx(TILE, "mobile:p-6 p-10")} key={item.t}>
                <h3 className="m-0 mb-2 text-[24px] font-semibold tracking-[-.02em]">
                  {item.t}
                </h3>
                <p className="text-steel m-0 text-[17px]">{item.p}</p>
              </div>
            ))}
          </div>
        </section>

        <section className={cx(WRAP, SECTION)} id="faq">
          <div className={HEAD}>
            <Eyebrow tone="section" className="mb-4">
              {t.faq}
            </Eyebrow>
            <h2 className={H2}>{t.faqH2}</h2>
          </div>
          <div className="mx-auto max-w-[820px]">
            {t.faqs.map(({ q, a }) => (
              <details className="group border-line border-b py-6" key={q}>
                <summary className="after:text-steel flex cursor-pointer list-none justify-between gap-4 text-[19px] font-medium after:text-[28px] after:leading-none after:content-['+'] group-open:after:content-['−'] [&::-webkit-details-marker]:hidden">
                  {q}
                </summary>
                <p className="text-steel m-0 mt-3 text-[17px]">{a}</p>
              </details>
            ))}
          </div>
        </section>

        <section className={cx(WRAP, "reveal mobile:py-20 py-36 text-center")}>
          <img
            className="mx-auto mb-8 size-24 rounded-[22px] shadow-[0_0_0_1px_var(--color-line),0_30px_80px_rgba(240,170,66,.3)]"
            src="/assets/icon.png"
            alt=""
          />
          <h2
            className={cx(
              H2,
              "mx-auto max-w-[16ch] [&:lang(ja,ko,zh,th)]:max-w-[24ch]"
            )}>
            {t.ctaH2}
          </h2>
          <div className="mt-9 flex flex-wrap justify-center gap-3">
            <Button size="hero" className="tiny:w-full" href={IOS}>
              {t.getIos}
            </Button>
            <Button
              variant="ghost"
              size="hero"
              className="tiny:w-full"
              href="https://github.com/cagatayldzz/wfhub">
              {t.ctaGithub}
            </Button>
          </div>
        </section>
      </main>
    </Page>
  );
}
