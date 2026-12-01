import type { ReactNode } from "react";

import { Button, cx, WRAP } from "./ui";

const IOS = "https://apps.apple.com/app/id6738619973";
const GITHUB = "https://github.com/cagatayldzz/wfhub";

function Brand({ home, footer }: { home?: boolean; footer?: boolean }) {
  return (
    <a
      className={cx(
        "flex items-center gap-3 font-extrabold tracking-[-.01em]",
        footer ? "text-[15px]" : cx("text-[20px]", home && "mobile:text-[18px]")
      )}
      href="/">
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

/**
 * `home` is the home page: its header sticks to the top, and its small-screen
 * rules are tighter.
 */
function Header({
  ios = true,
  home = false,
}: {
  ios?: boolean;
  home?: boolean;
}) {
  const link = cx(
    "text-steel hover:text-fg rounded-md px-3.5 py-2 text-[15px] font-semibold [transition:color_.15s]",
    home ? "mobile:hidden" : "tiny:hidden"
  );
  return (
    <header
      className={cx(
        "flex items-center justify-between py-5",
        home
          ? "mobile:py-3 sticky top-0 z-20 w-full border-b border-[rgba(29,63,80,.6)] bg-[rgba(6,18,26,.72)] px-[max(16px,calc((100%_-_1160px)/2))] backdrop-blur-[14px]"
          : WRAP
      )}>
      <Brand home={home} />
      <nav className="flex items-center gap-2">
        {home && (
          <>
            <a className={link} href="/#features">
              Features
            </a>
            <a className={link} href="/#how">
              How it works
            </a>
            <a className={link} href="/#faq">
              FAQ
            </a>
          </>
        )}
        <a className={link} href={GITHUB}>
          GitHub
        </a>
        {ios && (
          <Button
            size="small"
            className={
              home
                ? "mobile:min-h-9 mobile:px-3.5 mobile:text-[14px] micro:px-2.5"
                : undefined
            }
            href={IOS}>
            Get the iOS app
          </Button>
        )}
      </nav>
    </header>
  );
}

const FOOT_LINK = "block py-[5px] text-[15px] text-soft hover:text-accent-hi";
const FOOT_HEAD =
  "m-0 mb-3.5 text-[13px] font-bold tracking-[.1em] text-steel uppercase";

function Footer({ home = false }: { home?: boolean }) {
  return (
    <footer className={WRAP}>
      <div
        className={cx(
          "border-line tablet:grid-cols-2 narrow:grid-cols-1 mt-12 grid grid-cols-[2fr_repeat(3,1fr)] gap-8 border-t pt-14 pb-8",
          home && "mobile:gap-7 mobile:pt-10 mobile:pb-6"
        )}>
        <div>
          <Brand home={home} footer />
          <p className="text-steel m-0 mt-3 max-w-[34ch] text-[14px]">
            Activity &amp; market tracker for Warframe. Free and open source.
          </p>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>Product</h5>
          <a className={FOOT_LINK} href="/#features">
            Features
          </a>
          <a className={FOOT_LINK} href="/#how">
            How it works
          </a>
          <a className={FOOT_LINK} href="/#faq">
            FAQ
          </a>
          <a className={FOOT_LINK} href={IOS}>
            iOS app
          </a>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>Developers</h5>
          <a className={FOOT_LINK} href={GITHUB}>
            GitHub
          </a>
          <a className={FOOT_LINK} href="/swagger">
            API docs
          </a>
          <a className={FOOT_LINK} href="/status">
            Status
          </a>
        </div>
        <div>
          <h5 className={FOOT_HEAD}>Legal</h5>
          <a className={FOOT_LINK} href="/legal/contact">
            Contact
          </a>
          <a className={FOOT_LINK} href="/legal/privacy-policy">
            Privacy
          </a>
          <a className={FOOT_LINK} href="/legal/privacy-choices">
            Privacy choices
          </a>
          <a className={FOOT_LINK} href="/legal/terms-of-service">
            Terms
          </a>
        </div>
      </div>
      <div className="text-steel flex flex-wrap justify-between gap-x-8 gap-y-4 pt-2 pb-12 text-[14px]">
        <span className="max-w-[640px]">
          WFHub is an independent community project. Warframe is a trademark of
          Digital Extremes. WFHub is not affiliated with or endorsed by Digital
          Extremes.
        </span>
      </div>
    </footer>
  );
}

export function Page({
  children,
  ios = true,
  home = false,
  footer = true,
  banner,
}: {
  children: ReactNode;
  ios?: boolean;
  home?: boolean;
  footer?: boolean;
  banner?: ReactNode;
}) {
  return (
    <>
      <div
        className="fixed inset-0 z-[-1] bg-[radial-gradient(900px_600px_at_80%_8%,rgba(240,170,66,.13),transparent_60%),radial-gradient(1100px_800px_at_10%_0%,#12394b,transparent_60%),linear-gradient(#071720,#050d13)]"
        aria-hidden="true"
      />
      {banner}
      <Header ios={ios} home={home} />
      {children}
      {footer && <Footer home={home} />}
    </>
  );
}
