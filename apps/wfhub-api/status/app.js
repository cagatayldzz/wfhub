(async () => {
  const banner = document.getElementById("banner");
  const summary = document.getElementById("summary");
  const list = document.getElementById("services");
  const DAYS = 90;

  const el = (tag, className, text) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
  };

  function ago(seconds) {
    const minutes = Math.max(0, Math.round((Date.now() / 1000 - seconds) / 60));
    if (minutes < 1) return "just now";
    if (minutes < 60) return minutes + " min ago";
    return Math.round(minutes / 60) + " h ago";
  }

  const tip = el("div", "tip");
  tip.hidden = true;
  document.body.append(tip);
  const dateFormat = new Intl.DateTimeFormat("en-US", { month: "short", day: "2-digit", year: "numeric", timeZone: "UTC" });

  function showTip(bar) {
    const { kind, date, uptime, failed, compare } = bar.dataset;
    const title = {
      up: compare === "true" ? "All comparisons matched" : "All checks passed",
      warn: compare === "true" ? "Some comparisons differed" : "Some checks failed",
      down: compare === "true" ? "All comparisons differed" : "All checks failed",
      none: "No checks recorded",
    }[kind];
    tip.replaceChildren();
    const head = el("div", "tip-head");
    head.append(el("span", "dot " + kind), title);
    tip.append(head);
    if (kind !== "none") {
      const rate = uptime + (compare === "true" ? "% matched" : "% uptime");
      tip.append(el("div", "tip-sub", failed === "0" ? rate : rate + " · " + failed + " failed"));
    }
    tip.append(el("div", "tip-date", dateFormat.format(new Date(date + "T00:00:00Z"))));
    tip.hidden = false;
    const box = bar.getBoundingClientRect();
    const width = tip.offsetWidth;
    const left = Math.min(Math.max(8, box.left + box.width / 2 - width / 2), document.documentElement.clientWidth - width - 8);
    tip.style.left = left + window.scrollX + "px";
    tip.style.top = box.bottom + 14 + window.scrollY + "px";
  }
  const hideTip = () => { tip.hidden = true; };

  function bars(service, today) {
    const byDate = new Map(service.days.map((day) => [day.date, day]));
    const wrap = el("div", "bars");
    for (let i = DAYS - 1; i >= 0; i--) {
      const date = new Date(today - i * 86400000).toISOString().slice(0, 10);
      const day = byDate.get(date);
      const allFailed = day && (day.checks === undefined ? day.uptime === 0 : day.downChecks === day.checks);
      const kind = !day ? "none" : allFailed ? "down" : day.downChecks > 0 ? "warn" : "up";
      const bar = el("div", "bar " + kind);
      Object.assign(bar.dataset, { kind, date, compare: service.id === "compare" });
      if (day) Object.assign(bar.dataset, { uptime: day.uptime, failed: day.downChecks });
      bar.tabIndex = 0;
      bar.addEventListener("mouseenter", () => showTip(bar));
      bar.addEventListener("focus", () => showTip(bar));
      bar.addEventListener("click", () => showTip(bar));
      bar.addEventListener("mouseleave", hideTip);
      bar.addEventListener("blur", hideTip);
      wrap.append(bar);
    }
    return wrap;
  }
  document.addEventListener("scroll", hideTip, { passive: true });

  try {
    const response = await fetch("/api/status", { cache: "no-store" });
    if (!response.ok) throw new Error("HTTP " + response.status);
    const { services, today = Date.now() } = await response.json();
    const latestCheck = Math.max(...services.map((service) => service.checkedAt ?? 0));
    for (const service of services) {
      const card = el("section", "service");
      const row = el("div", "row");
      const dot = el("span", "dot");
      const compare = service.id === "compare";
      const skipped = compare && (service.checkedAt ?? 0) < latestCheck;
      const state = el("span", "state " + (skipped ? "none" : service.status || ""));
      state.append(dot, skipped ? "Comparison unavailable" : service.status === "up" ? (compare ? "Matching" : "Operational") : service.status === "down" ? (compare ? "Differs" : "Down") : "No data yet");
      row.append(el("h2", "", service.name), state);
      const scale = el("div", "scale");
      scale.append(el("span", "", (DAYS - 1) + " days ago"), el("span", "", service.uptime === null ? "" : service.uptime + (compare ? "% matched" : "% uptime")), el("span", "", "Today"));
      card.append(row, bars(service, today), scale);
      if (service.status) {
        const parts = ["Last check " + ago(service.checkedAt)];
        if (!compare) parts.push(service.latencyMs + " ms");
        if (service.status === "down" && service.detail) parts.push(service.detail);
        card.append(el("p", "detail", parts.join(" · ")));
      }
      list.append(card);
    }
    const known = services.filter((service) => service.status);
    const down = known.filter((service) => service.status === "down" && (service.id !== "compare" || service.checkedAt === latestCheck));
    const broken = down.map((service) => (service.id === "compare" ? "The two APIs show different data" : service.name + " is down"));
    const allUp = services.length > 0 && services.every((service) => service.status === "up" && service.checkedAt === latestCheck);
    banner.classList.add(broken.length ? "down" : allUp ? "up" : "none");
    summary.textContent = broken.length ? broken.join(" · ") : allUp ? "All systems operational" : known.length ? "Waiting for current checks" : "No checks yet";
  } catch (error) {
    banner.classList.add("down");
    summary.textContent = "Could not load the status (" + error.message + ")";
  }
})();
