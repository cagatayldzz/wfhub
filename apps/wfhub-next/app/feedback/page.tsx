import type { Metadata } from "next";

import { FeedbackList } from "./FeedbackList";

export const metadata: Metadata = {
  title: "WFHub Feedback",
  robots: { index: false, follow: false },
};

export default function Feedback() {
  return (
    <main className="m-0 bg-[#0b0b0f] p-6 text-[#e8e8ee] [font:15px/1.5_system-ui,sans-serif]">
      <h1 className="m-0 mb-1 text-[20px]">Feedback</h1>
      <FeedbackList />
    </main>
  );
}
