"use client";

import { useEffect, useState } from "react";

type Item = { id?: number | string; title: string; category: string; message: string; created_at: string };

export function FeedbackList() {
  const [items, setItems] = useState<Item[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetch("/api/admin/feedback", { credentials: "same-origin", cache: "no-store" })
      .then((response) => {
        if (!response.ok) throw new Error("HTTP " + response.status);
        return response.json();
      })
      .then(setItems)
      .catch((e: Error) => setError(e.message));
  }, []);

  const meta = error ? "Could not load feedback (" + error + ")" : items ? items.length + " item" + (items.length === 1 ? "" : "s") : "Loading…";

  return (
    <>
      <div className="meta">{meta}</div>
      {items?.map((item, i) => (
        <div className="item" key={item.id ?? i}>
          <div className="row">
            <span className="title">{item.title}</span>
            <span className={"tag " + String(item.category).replace(/[^a-z]/g, "")}>{item.category}</span>
            <span className="date">{new Date(item.created_at).toLocaleString()}</span>
          </div>
          <div className="msg">{item.message}</div>
        </div>
      ))}
    </>
  );
}
