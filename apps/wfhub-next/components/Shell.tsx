import type { ReactNode } from "react";

const IOS = "https://apps.apple.com/app/id6738619973";
const GITHUB = "https://github.com/cagatayldzz/wfhub";

export function Header({ ios = true, sticky = false }: { ios?: boolean; sticky?: boolean }) {
  return (
    <header className={sticky ? "top sticky" : "top wrap"}>
      <a className="brand" href="/">
        <img src="/assets/icon.png" alt="" />
        WFHub
      </a>
      <nav>
        {sticky && (
          <>
            <a href="/#features">Features</a>
            <a href="/#how">How it works</a>
            <a href="/#faq">FAQ</a>
          </>
        )}
        <a href={GITHUB}>GitHub</a>
        {ios && (
          <a className="btn small" href={IOS}>
            Get the iOS app
          </a>
        )}
      </nav>
    </header>
  );
}

export function Footer() {
  return (
    <footer className="wrap">
      <div className="foot-cols">
        <div>
          <a className="brand" href="/"><img src="/assets/icon.png" alt="" />WFHub</a>
          <p>Activity &amp; market tracker for Warframe. Free and open source.</p>
        </div>
        <div>
          <h5>Product</h5>
          <a href="/#features">Features</a>
          <a href="/#how">How it works</a>
          <a href="/#faq">FAQ</a>
          <a href={IOS}>iOS app</a>
        </div>
        <div>
          <h5>Developers</h5>
          <a href={GITHUB}>GitHub</a>
          <a href="/swagger">API docs</a>
          <a href="/status">Status</a>
        </div>
        <div>
          <h5>Legal</h5>
          <a href="/legal/contact">Contact</a>
          <a href="/legal/privacy-policy">Privacy</a>
          <a href="/legal/privacy-choices">Privacy choices</a>
          <a href="/legal/terms-of-service">Terms</a>
        </div>
      </div>
      <div className="foot">
        <span>
          WFHub is an independent community project. Warframe is a trademark of Digital Extremes. WFHub is not affiliated with or endorsed by
          Digital Extremes.
        </span>
      </div>
    </footer>
  );
}

export function Page({
  children,
  ios = true,
  sticky = false,
  footer = true,
  banner,
}: {
  children: ReactNode;
  ios?: boolean;
  sticky?: boolean;
  footer?: boolean;
  banner?: ReactNode;
}) {
  return (
    <>
      <div className="bg" aria-hidden="true" />
      {banner}
      <Header ios={ios} sticky={sticky} />
      {children}
      {footer && <Footer />}
    </>
  );
}
