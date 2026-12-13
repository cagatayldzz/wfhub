import {
  A,
  Intro,
  LegalEyebrow,
  LegalMain,
  LegalTitle,
  Note,
  P,
  Section,
} from "../../components/legal";
import { Page } from "../../components/Shell";

export default function PrivacyChoices() {
  return (
    <Page>
      <LegalMain>
        <LegalEyebrow>Information</LegalEyebrow>
        <LegalTitle>Privacy choices</LegalTitle>
        <Intro>Options for managing information on your device.</Intro>
        <Note>
          Draft for review: available privacy rights and request channels depend
          on the final service and applicable law, and must be confirmed by the
          site operator before this page is published as final.
        </Note>
        <Section title="App preferences">
          <P>
            You can change supported preferences in the app’s Settings. The
            preferences are stored on your device by the operating system. On
            iOS, the Mastery checklist also syncs through iCloud; turn it off in
            your device’s iCloud settings. On Android, your preferences can be
            part of your Google backup; turn it off in your device’s backup
            settings. Uninstalling the app removes its data from the device.
          </P>
        </Section>
        <Section title="Advertising choices">
          <P>
            The iOS and Android apps use Google’s privacy messaging tools. When a
            choice is required, the app presents a message before ads are
            requested; when available, you can revisit your choices under
            Settings → Privacy options. You can also review advertising and
            tracking settings on your device (on Android, you can reset or
            delete your advertising ID; on iOS, you can allow or refuse
            tracking per app). See{" "}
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
