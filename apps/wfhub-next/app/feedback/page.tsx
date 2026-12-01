import type { Metadata } from "next";
import { FeedbackList } from "./FeedbackList";
import "./feedback.css";

export const metadata: Metadata = { title: "WFHub Feedback", robots: { index: false, follow: false } };

export default function Feedback() {
  return (
    <main className="feedback">
      <h1>Feedback</h1>
      <FeedbackList />
    </main>
  );
}
