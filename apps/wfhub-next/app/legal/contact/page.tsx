import type { Metadata } from "next";
import { Page } from "../../../components/Shell";

export const metadata: Metadata = { title: "Contact — WFHub", description: "Have a question or found an issue?" };

export default function Contact() {
  return (
    <Page>
      <main className="wrap legal">
        <p className="eyebrow">Information</p><h1>Contact</h1>
        <p className="intro">Have a question or found an issue?</p>
        <section><h2>Get in touch</h2><p>For questions or feedback, contact Çağatay Yıldız at <a href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</a>.</p><p>For technical issues, you can also review existing issues or open a new one on GitHub.</p><a className="btn" href="https://github.com/cagatayldzz/wfhub/issues">Visit GitHub issues ↗</a></section>
        <section><h2>Before you post</h2><p>GitHub issues are public. Do not include personal information, account credentials, or other sensitive details in an issue.</p></section>
      </main>
    </Page>
  );
}
