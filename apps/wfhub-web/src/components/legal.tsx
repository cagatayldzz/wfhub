import type { ComponentProps, ReactNode } from "react";

import { cx, Eyebrow, WRAP } from "./ui";

// The contact, privacy and terms pages.

export function LegalMain({ children }: { children: ReactNode }) {
  return (
    <main className={cx(WRAP, "max-w-[780px] flex-1 pt-14 pb-24")}>
      {children}
    </main>
  );
}

export function LegalEyebrow(props: ComponentProps<"p">) {
  return <Eyebrow tone="legal" {...props} />;
}

export function LegalTitle(props: ComponentProps<"h1">) {
  return <h1 className="my-4 text-[clamp(36px,5vw,54px)]" {...props} />;
}

export function Intro(props: ComponentProps<"p">) {
  return <p className="text-steel m-0 mb-10 text-[19px]" {...props} />;
}

export function Note(props: ComponentProps<"p">) {
  return <p className="text-steel -mt-6 mb-10 text-[14px] italic" {...props} />;
}

export function Section({
  title,
  children,
}: {
  title: string;
  children: ReactNode;
}) {
  return (
    <section className="border-line border-t py-7">
      <h2 className="m-0 mb-2.5 text-[22px] font-bold tracking-[-.01em]">
        {title}
      </h2>
      {children}
    </section>
  );
}

export function P(props: ComponentProps<"p">) {
  return <p className="text-steel m-0 text-[16px] [&+p]:mt-4" {...props} />;
}

export function A(props: ComponentProps<"a">) {
  return (
    <a
      className="text-accent hover:text-accent-hi underline underline-offset-3"
      {...props}
    />
  );
}
