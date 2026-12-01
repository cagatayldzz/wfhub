"use client";

import { useEffect, useState } from "react";

import { cx } from "../../components/ui";

type Item = {
  id?: number | string;
  title: string;
  category: string;
  message: string;
  created_at: string;
};

const TAG: Record<string, string> = {
  bug: "bg-[#5b1f27]",
  suggestion: "bg-[#1f3b5b]",
};

export function FeedbackList() {
  const [items, setItems] = useState<Item[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetch("/api/admin/feedback", {
      credentials: "same-origin",
      cache: "no-store",
    })
      .then((response) => {
        if (!response.ok) throw new Error("HTTP " + response.status);
        return response.json();
      })
      .then(setItems)
      .catch((e: Error) => setError(e.message));
  }, []);

  const meta = error
    ? "Could not load feedback (" + error + ")"
    : items
      ? items.length + " item" + (items.length === 1 ? "" : "s")
      : "Loading…";

  return (
    <>
      <div className="mb-4 text-[#8a8a99]">{meta}</div>
      {items?.map((item, i) => (
        <div
          className="mb-3 rounded-[10px] border border-[#26262f] bg-[#13131a] px-4 py-3.5"
          key={item.id ?? i}>
          <div className="flex flex-wrap items-baseline gap-2.5">
            <span className="font-semibold">{item.title}</span>
            <span
              className={cx(
                "rounded-[99px] px-2 py-px text-[12px]",
                TAG[String(item.category).replace(/[^a-z]/g, "")] ??
                  "bg-[#26262f]"
              )}>
              {item.category}
            </span>
            <span className="ml-auto text-[12px] text-[#8a8a99]">
              {new Date(item.created_at).toLocaleString()}
            </span>
          </div>
          <div className="mt-2 [word-break:break-word] whitespace-pre-wrap">
            {item.message}
          </div>
        </div>
      ))}
    </>
  );
}
