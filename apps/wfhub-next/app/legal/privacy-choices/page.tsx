import type { Metadata } from "next";
import { Page } from "../../../components/Shell";

export const metadata: Metadata = { title: "Privacy choices — WFHub", description: "Options for managing information on your device." };

export default function PrivacyChoices() {
  return (
    <Page>
      <main className="wrap legal">
        <p className="eyebrow">Information</p><h1>Privacy choices</h1>
        <p className="intro">Options for managing information on your device.</p><p className="note">Draft for review: available privacy rights and request channels depend on the final service and applicable law.</p>
        <section><h2>App preferences</h2><p>You can change supported preferences in the app’s Settings. iOS preferences are stored by the operating system.</p></section>
        <section><h2>Advertising choices</h2><p>The iOS app uses Google’s privacy messaging tools. When a choice is required, the app presents a message; when available, you can revisit your choices under Settings → Privacy options. You can also review advertising and tracking settings on your device. See <a href="https://policies.google.com/technologies/partner-sites">how Google uses data from partner apps</a>.</p></section>
        <section><h2>Third-party services</h2><p>The apps need network access to load live information and artwork. Opening external links takes you to third-party services, where their policies and controls apply.</p></section>
        <section><h2>Privacy questions</h2><p>See the <a href="/legal/privacy-policy">privacy policy</a> or contact <a href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</a>. GitHub issues are public, so do not include sensitive information.</p></section>
      </main>
    </Page>
  );
}
