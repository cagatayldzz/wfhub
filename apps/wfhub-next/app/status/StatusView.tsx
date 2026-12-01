"use client";

import { useEffect, useState } from "react";

import { cx } from "../../components/ui";

const DAYS = 90;

type Day = { date: string; downChecks: number };
type Service = {
  id: string;
  name: string;
  status: "up" | "down" | null;
  uptime: number | null;
  checkedAt: number;
  latencyMs: number;
  detail?: string;
  days: Day[];
};
type Tip = {
  kind: "up" | "down" | "none";
  date: string;
  minutes: number;
  left: number;
  top: number;
};

const dateFormat = new Intl.DateTimeFormat("en-US", {
  month: "short",
  day: "2-digit",
  year: "numeric",
  timeZone: "UTC",
});

const BAR = { up: "bg-[#34c784]", down: "bg-[#f05454]", none: "bg-[#1b2c37]" };

/**
 * The coloured dot: green when up, red when down; `none` is the dot of a day
 * that was not monitored.
 */
function Dot({ kind }: { kind?: string }) {
  const color =
    kind === "up"
      ? "bg-[#34c784]"
      : kind === "down"
        ? "bg-[#f05454]"
        : kind === "none"
          ? "bg-[#1b2c37] shadow-[inset_0_0_0_2px_#53707f]"
          : "bg-steel";
  return <span className={cx("size-3 flex-none rounded-[50%]", color)} />;
}

const CARD = "rounded-xl bg-panel shadow-[inset_0_0_0_1px_var(--color-line)]";

function ago(seconds: number) {
  const minutes = Math.max(0, Math.round((Date.now() / 1000 - seconds) / 60));
  if (minutes < 1) return "just now";
  if (minutes < 60) return minutes + " min ago";
  return Math.round(minutes / 60) + " h ago";
}

function Bars({
  days,
  onTip,
}: {
  days: Day[];
  onTip: (tip: Tip | null) => void;
}) {
  const byDate = new Map(days.map((day) => [day.date, day]));
  const bars = [];
  for (let i = DAYS - 1; i >= 0; i--) {
    const date = new Date(Date.now() - i * 86400000).toISOString().slice(0, 10);
    const day = byDate.get(date);
    const kind = !day ? "none" : day.downChecks > 0 ? "down" : "up";
    const minutes = day ? day.downChecks * 5 : 0;
    const show = (el: HTMLElement) => {
      const box = el.getBoundingClientRect();
      onTip({
        kind,
        date,
        minutes,
        left: box.left + box.width / 2 + window.scrollX,
        top: box.bottom + 14 + window.scrollY,
      });
    };
    bars.push(
      <div
        key={date}
        className={cx(
          "min-w-0.5 flex-1 rounded-[2px] hover:[filter:brightness(1.25)] focus-visible:[filter:brightness(1.25)]",
          BAR[kind]
        )}
        tabIndex={0}
        onMouseEnter={(e) => show(e.currentTarget)}
        onFocus={(e) => show(e.currentTarget)}
        onClick={(e) => show(e.currentTarget)}
        onMouseLeave={() => onTip(null)}
        onBlur={() => onTip(null)}
      />
    );
  }
  return <div className="mt-4 mb-2 flex h-[34px] gap-0.5">{bars}</div>;
}

