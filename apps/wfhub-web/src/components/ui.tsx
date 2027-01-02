import type { ComponentProps } from "react";

export const cx = (...parts: (string | false | null | undefined)[]) =>
  parts.filter(Boolean).join(" ");

/** The page width: 1160px, with 16px of air on each side on a small screen. */
export const WRAP = "mx-auto w-[min(1160px,100%_-_32px)]";

const BUTTON =
  "inline-flex items-center justify-center gap-2 rounded-control text-[15px] font-medium [transition:background-color_.15s,box-shadow_.15s]";
const VARIANTS = {
  primary: "bg-accent text-ink hover:bg-accent-hi",
  ghost:
    "bg-transparent text-soft shadow-[inset_0_0_0_1px_var(--color-line)] hover:shadow-[inset_0_0_0_1px_var(--color-steel)]",
};
const SIZES = {
  normal: "min-h-11 px-5",
  small: "min-h-9 px-4 text-[14px]",
  hero: "min-h-14 px-8 text-[17px]",
};

export function Button({
  variant = "primary",
  size = "normal",
  className,
  ...props
}: ComponentProps<"a"> & {
  variant?: keyof typeof VARIANTS;
  size?: keyof typeof SIZES;
}) {
  return (
    <a
      className={cx(BUTTON, VARIANTS[variant], SIZES[size], className)}
      {...props}
    />
  );
}

const TONES = {
  accent: "text-[13px] text-accent",
  /** In the legal pages. */
  legal: "text-[15px] text-steel",
  /** In the section heads of the home page. */
  section: "text-[14px] text-accent-hi",
};

/** The small sentence-case label above a heading. */
export function Eyebrow({
  tone = "accent",
  className,
  ...props
}: ComponentProps<"p"> & { tone?: keyof typeof TONES }) {
  return (
    <p
      className={cx(
        "m-0 inline-flex items-center font-medium",
        TONES[tone],
        className
      )}
      {...props}
    />
  );
}
