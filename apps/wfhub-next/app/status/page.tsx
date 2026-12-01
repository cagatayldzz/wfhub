import type { Metadata } from "next";
import { Page } from "../../components/Shell";
import { StatusView } from "./StatusView";
import "./status.css";

export const metadata: Metadata = {
  title: "WFHub Status",
  description: "Current status and uptime of the WFHub API and the Warframe Status API.",
};

export default function Status() {
  return (
    <Page ios={false} footer={false}>
      <main className="wrap status">
        <p className="eyebrow">Status</p>
        <h1>WFHub Status</h1>
        <StatusView />
      </main>
    </Page>
  );
}
