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
  title: "Terms of service — WFHub",
  description: "Information about using WFHub and its content.",
};

export default function TermsOfService() {
  return (
    <Page>
      <LegalMain>
        <LegalEyebrow>Information</LegalEyebrow>
        <LegalTitle>Terms of service</LegalTitle>
        <Intro>Information about using WFHub and its content.</Intro>
        <Note>
          Draft for review: the project operator should confirm the applicable
          terms and legal requirements before publication.
        </Note>
        <Section title="About WFHub">
          <P>
            WFHub is a community companion project for Warframe. It is not
            affiliated with or endorsed by Digital Extremes. Warframe names,
            trademarks, and related materials belong to their respective owners.
          </P>
        </Section>
        <Section title="Information and availability">
          <P>
            WFHub displays information from external sources. Data can be
            delayed, incomplete, or unavailable. Check the original source
            before relying on time-sensitive information or making a trade.
          </P>
        </Section>
        <Section title="External services">
          <P>
            Links to services such as Warframe Market are provided for
            convenience. Those services have their own terms and policies, which
            apply when you use them.
          </P>
        </Section>
        <Section title="Use of the service">
          <P>
            Use WFHub lawfully and do not attempt unauthorized access or misuse
            of the service.{" "}
          </P>
        </Section>
        <Section title="Project support">
          <P>
            For questions or issues, contact{" "}
            <A href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</A> or
            see the <A href="/legal/contact">contact page</A>.
          </P>
        </Section>
      </LegalMain>
    </Page>
  );
}
