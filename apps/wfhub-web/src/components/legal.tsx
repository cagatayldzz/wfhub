import {
  Children,
  type ComponentProps,
  createContext,
  isValidElement,
  type ReactNode,
  useContext,
} from "react";

import { Page } from "./Shell";
import { cx, Eyebrow, WRAP } from "./ui";

// The help, contact, changelog, privacy, terms and credits pages: the same layout as the legal pages of the Hexumi website.

const TABS = [
  ["support", "Help"],
  ["contact", "Contact"],
  ["changelog", "Release notes"],
  ["privacy-policy", "Privacy policy"],
  ["privacy-choices", "Privacy choices"],
  ["terms-of-service", "Terms"],
  ["credits", "Credits"],
] as const;

export type LegalName = (typeof TABS)[number][0];

/**
 * `cards` are always open, `article` is long text with a list of its sections
 * beside it, `folded` (questions) and `versions` (release notes) open on a
 * tap.
 */
type Layout = "cards" | "article" | "folded" | "versions";

const CARD =
  "rounded-[20px] bg-panel shadow-[inset_0_0_0_1px_var(--color-line)]";

const SectionContext = createContext<{ layout: Layout; first: boolean }>({
  layout: "cards",
  first: false,
});

const slug = (title: string) =>
  title
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-|-$/g, "");

/** The other pages of help and legal text, one tap away. */
function Tabs({ current }: { current: LegalName }) {
  return (
    <nav className="mb-10 flex flex-wrap gap-2">
      {TABS.map(([name, label]) => (
        <a
          className={cx(
            "rounded-full px-4 py-2 text-[14px] font-medium",
            name === current
              ? "bg-accent text-ink"
              : "text-soft hover:text-fg shadow-[inset_0_0_0_1px_var(--color-line)]"
          )}
          href={`/legal/${name}`}
          aria-current={name === current ? "page" : undefined}
          key={name}>
          {label}
        </a>
      ))}
    </nav>
  );
}

export function LegalPage({
  name,
  layout,
  eyebrow,
  title,
  intro,
  note,
  children,
}: {
  name: LegalName;
  layout: Layout;
  eyebrow: string;
  title: string;
  intro: string;
  note?: string;
  children: ReactNode;
}) {
  const sections = Children.toArray(children).filter(
    isValidElement<{ title: string }>
  );
  const cards = sections.map((section, index) => (
    <SectionContext value={{ layout, first: index === 0 }} key={section.key}>
      {section}
    </SectionContext>
  ));
  return (
    <Page>
      <main
        className={cx(
          WRAP,
          layout === "article" ? "max-w-[1000px]" : "max-w-[780px]",
          "mobile:pt-8 flex-1 pt-14 pb-24"
        )}>
        <Tabs current={name} />
        <header className="mobile:mb-7 mb-10">
          <Eyebrow tone="section" className="mb-3">
            {eyebrow}
          </Eyebrow>
          <h1 className="m-0 text-[clamp(32px,4.4vw,52px)] leading-[1.08] font-bold tracking-[-.03em]">
            {title}
          </h1>
          <p className="text-soft mobile:text-[16px] m-0 mt-4 max-w-[640px] text-[17px]">
            {intro}
          </p>
          {note && (
            <p className="text-steel m-0 mt-4 max-w-[640px] text-[14px] italic">
              {note}
            </p>
          )}
        </header>
        {layout === "article" ? (
          <div className="tablet:grid-cols-[minmax(0,1fr)] grid grid-cols-[220px_minmax(0,1fr)] items-start gap-10">
            <aside className="tablet:static sticky top-24">
              <p className="m-0 mb-2 text-[13px] font-semibold">On this page</p>
              <ul className="m-0 list-none p-0">
                {sections.map(({ key, props }) => (
                  <li key={key}>
                    <a
                      className="text-steel hover:text-accent-hi block py-1.5 text-[14px]"
                      href={`#${slug(props.title)}`}>
                      {props.title}
                    </a>
                  </li>
                ))}
              </ul>
            </aside>
            <div className="grid gap-4">{cards}</div>
          </div>
        ) : (
          <div className="grid gap-3">{cards}</div>
        )}
      </main>
    </Page>
  );
}

export function Section({
  title,
  children,
}: {
  title: string;
  children: ReactNode;
}) {
  const { layout, first } = useContext(SectionContext);
  if (layout === "folded" || layout === "versions")
    return (
      <details className={cx("group", CARD)} open={first}>
        <summary className="after:text-accent mobile:px-5 flex cursor-pointer list-none items-center justify-between gap-4 px-6 py-5 after:text-[24px] after:leading-none after:content-['+'] group-open:after:content-['−'] [&::-webkit-details-marker]:hidden">
          <h2 className="m-0 text-[17px] font-semibold">{title}</h2>
          {layout === "versions" && first && (
            <span className="bg-accent text-ink mr-auto rounded-full px-2.5 py-0.5 text-[12px] font-semibold">
              Latest
            </span>
          )}
        </summary>
        <div className="mobile:px-5 px-6 pb-6">{children}</div>
      </details>
    );
  return (
    <section
      className={cx(
        CARD,
        "mobile:p-5",
        layout === "article" ? "scroll-mt-24 p-7" : "p-8"
      )}
      id={slug(title)}>
      <h2
        className={cx(
          "m-0 mb-3 font-semibold",
          layout === "article" ? "text-[20px]" : "text-[22px]"
        )}>
        {title}
      </h2>
      {children}
    </section>
  );
}

export function P(props: ComponentProps<"p">) {
  return (
    <p className="text-soft m-0 text-[16px] leading-7 [&+p]:mt-4" {...props} />
  );
}

export function Ul(props: ComponentProps<"ul">) {
  return (
    <ul
      className="text-soft marker:text-accent m-0 mt-3 list-disc pl-5 text-[16px] leading-7 [&_li]:mt-1.5"
      {...props}
    />
  );
}

export function A(props: ComponentProps<"a">) {
  return (
    <a
      className="text-accent-hi hover:text-fg underline underline-offset-3"
      {...props}
    />
  );
}
