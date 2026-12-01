import type { Metadata } from "next";

import { Page } from "../../components/Shell";
import { cx, Eyebrow, WRAP } from "../../components/ui";
import { StatusView } from "./StatusView";

export const metadata: Metadata = {
  title: "WFHub Status",
  description:
    "Current status and uptime of the WFHub API and the Warframe Status API.",
};

export default function Status() {
  return (
    <Page ios={false} footer={false}>
      <main className={cx(WRAP, "max-w-[780px] flex-1 pt-8 pb-24")}>
        <Eyebrow>Status</Eyebrow>
        <h1 className="mt-3 mb-6 text-[clamp(32px,5vw,44px)]">WFHub Status</h1>
        <StatusView />
      </main>
    </Page>
  );
}
