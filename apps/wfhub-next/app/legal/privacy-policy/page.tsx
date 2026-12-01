import type { Metadata } from "next";

import {
  A,
  Intro,
  LegalEyebrow,
  LegalMain,
  LegalTitle,
  Note,
  P,
  Section,
} from "../../../components/legal";
import { Page } from "../../../components/Shell";

export const metadata: Metadata = {
  title: "Privacy policy — WFHub",
  description: "How WFHub handles information when you use the project.",
};

export default function PrivacyPolicy() {
  return (
    <Page>
      <LegalMain>
        <LegalEyebrow>Information</LegalEyebrow>
        <LegalTitle>Privacy policy</LegalTitle>
        <Intro>How WFHub handles information when you use the project.</Intro>
        <Note>
          Draft for review: the site operator must confirm hosting, retention,
          contact details, and applicable legal requirements before publishing
          this policy.
        </Note>
        <Section title="Information on your device">
          <P>
            The iOS app stores preferences such as your Tenno name, platform,
            and appearance using the platform’s local settings.
          </P>
        </Section>
        <Section title="Network requests">
          <P>
            The apps request world-state data, Codex data, market information,
            and images from external providers. Those providers and the network
            may receive technical information such as your IP address when a
            request is made. Their own policies apply to their services.
          </P>
          <P>
            External services include Warframe Status, Warframe Market, and
            WFHub data and image endpoints.
          </P>
        </Section>
        <Section title="Advertising and privacy choices">
          <P>
            The iOS app uses Google Mobile Ads to display advertisements and
            Google User Messaging Platform to manage applicable privacy choices.
            Google and its advertising partners may collect and use information
            such as IP address, device and advertising identifiers, device
            information, and interactions with ads to provide, measure, and,
            where permitted, personalize advertising. The data and purposes
            depend on your choices, device settings, and applicable
            requirements.
          </P>
          <P>
            When required, the app presents a privacy message. If privacy
            options are available, you can revisit them in Settings → Privacy
            options. You can also manage advertising and tracking permissions in
            your device settings. Learn{" "}
            <A href="https://policies.google.com/technologies/partner-sites">
              how Google uses data from partner apps
            </A>{" "}
            and see our <A href="/legal/privacy-choices">privacy choices</A>{" "}
            page.
          </P>
        </Section>
        <Section title="Feedback">
          <P>
            If you send feedback in the app, we store its title, category,
            message and submission time in Cloudflare D1 so we can review it.
            Please do not include sensitive or unnecessary personal information.
            To limit abuse, the service temporarily stores a keyed,
            daily-changing hash derived from your IP address; it does not store
            the address in the feedback database. Contact us about your feedback
            using the address below.
          </P>
        </Section>
        <Section title="This website">
          <P>
            This website is plain HTML and CSS. The site and API use Cloudflare
            hosting, which may process technical request information such as IP
            addresses to provide and secure the service. The site also loads
            fonts from Google Fonts. Hosting configuration and retention should
            be confirmed before publication.
          </P>
        </Section>
        <Section title="Questions">
          <P>
            Contact{" "}
            <A href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</A> for
            privacy questions. Do not post sensitive personal data in public
            GitHub issues.
          </P>
        </Section>
      </LegalMain>
    </Page>
  );
}
