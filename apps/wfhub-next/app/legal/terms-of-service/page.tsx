import type { Metadata } from "next";
import { Page } from "../../../components/Shell";

export const metadata: Metadata = { title: "Terms of service — WFHub", description: "Information about using WFHub and its content." };

export default function TermsOfService() {
  return (
    <Page>
      <main className="wrap legal">
        <p className="eyebrow">Information</p><h1>Terms of service</h1>
        <p className="intro">Information about using WFHub and its content.</p><p className="note">Draft for review: the project operator should confirm the applicable terms and legal requirements before publication.</p>
        <section><h2>About WFHub</h2><p>WFHub is a community companion project for Warframe. It is not affiliated with or endorsed by Digital Extremes. Warframe names, trademarks, and related materials belong to their respective owners.</p></section>
        <section><h2>Information and availability</h2><p>WFHub displays information from external sources. Data can be delayed, incomplete, or unavailable. Check the original source before relying on time-sensitive information or making a trade.</p></section>
        <section><h2>External services</h2><p>Links to services such as Warframe Market are provided for convenience. Those services have their own terms and policies, which apply when you use them.</p></section>
        <section><h2>Use of the service</h2><p>Use WFHub lawfully and do not attempt unauthorized access or misuse of the service. </p></section>
        <section><h2>Project support</h2><p>For questions or issues, contact <a href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</a> or see the <a href="/legal/contact">contact page</a>.</p></section>
      </main>
    </Page>
  );
}
