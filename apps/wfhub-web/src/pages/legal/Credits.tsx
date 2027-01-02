import { A, LegalPage, P, Section } from "../../components/legal";

export default function Credits() {
  return (
    <LegalPage
      name="credits"
      layout="article"
      eyebrow="Thanks"
      title="Credits and licences"
      intro="What WFHub is made of, and who the parts that are not ours belong to.">
      <Section title="Warframe">
        <P>
          Warframe and related names, images and assets belong to Digital
          Extremes and their respective rights holders. WFHub is an independent
          community project and is not affiliated with or endorsed by Digital
          Extremes. See the{" "}
          <A href="https://www.warframe.com/en/contentpolicy">
            Warframe content policy
          </A>
          .
        </P>
      </Section>
      <Section title="Game and market data">
        <P>
          Codex data and item images come from{" "}
          <A href="https://github.com/WFCD/warframe-items">
            WFCD/warframe-items
          </A>
          . Market orders and market images are provided by{" "}
          <A href="https://warframe.market">Warframe Market</A>. Some app
          versions use <A href="https://warframestat.us">WarframeStat.us</A> for
          world-state data. Each provider’s terms apply.
        </P>
      </Section>
      <Section title="Software">
        <P>
          The code of WFHub is on{" "}
          <A href="https://github.com/cagatayldzz/wfhub">GitHub</A> under the
          MIT license, which does not cover third-party artwork, names,
          trademarks or game data. The apps use the Google Mobile Ads SDK and
          the Google User Messaging Platform SDK under Google’s terms.
        </P>
      </Section>
      <Section title="Questions">
        <P>
          Write to{" "}
          <A href="mailto:cagatayldzz@gmail.com">cagatayldzz@gmail.com</A>.
        </P>
      </Section>
    </LegalPage>
  );
}
