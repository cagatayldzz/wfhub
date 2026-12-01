import { Page } from "../components/Shell";
import "./home.css";

const IOS = "https://apps.apple.com/app/id6738619973";

const features = [
  { img: "activities/sortie.png", title: "Sorties & Archon Hunts", text: "Daily and weekly missions with their modifiers, always current." },
  { img: "activities/fissures.png", title: "Void Fissures", text: "Filter by tier and mission type to find the run you want." },
  { img: "activities/cycles.png", title: "World cycles", text: "Day and night for every open world, with time left." },
  { img: "activities/void-trader.png", title: "Baro Ki'Teer", text: "When he lands, where, and everything he brings." },
  { img: "activities/nightwave.png", title: "Nightwave", text: "Every act and its standing, so no rank goes to waste." },
  { img: "activities/market.png", title: "Market orders", text: "Latest buy and sell orders for any item, at a glance." },
];

const showcase = [
  { img: "activities/cycles.png", t: "Cetus", s: "Night in", time: "42m" },
  { img: "activities/void-trader.png", t: "Baro Ki'Teer", s: "Arrives at Kronia Relay", time: "2d 4h" },
  { img: "activities/sortie.png", t: "Sortie", s: "3 missions · Corrupted", time: "11h" },
  { img: "activities/nightwave.png", t: "Nightwave", s: "Act 3 · Week 2", time: "5d" },
];

const steps = [
  { t: "Open", p: "Live activities load instantly, no account needed." },
  { t: "Browse", p: "Search the Codex: warframes, weapons, mods and more." },
  { t: "Price", p: "Check current market orders before you trade." },
  { t: "Stay ahead", p: "Know what resets next and plan your session." },
];

const faqs = [
  ["Is WFHub free?", "Yes. WFHub is a free, open-source community project."],
  ["Which platforms are supported?", "WFHub is available on the App Store for iPhone and iPad."],
  ["Which languages does it support?", "14 languages, including the Codex catalogue."],
  ["Is it affiliated with Digital Extremes?", "No. WFHub is independent and not endorsed by Digital Extremes. Warframe is their trademark."],
  ["Where does the data come from?", "Live world state and the community-maintained WFCD catalogue, served through the WFHub API."],
];

export default function Home() {
  return (
    <Page sticky banner={<a className="announce" href={IOS}>WFHub is now live on iOS<span>Download →</span></a>}>
      <main className="wrap">
        <section className="hero">
          <span className="badge">Now on iOS</span>
          <h1>
            Every Warframe activity, <em>one tap away.</em>
          </h1>
          <p className="sub">
            Live activities, the full Codex catalogue and the latest market orders. The companion app built for Tenno who don’t want to
            alt-tab.
          </p>
          <div className="actions">
            <a className="btn" href={IOS}>Get the iOS app</a>
            <a className="btn ghost" href="#features">See what’s inside ↓</a>
          </div>
          <p className="note">Free · For iPhone and iPad</p>
          <div className="stats">
            <div><b>17+</b><span>live activities</span></div>
            <div><b>14</b><span>languages</span></div>
            <div><b>Free</b><span>no ads, no paywall</span></div>
            <div><b>0</b><span>accounts needed</span></div>
          </div>
          <div className="showcase" aria-hidden="true">
            <div className="window">
              <div className="window-bar"><i /><i /><i /><b>WFHub · Live</b></div>
              <div className="rows">
                {showcase.map((r) => (
                  <div className="row-item" key={r.t}>
                    <img src={"/public/" + r.img} alt="" />
                    <div><h4>{r.t}</h4><p>{r.s}</p></div>
                    <time>{r.time}</time>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>

        <section className="built">
          <p>Built with</p>
          <ul>{["Rust", "SwiftUI", "Cloudflare", "WFCD"].map((n) => <li key={n}>{n}</li>)}</ul>
        </section>

        <section className="section" id="features">
          <div className="section-head">
            <p className="eyebrow">Live</p>
            <h2>Everything that’s happening, right now.</h2>
            <p>Real-time world state, organised the way you actually play.</p>
            <a className="link" href={IOS}>Explore the app →</a>
          </div>
          <div className="cards">
            {features.map((f) => (
              <article className="card" key={f.title}>
                <img src={"/public/" + f.img} alt="" loading="lazy" />
                <div>
                  <h3>{f.title}</h3>
                  <p>{f.text}</p>
                </div>
              </article>
            ))}
          </div>
        </section>

        <section className="section" id="how">
          <div className="section-head">
            <p className="eyebrow">How it works</p>
            <h2>From launch to plan in seconds.</h2>
          </div>
          <ol className="steps">
            {steps.map((s, i) => (
              <li key={s.t}>
                <span className="n">0{i + 1}</span>
                <h3>{s.t}</h3>
                <p>{s.p}</p>
              </li>
            ))}
          </ol>
        </section>

        <section className="section" id="open">
          <div className="section-head">
            <p className="eyebrow">Open source</p>
            <h2>Free, independent, community-built.</h2>
            <a className="link" href="https://github.com/cagatayldzz/wfhub">Explore the code →</a>
          </div>
          <div className="fair">
            <div><h3>No ads, no paywall</h3><p>Everything in the app is available to everyone.</p></div>
            <div><h3>Open code</h3><p>A Rust core and a native SwiftUI app. Read it on GitHub.</p></div>
            <div><h3>Private by default</h3><p>No account, no tracking of your gameplay.</p></div>
            <div><h3>Fast everywhere</h3><p>A native app on a Rust core keeps everything snappy.</p></div>
          </div>
        </section>

        <section className="section" id="faq">
          <div className="section-head center">
            <p className="eyebrow">FAQ</p>
            <h2>Good to know.</h2>
          </div>
          <div className="faq">
            {faqs.map(([q, a]) => (
              <details key={q}>
                <summary>{q}</summary>
                <p>{a}</p>
              </details>
            ))}
          </div>
        </section>

        <section className="cta">
          <h2>Your Tenno toolkit is waiting.</h2>
          <div className="actions">
            <a className="btn" href={IOS}>Get the iOS app</a>
            <a className="btn ghost" href="https://github.com/cagatayldzz/wfhub">View on GitHub</a>
          </div>
        </section>
      </main>
    </Page>
  );
}
