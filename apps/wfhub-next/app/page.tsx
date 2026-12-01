import { Page } from "../components/Shell";
import { Button, cx, Eyebrow, WRAP } from "../components/ui";

const IOS = "https://apps.apple.com/app/id6738619973";

const features = [
  {
    img: "activities/sortie.png",
    title: "Sorties & Archon Hunts",
    text: "Daily and weekly missions with their modifiers, always current.",
  },
  {
    img: "activities/fissures.png",
    title: "Void Fissures",
    text: "Filter by tier and mission type to find the run you want.",
  },
  {
    img: "activities/cycles.png",
    title: "World cycles",
    text: "Day and night for every open world, with time left.",
  },
  {
    img: "activities/void-trader.png",
    title: "Baro Ki'Teer",
    text: "When he lands, where, and everything he brings.",
  },
  {
    img: "activities/nightwave.png",
    title: "Nightwave",
    text: "Every act and its standing, so no rank goes to waste.",
  },
  {
    img: "activities/market.png",
    title: "Market orders",
    text: "Latest buy and sell orders for any item, at a glance.",
  },
];

const showcase = [
  { img: "activities/cycles.png", t: "Cetus", s: "Night in", time: "42m" },
  {
    img: "activities/void-trader.png",
    t: "Baro Ki'Teer",
    s: "Arrives at Kronia Relay",
    time: "2d 4h",
  },
  {
    img: "activities/sortie.png",
    t: "Sortie",
    s: "3 missions · Corrupted",
    time: "11h",
  },
  {
    img: "activities/nightwave.png",
    t: "Nightwave",
    s: "Act 3 · Week 2",
    time: "5d",
  },
];

const steps = [
  { t: "Open", p: "Live activities load instantly, no account needed." },
  { t: "Browse", p: "Search the Codex: warframes, weapons, mods and more." },
  { t: "Price", p: "Check current market orders before you trade." },
  { t: "Stay ahead", p: "Know what resets next and plan your session." },
];

const faqs = [
  [
    "Is WFHub free?",
    "Yes. The app is free to use and its code is open source. It shows ads; the privacy policy explains what they involve.",
  ],
  [
    "Which platforms are supported?",
    "WFHub is available on the App Store for iPhone and iPad.",
  ],
  [
    "Which languages does it support?",
    "14 languages, including the Codex catalogue.",
  ],
  [
    "Is it affiliated with Digital Extremes?",
    "No. WFHub is independent and not endorsed by Digital Extremes. Warframe is their trademark.",
  ],
  [
    "Where does the data come from?",
    "Live world state and the community-maintained WFCD catalogue, served through the WFHub API.",
  ],
];

const stats = [
  ["17+", "live activities"],
  ["14", "languages"],
  ["MIT", "open source"],
  ["0", "accounts needed"],
];

const principles = [
  ["Free to use", "Install it and go: there is no account to create."],
  ["Open code", "A Rust core and a native SwiftUI app. Read it on GitHub."],
  [
    "Privacy you can read",
    "What is collected, and your choices for ads, are in the privacy policy.",
  ],
  ["Fast everywhere", "A native app on a Rust core keeps everything snappy."],
];

// What the sections of the page share.
const SECTION = "py-24 tablet:py-[72px] mobile:py-14";
const HEAD = "mb-10 max-w-[720px] mobile:mb-7";
const H2 =
  "m-0 text-[clamp(32px,5.2vw,56px)] leading-[1.08] font-bold tracking-[-.03em]";
const LEAD = "m-0 mt-4 text-[18px] text-soft mobile:text-[16px]";
const LINK =
  "mt-4 inline-flex gap-1.5 font-bold text-accent-hi hover:underline hover:underline-offset-4";

