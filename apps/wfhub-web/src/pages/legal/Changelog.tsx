import { LegalPage, P, Section, Ul } from "../../components/legal";

// 3.0 is not out yet: it shows on the dev server only and is left out of the build.
const SHOW_3_0 = import.meta.env.DEV;

export default function Changelog() {
  return (
    <LegalPage
      name="changelog"
      layout="versions"
      eyebrow="What is new"
      title="Release notes"
      intro="What changed in each version of WFHub for iPhone and iPad, newest first.">
      {SHOW_3_0 && (
        <Section title="3.0">
          <P>
            <strong>
              Home Screen widgets, a daily checklist and a much better market.
            </strong>
          </P>
          <Ul>
            <li>
              New Home Screen widgets: world cycles, Baro Ki'Teer and your
              checklist progress
            </li>
            <li>New daily and weekly checklist with your own objectives</li>
            <li>
              Market: item search, item pages, set prices, favorites and a copy
              message button
            </li>
            <li>
              Search across every Codex category, and see detailed weapon stats
            </li>
            <li>
              Choose your live data source, and switch if one isn't responding
            </li>
            <li>Redesigned Settings, welcome tour and feedback form</li>
            <li>
              New activity cards with icons, rewards, progress bars and
              countdowns
            </li>
            <li>Smoother scrolling and animation, cleaner theme backgrounds</li>
            <li>Performance improvements and bug fixes</li>
          </Ul>
        </Section>
      )}
      <Section title="2.3">
        <P>
          <strong>
            Make WFHub look the way you want, and a new welcome screen for first
            launch.
          </strong>
        </P>
        <Ul>
          <li>
            22 themes in Settings: game updates, factions, the Orokin Era and
            seasonal looks
          </li>
          <li>
            Themes change the accent colour, buttons, titles and activity icons,
            with a soft animated background behind your content
          </li>
          <li>
            New welcome screen on first launch: choose your language, see what
            WFHub offers and set your Tenno name and platform
          </li>
          <li>Traditional Chinese (繁體中文), now 15 languages in total</li>
          <li>
            Animated backgrounds are turned off with Reduce Motion and Low Power
            Mode
          </li>
          <li>Performance improvements and bug fixes</li>
        </Ul>
      </Section>
      <Section title="2.2">
        <P>
          <strong>
            Sending feedback and tracking your Mastery Rank are now easier.
          </strong>
        </P>
        <Ul>
          <li>Send feedback directly from Settings</li>
          <li>Track your Mastery Rank with a checklist grouped by category</li>
          <li>Added Steel Path mastery data</li>
          <li>Improved translations in all 14 languages</li>
          <li>Performance improvements and bug fixes</li>
        </Ul>
      </Section>
      <Section title="2.1">
        <P>
          <strong>Void Fissures and Nightwave are now easier to follow.</strong>
        </P>
        <Ul>
          <li>Filter Void Fissures by relic tier</li>
          <li>
            Track the Nightwave season countdown and active challenges on the
            redesigned screen
          </li>
          <li>Check current construction progress</li>
        </Ul>
      </Section>
    </LegalPage>
  );
}
