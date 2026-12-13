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

export default function PrivacyPolicy() {
  return (
    <Page>
      <LegalMain>
        <LegalEyebrow>Information</LegalEyebrow>
        <LegalTitle>Privacy policy</LegalTitle>
        <Intro>How WFHub handles information when you use the project.</Intro>
        <Note>
          Draft for review: the site operator must confirm the retention
          periods, contact details, store declarations, and applicable legal
          requirements before this notice is published as final.
        </Note>
        <Section title="Information on your device">
          <P>
            The iOS and Android apps store your preferences on your device:
            your Tenno name, platform, language, appearance and theme, whether
            you finished the welcome screens, and the items you tick off in the
            Mastery checklist. The apps have no account or sign-in.
          </P>
          <P>
            On iOS, the Mastery checklist is also kept in Apple’s iCloud
            key-value storage so it stays the same on your devices that use the
            same Apple Account; this is handled by Apple, and you can turn it
            off in your device’s iCloud settings. On Android, device backup is
            enabled: when Android backup or device transfer is on, only these
            preferences (name, platform, language, theme, and Mastery marks) are
            included in your Google backup, which is covered by Google’s terms
            and your device’s backup settings. Downloaded images and other cached
            files are not backed up. Uninstalling the app removes the data on
            the device.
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
            The services are: the WFHub API and website (hosted on Cloudflare),
            the community API Warframe Status (api.warframestat.us), which some
            app versions use as the source or fallback for world-state data,
            Warframe Market (api.warframe.market) for market orders and items,
            and GitHub (raw.githubusercontent.com) for Codex images. The apps do
            not send your name or Mastery marks to any of them.
          </P>
          <P>
            To answer world-state requests, the WFHub API itself downloads the
            game’s public world state from the game’s servers, sometimes through
            a proxy service. These requests are made by the API and contain no
            information about you.
          </P>
        </Section>
        <Section title="Advertising and privacy choices">
          <P>
            The iOS and Android apps use Google Mobile Ads to display
            advertisements and Google User Messaging Platform to manage
            applicable privacy choices. Google and its advertising partners may
            collect and use information such as IP address, device and
            advertising identifiers, device information, and interactions with
            ads to provide, measure, and, where permitted, personalize
            advertising. The data and purposes depend on your choices, device
            settings, and applicable requirements. The Android app declares the
            advertising ID permission for this purpose.
          </P>
          <P>
            No ad is requested before the privacy message has been answered,
            when one is required. On iOS the app may also ask for permission to
            track you across other companies’ apps and websites; if you decline,
            ads can still be shown but are not personalized with that data. If
            privacy options are available, you can revisit them in Settings →
            Privacy options, on both iOS and Android. You can also manage
            advertising and tracking permissions in your device settings. Learn{" "}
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
            daily-changing hash derived from your IP address (for 48 hours at
            most); it does not store the address in the feedback database.
            Feedback is kept only as long as it is needed to review and act on
            it. Contact us about your feedback using the address below.
          </P>
        </Section>
        <Section title="This website and the API">
          <P>
            The website is a static site; it has no accounts, cookies, or
            analytics. The site and API use Cloudflare hosting, which processes
            technical request information such as IP addresses to provide and
            secure the service, and Cloudflare Workers logs, which are not
            retained after they are viewed live. The site loads fonts from
            Google Fonts, which may receive your IP address. The public status
            page is fed by checks that the service runs on itself every few
            minutes; these hold no information about visitors and are deleted
            after 90 days.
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
