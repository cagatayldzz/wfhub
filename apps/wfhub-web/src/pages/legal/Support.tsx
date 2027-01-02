import { A, LegalPage, P, Section } from "../../components/legal";

export default function Support() {
  return (
    <LegalPage
      name="support"
      layout="folded"
      eyebrow="Help"
      title="WFHub support"
      intro="Short answers to common questions. If yours is not here, write to us.">
      <Section title="Do I need an account?">
        <P>
          No. There is no account or sign-in. Your Tenno name and platform are
          optional and stay in the app.
        </P>
      </Section>
      <Section title="Why is an activity list empty or out of date?">
        <P>
          WFHub shows live game data from external sources, and some activities
          are not running all the time. Data can also be delayed or unavailable.
          Check your connection and that the platform in Settings is the one you
          play on.
        </P>
      </Section>
      <Section title="Is my Mastery checklist linked to my game account?">
        <P>
          No. You tick the items yourself. On iPhone and iPad the checklist is
          kept in iCloud, so it follows you to your other devices.
        </P>
      </Section>
      <Section title="Can I change the language and theme?">
        <P>
          Yes. Open Settings to choose one of 15 languages, a theme and the
          light, dark or system appearance. Animated backgrounds are turned off
          with Reduce Motion and Low Power Mode.
        </P>
      </Section>
      <Section title="Is there an Android app?">
        <P>
          The Android app is in closed testing. You can{" "}
          <A href="/android-test">join the test</A>.
        </P>
      </Section>
      <Section title="How do I send feedback or report a problem?">
        <P>
          Open Feedback in the app’s Settings. You can also write to{" "}
          <A href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</A> and
          include your device model and system version.
        </P>
      </Section>
    </LegalPage>
  );
}
