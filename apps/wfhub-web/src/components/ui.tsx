import type { ComponentProps } from "react";

export const cx = (...parts: (string | false | null | undefined)[]) =>
  parts.filter(Boolean).join(" ");

/** The page width: 1160px, with 16px of air on each side on a small screen. */
export const WRAP = "mx-auto w-[min(1160px,100%_-_32px)]";

const BUTTON =
  "inline-flex items-center justify-center gap-2 rounded-lg font-bold [transition:transform_.15s,box-shadow_.15s]";
const VARIANTS = {
  primary:
    "bg-[linear-gradient(135deg,var(--color-accent-hi),var(--color-accent))] text-ink shadow-[0_8px_28px_rgba(240,170,66,.28)] hover:[transform:translateY(-2px)] hover:shadow-[0_12px_34px_rgba(240,170,66,.38)]",
  ghost:
    "bg-transparent text-soft shadow-[inset_0_0_0_1.5px_var(--color-line)] hover:shadow-[inset_0_0_0_1.5px_var(--color-steel)]",
};
const SIZES = {
  normal: "min-h-12 px-6",
  small: "min-h-10 px-[18px] text-[15px]",
  hero: "min-h-[52px] px-7 text-[16px]",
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
  legal: "text-[16px] text-steel",
  /** In the section heads of the home page. */
  section: "text-[18px] text-soft mobile:text-[16px]",
};

/** The small orange-lined label above a heading. */
export function Eyebrow({
  tone = "accent",
  className,
  ...props
}: ComponentProps<"p"> & { tone?: keyof typeof TONES }) {
  return (
    <p
      className={cx(
        "before:bg-accent m-0 inline-flex items-center gap-2.5 font-bold tracking-[.14em] uppercase before:h-0.5 before:w-7 before:content-['']",
        TONES[tone],
        className
      )}
      {...props}
    />
  );
}
