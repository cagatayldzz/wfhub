import type { Metadata } from "next";
import { Page } from "../../../components/Shell";

export const metadata: Metadata = { title: "Privacy policy — WFHub", description: "How WFHub handles information when you use the project." };

export default function PrivacyPolicy() {
  return (
    <Page>
      <main className="wrap legal">
        <p className="eyebrow">Information</p><h1>Privacy policy</h1>
        <p className="intro">How WFHub handles information when you use the project.</p><p className="note">Draft for review: the site operator must confirm hosting, retention, contact details, and applicable legal requirements before publishing this policy.</p>
        <section><h2>Information on your device</h2><p>The iOS app stores preferences such as your Tenno name, platform, and appearance using the platform’s local settings.</p></section>
        <section><h2>Network requests</h2><p>The apps request world-state data, Codex data, market information, and images from external providers. Those providers and the network may receive technical information such as your IP address when a request is made. Their own policies apply to their services.</p><p>External services include Warframe Status, Warframe Market, and WFHub data and image endpoints.</p></section>
        <section><h2>Advertising and privacy choices</h2><p>The iOS app uses Google Mobile Ads to display advertisements and Google User Messaging Platform to manage applicable privacy choices. Google and its advertising partners may collect and use information such as IP address, device and advertising identifiers, device information, and interactions with ads to provide, measure, and, where permitted, personalize advertising. The data and purposes depend on your choices, device settings, and applicable requirements.</p><p>When required, the app presents a privacy message. If privacy options are available, you can revisit them in Settings → Privacy options. You can also manage advertising and tracking permissions in your device settings. Learn <a href="https://policies.google.com/technologies/partner-sites">how Google uses data from partner apps</a> and see our <a href="/legal/privacy-choices">privacy choices</a> page.</p></section>
        <section><h2>Feedback</h2><p>If you send feedback in the app, we store its title, category, message and submission time in Cloudflare D1 so we can review it. Please do not include sensitive or unnecessary personal information. To limit abuse, the service temporarily stores a keyed, daily-changing hash derived from your IP address; it does not store the address in the feedback database. Contact us about your feedback using the address below.</p></section>
        <section><h2>This website</h2><p>This website is plain HTML and CSS. The site and API use Cloudflare hosting, which may process technical request information such as IP addresses to provide and secure the service. The site also loads fonts from Google Fonts. Hosting configuration and retention should be confirmed before publication.</p></section>
        <section><h2>Questions</h2><p>Contact <a href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</a> for privacy questions. Do not post sensitive personal data in public GitHub issues.</p></section>
      </main>
    </Page>
  );
}