export function StatusView() {
  const [services, setServices] = useState<Service[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [tip, setTip] = useState<Tip | null>(null);

  useEffect(() => {
    const hide = () => setTip(null);
    document.addEventListener("scroll", hide, { passive: true });
    fetch("/api/status", { cache: "no-store" })
      .then((response) => {
        if (!response.ok) throw new Error("HTTP " + response.status);
        return response.json();
      })
      .then((body: { services: Service[] }) => setServices(body.services))
      .catch((e: Error) => setError(e.message));
    return () => document.removeEventListener("scroll", hide);
  }, []);

  const known = (services ?? []).filter((s) => s.status);
  const down = known.filter((s) => s.status === "down");
  let bannerKind = "";
  let summary = "Loading…";
  if (error) {
    bannerKind = "down";
    summary = "Could not load the status (" + error + ")";
  } else if (services) {
    bannerKind = !known.length ? "none" : down.length ? "down" : "up";
    summary = !known.length
      ? "No checks yet"
      : down.length
        ? down
            .map((s) =>
              s.id === "compare"
                ? "The two APIs show different data"
                : s.name + " is down"
            )
            .join(" · ")
        : "All systems operational";
  }

  return (
    <>
      <div
        className={cx(
          "flex items-center gap-3 rounded-xl px-[22px] py-[18px] text-[18px] font-bold",
          bannerKind === "up"
            ? "bg-[rgba(52,199,132,.12)] shadow-[inset_0_0_0_1px_rgba(52,199,132,.45)]"
            : bannerKind === "down"
              ? "bg-[rgba(240,84,84,.12)] shadow-[inset_0_0_0_1px_rgba(240,84,84,.5)]"
              : "bg-panel shadow-[inset_0_0_0_1px_var(--color-line)]"
        )}>
        <Dot kind={bannerKind} />
        <span>{summary}</span>
      </div>
      <div>
        {services?.map((service) => {
          const compare = service.id === "compare";
          const parts = service.status
            ? ["Last check " + ago(service.checkedAt)]
            : [];
          if (service.status && !compare) parts.push(service.latencyMs + " ms");
          if (service.status === "down" && service.detail)
            parts.push(service.detail);
          return (
            <section
              className={cx(CARD, "mt-5 px-[22px] py-5")}
              key={service.id}>
              <div className="flex flex-wrap items-center gap-2.5">
                <h2 className="m-0 text-[18px] font-bold">{service.name}</h2>
                <span className="text-soft ml-auto flex items-center gap-2 text-[15px] font-semibold">
                  <Dot kind={service.status || ""} />
                  {service.status === "up"
                    ? compare
                      ? "Matching"
                      : "Operational"
                    : service.status === "down"
                      ? compare
                        ? "Differs"
                        : "Down"
                      : "No data yet"}
                </span>
              </div>
              <Bars days={service.days} onTip={setTip} />
              <div className="text-steel flex justify-between text-[13px]">
                <span>{DAYS} days ago</span>
                <span>
                  {service.uptime === null ? "" : service.uptime + "% uptime"}
                </span>
                <span>Today</span>
              </div>
              {parts.length > 0 && (
                <p className="text-steel m-0 mt-2.5 text-[14px]">
                  {parts.join(" · ")}
                </p>
              )}
            </section>
          );
        })}
      </div>
      <p className="text-steel mt-7 mb-3.5 text-[14px]">
        Checked every 5 minutes. Uptime is for the last 90 days.
      </p>
      {tip && (
        <div
          className="pointer-events-none absolute z-10 min-w-[190px] rounded-[10px] bg-[#15242d] px-4 py-3 text-[14px] shadow-[0_0_0_1px_var(--color-line),0_12px_32px_rgba(0,0,0,.5)]"
          style={{ left: Math.max(8, tip.left - 95), top: tip.top }}>
          <div className="flex items-center gap-2.5 font-semibold">
            <Dot kind={tip.kind} />
            {
              { up: "Operational", down: "Downtime", none: "Not monitored" }[
                tip.kind
              ]
            }
          </div>
          {tip.kind === "down" && (
            <div className="text-steel mt-2 text-[13px]">
              Down for {tip.minutes} minute{tip.minutes === 5 ? "" : "s"}
            </div>
          )}
          {tip.kind === "none" && (
            <div className="text-steel mt-2 text-[13px]">Not monitored</div>
          )}
          <div className="border-line text-steel mt-2.5 border-t pt-2.5 text-center text-[13px]">
            {dateFormat.format(new Date(tip.date + "T00:00:00Z"))}
          </div>
        </div>
      )}
    </>
  );
}