export default function Home() {
  return (
    <Page
      home
      banner={
        <a
          className="group text-ink mobile:px-3 mobile:py-2 mobile:text-[13px] block bg-[linear-gradient(90deg,var(--color-accent),var(--color-accent-hi),var(--color-accent))] px-4 py-[9px] text-center text-[14px] font-semibold"
          href={IOS}>
          WFHub is now live on iOS
          <span className="ml-1.5 opacity-75 group-hover:opacity-100">
            Download →
          </span>
        </a>
      }>
      <main className={WRAP}>
        <section className="tablet:pt-14 tablet:pb-10 mobile:pt-9 mobile:pb-8 flex flex-col items-center pt-[72px] pb-14 text-center">
          <span className="text-accent-hi before:bg-accent inline-flex items-center gap-2 rounded-[99px] bg-[rgba(240,170,66,.1)] px-3.5 py-1.5 text-[12px] font-bold tracking-[.12em] uppercase shadow-[inset_0_0_0_1px_rgba(240,170,66,.35)] before:size-1.5 before:rounded-[50%] before:content-['']">
            Now on iOS
          </span>
          <h1 className="mobile:mt-5 mobile:text-[clamp(36px,11.5vw,48px)] mobile:tracking-[-.03em] micro:text-[34px] mt-6 mb-0 max-w-[15ch] text-[clamp(44px,8vw,88px)] leading-[1.02] font-extrabold tracking-[-.035em]">
            Every Warframe activity,{" "}
            <em className="bg-[linear-gradient(135deg,var(--color-accent-hi),var(--color-accent))] bg-clip-text text-transparent not-italic">
              one tap away.
            </em>
          </h1>
          <p className="text-soft mobile:mt-[18px] mobile:text-[16px] mt-6 max-w-[56ch] text-[clamp(17px,2vw,20px)]">
            Live activities, the full Codex catalogue and the latest market
            orders. The companion app built for Tenno who don’t want to alt-tab.
          </p>
          <div className="mobile:mt-[26px] mobile:w-full mobile:flex-col mobile:gap-2.5 mt-8 flex flex-wrap justify-center gap-3">
            <Button
              size="hero"
              className="mobile:w-full tiny:w-full"
              href={IOS}>
              Get the iOS app
            </Button>
            <Button
              variant="ghost"
              size="hero"
              className="mobile:w-full tiny:w-full"
              href="#features">
              See what’s inside ↓
            </Button>
          </div>
          <p className="text-steel mt-4 mb-3.5 text-[14px] before:text-[#34c784] before:content-['✓_']">
            Free · For iPhone and iPad
          </p>
          <div className="bg-line mobile:mt-10 mobile:grid-cols-2 mobile:rounded-2xl mt-14 grid w-full max-w-[880px] grid-cols-4 gap-px overflow-hidden rounded-[20px] shadow-[0_0_0_1px_var(--color-line)]">
            {stats.map(([value, label]) => (
              <div
                className="mobile:px-2 mobile:py-[18px] bg-[rgba(15,42,55,.85)] px-3 py-[22px]"
                key={label}>
                <b className="micro:text-[24px] block text-[clamp(26px,4vw,38px)] leading-[1.1] tracking-[-.02em]">
                  {value}
                </b>
                <span className="text-steel mobile:text-[13px] text-[14px]">
                  {label}
                </span>
              </div>
            ))}
          </div>
          <div
            className="tablet:mt-12 tablet:before:inset-[-24px_-16px] mobile:mt-9 relative mx-auto mt-16 w-full max-w-[960px] before:absolute before:inset-[-40px_-60px] before:z-[-1] before:bg-[radial-gradient(60%_60%_at_50%_40%,rgba(240,170,66,.22),transparent_70%)] before:blur-[20px] before:content-['']"
            aria-hidden="true">
            <div className="mobile:rounded-2xl overflow-hidden rounded-[20px] bg-[linear-gradient(#0f2a37,#0a1d27)] text-left shadow-[0_0_0_1px_var(--color-line),0_40px_100px_rgba(0,0,0,.55)]">
              <div className="border-line flex items-center gap-2 border-b px-[18px] py-3.5">
                <i className="size-[11px] rounded-[50%] bg-[#2a4a5a]" />
                <i className="size-[11px] rounded-[50%] bg-[#2a4a5a]" />
                <i className="size-[11px] rounded-[50%] bg-[#2a4a5a]" />
                <b className="text-steel ml-3 text-[13px] font-semibold">
                  WFHub · Live
                </b>
              </div>
              <div className="bg-line tablet:grid-cols-1 grid grid-cols-2 gap-px">
                {showcase.map((r) => (
                  <div
                    className="mobile:gap-3 mobile:px-4 mobile:py-3.5 flex items-center gap-3.5 bg-[#0c2330] px-[22px] py-[18px]"
                    key={r.t}>
                    <img
                      className="mobile:size-10 size-11 flex-none rounded-[50%]"
                      src={"/public/" + r.img}
                      alt=""
                    />
                    <div>
                      <h4 className="m-0 text-[16px] font-bold">{r.t}</h4>
                      <p className="text-steel m-0 mt-0.5 text-[13px]">{r.s}</p>
                    </div>
                    <time className="text-accent-hi ml-auto text-[15px] font-bold tabular-nums">
                      {r.time}
                    </time>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>

        <section className="mobile:pt-6 pt-10 pb-2 text-center">
          <p className="text-steel m-0 mb-5 text-[14px] font-semibold tracking-[.08em] uppercase">
            Built with
          </p>
          <ul className="mobile:gap-x-7 mobile:gap-y-2 m-0 flex list-none flex-wrap justify-center gap-x-11 gap-y-3 p-0">
            {["Rust", "SwiftUI", "Cloudflare", "WFCD"].map((n) => (
              <li
                className="hover:text-soft mobile:text-[17px] text-[20px] font-bold tracking-[-.02em] text-[#5f7b89] [transition:color_.2s]"
                key={n}>
                {n}
              </li>
            ))}
          </ul>
        </section>

        <section className={SECTION} id="features">
          <div className={HEAD}>
            <Eyebrow tone="section" className="mb-3">
              Live
            </Eyebrow>
            <h2 className={H2}>Everything that’s happening, right now.</h2>
            <p className={LEAD}>
              Real-time world state, organised the way you actually play.
            </p>
            <a className={LINK} href={IOS}>
              Explore the app →
            </a>
          </div>
          <div className="tablet:grid-cols-2 mobile:grid-cols-1 mobile:gap-3.5 grid grid-cols-3 gap-5">
            {features.map((f) => (
              <article
                className="bg-panel overflow-hidden rounded-[20px] shadow-[inset_0_0_0_1px_var(--color-line),0_12px_40px_rgba(0,0,0,.25)] [transition:transform_.2s,box-shadow_.2s] hover:[transform:translateY(-4px)] hover:shadow-[inset_0_0_0_1px_rgba(240,170,66,.5),0_18px_50px_rgba(0,0,0,.4)]"
                key={f.title}>
                <img
                  className="tablet:aspect-[16/10] tablet:p-[22px] mobile:aspect-[21/9] mobile:p-4 aspect-[584/420] w-full bg-[radial-gradient(circle_at_50%_40%,#16384a,#0a1d27)] object-contain p-7"
                  src={"/public/" + f.img}
                  alt=""
                  loading="lazy"
                />
                <div className="mobile:px-5 mobile:pt-4 mobile:pb-5 px-6 pt-[22px] pb-[26px]">
                  <h3 className="m-0 mb-1.5 text-[20px] font-bold tracking-[-.01em]">
                    {f.title}
                  </h3>
                  <p className="text-steel m-0 text-[15px]">{f.text}</p>
                </div>
              </article>
            ))}
          </div>
        </section>

        <section className={SECTION} id="how">
          <div className={HEAD}>
            <Eyebrow tone="section" className="mb-3">
              How it works
            </Eyebrow>
            <h2 className={H2}>From launch to plan in seconds.</h2>
          </div>
          <ol className="tablet:grid-cols-2 mobile:grid-cols-1 m-0 grid list-none grid-cols-4 gap-5 p-0">
            {steps.map((s, i) => (
              <li
                className="bg-panel mobile:px-5 mobile:py-[22px] rounded-[20px] px-6 py-7 shadow-[inset_0_0_0_1px_var(--color-line)]"
                key={s.t}>
                <span className="text-accent mobile:text-[44px] block text-[56px] leading-none font-extrabold tracking-[-.04em] opacity-90">
                  0{i + 1}
                </span>
                <h3 className="m-0 mt-4 mb-1.5 text-[20px] font-bold">{s.t}</h3>
                <p className="text-steel m-0 text-[15px]">{s.p}</p>
              </li>
            ))}
          </ol>
        </section>

        <section className={SECTION} id="open">
          <div className={HEAD}>
            <Eyebrow tone="section" className="mb-3">
              Open source
            </Eyebrow>
            <h2 className={H2}>Free, independent, community-built.</h2>
            <a className={LINK} href="https://github.com/cagatayldzz/wfhub">
              Explore the code →
            </a>
          </div>
          <div className="mobile:grid-cols-1 grid grid-cols-2 gap-5">
            {principles.map(([title, text]) => (
              <div
                className="mobile:p-5 rounded-[20px] bg-[rgba(15,42,55,.6)] px-[26px] py-6 shadow-[inset_0_0_0_1px_var(--color-line)]"
                key={title}>
                <h3 className="m-0 mb-1.5 text-[19px] font-bold">{title}</h3>
                <p className="text-steel m-0">{text}</p>
              </div>
            ))}
          </div>
        </section>

        <section className={SECTION} id="faq">
          <div className={cx(HEAD, "mx-auto text-center")}>
            <Eyebrow tone="section" className="mb-3">
              FAQ
            </Eyebrow>
            <h2 className={H2}>Good to know.</h2>
          </div>
          <div className="mx-auto max-w-[800px]">
            {faqs.map(([q, a]) => (
              <details className="group border-line border-b py-5" key={q}>
                <summary className="after:text-accent mobile:text-[16px] flex cursor-pointer list-none justify-between gap-4 text-[18px] font-bold after:text-[24px] after:leading-none after:content-['+'] group-open:after:content-['−'] [&::-webkit-details-marker]:hidden">
                  {q}
                </summary>
                <p className="text-steel m-0 mt-3">{a}</p>
              </details>
            ))}
          </div>
        </section>

        <section className="tablet:px-5 tablet:py-12 mobile:mt-6 mobile:mb-4 mobile:rounded-[20px] mx-auto mt-12 mb-6 rounded-3xl px-6 py-16 text-center shadow-[inset_0_0_0_1px_var(--color-line)] [background:radial-gradient(600px_300px_at_50%_0%,rgba(240,170,66,.18),transparent_70%),var(--color-panel)]">
          <h2 className="mx-auto my-0 max-w-[18ch] text-[clamp(30px,5vw,48px)] leading-[1.08] font-bold tracking-[-.03em]">
            Your Tenno toolkit is waiting.
          </h2>
          <div className="mt-7 flex flex-wrap justify-center gap-3">
            <Button className="tiny:w-full" href={IOS}>
              Get the iOS app
            </Button>
            <Button
              variant="ghost"
              className="tiny:w-full"
              href="https://github.com/cagatayldzz/wfhub">
              View on GitHub
            </Button>
          </div>
        </section>
      </main>
    </Page>
  );
}
