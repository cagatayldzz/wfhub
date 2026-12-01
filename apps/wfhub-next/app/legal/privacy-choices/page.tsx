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
  title: "Privacy choices — WFHub",
  description: "Options for managing information on your device.",
};

export default function PrivacyChoices() {
  return (
    <Page>
      <LegalMain>
        <LegalEyebrow>Information</LegalEyebrow>
        <LegalTitle>Privacy choices</LegalTitle>
        <Intro>Options for managing information on your device.</Intro>
        <Note>
          Draft for review: available privacy rights and request channels depend
          on the final service and applicable law.
        </Note>
        <Section title="App preferences">
          <P>
            You can change supported preferences in the app’s Settings. iOS
            preferences are stored by the operating system.
          </P>
        </Section>
        <Section title="Advertising choices">
          <P>
            The iOS app uses Google’s privacy messaging tools. When a choice is
            required, the app presents a message; when available, you can
            revisit your choices under Settings → Privacy options. You can also
            review advertising and tracking settings on your device. See{" "}
            <A href="https://policies.google.com/technologies/partner-sites">
              how Google uses data from partner apps
            </A>
            .
          </P>
        </Section>
        <Section title="Third-party services">
          <P>
            The apps need network access to load live information and artwork.
            Opening external links takes you to third-party services, where
            their policies and controls apply.
          </P>
        </Section>
        <Section title="Privacy questions">
          <P>
            See the <A href="/legal/privacy-policy">privacy policy</A> or
            contact{" "}
            <A href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</A>.
            GitHub issues are public, so do not include sensitive information.
          </P>
        </Section>
      </LegalMain>
    </Page>
  );
}
