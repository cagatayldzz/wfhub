"use client";

import { useEffect, useState } from "react";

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
type Tip = { kind: "up" | "down" | "none"; date: string; minutes: number; left: number; top: number };

const dateFormat = new Intl.DateTimeFormat("en-US", { month: "short", day: "2-digit", year: "numeric", timeZone: "UTC" });

function ago(seconds: number) {
  const minutes = Math.max(0, Math.round((Date.now() / 1000 - seconds) / 60));
  if (minutes < 1) return "just now";
  if (minutes < 60) return minutes + " min ago";
  return Math.round(minutes / 60) + " h ago";
}

function Bars({ days, onTip }: { days: Day[]; onTip: (tip: Tip | null) => void }) {
  const byDate = new Map(days.map((day) => [day.date, day]));
  const bars = [];
  for (let i = DAYS - 1; i >= 0; i--) {
    const date = new Date(Date.now() - i * 86400000).toISOString().slice(0, 10);
    const day = byDate.get(date);
    const kind = !day ? "none" : day.downChecks > 0 ? "down" : "up";
    const minutes = day ? day.downChecks * 5 : 0;
    const show = (el: HTMLElement) => {
      const box = el.getBoundingClientRect();
      onTip({ kind, date, minutes, left: box.left + box.width / 2 + window.scrollX, top: box.bottom + 14 + window.scrollY });
    };
    bars.push(
      <div
        key={date}
        className={"bar " + kind}
        tabIndex={0}
        onMouseEnter={(e) => show(e.currentTarget)}
        onFocus={(e) => show(e.currentTarget)}
        onClick={(e) => show(e.currentTarget)}
        onMouseLeave={() => onTip(null)}
        onBlur={() => onTip(null)}
      />,
    );
  }
  return <div className="bars">{bars}</div>;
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
  let bannerClass = "banner";
  let summary = "Loading…";
  if (error) {
    bannerClass += " down";
    summary = "Could not load the status (" + error + ")";
  } else if (services) {
    bannerClass += !known.length ? " none" : down.length ? " down" : " up";
    summary = !known.length
      ? "No checks yet"
      : down.length
        ? down.map((s) => (s.id === "compare" ? "The two APIs show different data" : s.name + " is down")).join(" · ")
        : "All systems operational";
  }

  return (
    <>
      <div className={bannerClass}>
        <span className="dot" />
        <span>{summary}</span>
      </div>
      <div>
        {services?.map((service) => {
          const compare = service.id === "compare";
          const parts = service.status ? ["Last check " + ago(service.checkedAt)] : [];
          if (service.status && !compare) parts.push(service.latencyMs + " ms");
          if (service.status === "down" && service.detail) parts.push(service.detail);
          return (
            <section className="service" key={service.id}>
              <div className="row">
                <h2>{service.name}</h2>
                <span className={"state " + (service.status || "")}>
                  <span className="dot" />
                  {service.status === "up" ? (compare ? "Matching" : "Operational") : service.status === "down" ? (compare ? "Differs" : "Down") : "No data yet"}
                </span>
              </div>
              <Bars days={service.days} onTip={setTip} />
              <div className="scale">
                <span>{DAYS} days ago</span>
                <span>{service.uptime === null ? "" : service.uptime + "% uptime"}</span>
                <span>Today</span>
              </div>
              {parts.length > 0 && <p className="detail">{parts.join(" · ")}</p>}
            </section>
          );
        })}
      </div>
      <p className="note">Checked every 5 minutes. Uptime is for the last 90 days.</p>
      {tip && (
        <div className="tip" style={{ left: Math.max(8, tip.left - 95), top: tip.top }}>
          <div className="tip-head">
            <span className={"dot " + tip.kind} />
            {{ up: "Operational", down: "Downtime", none: "Not monitored" }[tip.kind]}
          </div>
          {tip.kind === "down" && <div className="tip-sub">Down for {tip.minutes} minute{tip.minutes === 5 ? "" : "s"}</div>}
          {tip.kind === "none" && <div className="tip-sub">Not monitored</div>}
          <div className="tip-date">{dateFormat.format(new Date(tip.date + "T00:00:00Z"))}</div>
        </div>
      )}
    </>
  );
}
