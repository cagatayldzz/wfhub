import type { Metadata } from "next";

import {
  A,
  Intro,
  LegalEyebrow,
  LegalMain,
  LegalTitle,
  P,
  Section,
} from "../../../components/legal";
import { Page } from "../../../components/Shell";
import { Button } from "../../../components/ui";

export const metadata: Metadata = {
  title: "Contact — WFHub",
  description: "Have a question or found an issue?",
};

export default function Contact() {
  return (
    <Page>
      <LegalMain>
        <LegalEyebrow>Information</LegalEyebrow>
        <LegalTitle>Contact</LegalTitle>
        <Intro>Have a question or found an issue?</Intro>
        <Section title="Get in touch">
          <P>
            For questions or feedback, contact Çağatay Yıldız at{" "}
            <A href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</A>.
          </P>
          <P>
            For technical issues, you can also review existing issues or open a
            new one on GitHub.
          </P>
          <Button
            className="mt-4"
            href="https://github.com/cagatayldzz/wfhub/issues">
            Visit GitHub issues ↗
          </Button>
        </Section>
        <Section title="Before you post">
          <P>
            GitHub issues are public. Do not include personal information,
            account credentials, or other sensitive details in an issue.
          </P>
        </Section>
      </LegalMain>
    </Page>
  );
}
