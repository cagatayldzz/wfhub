import { Page } from "../components/Shell";
import { Button, Eyebrow, WRAP } from "../components/ui";
import { useT } from "../i18n";

const FORM = "https://forms.gle/o1Q3awFrDpXQD38BA";
const PLAY =
  "https://play.google.com/store/apps/details?id=com.wfhub.cagatayldzz";

export default function AndroidTest() {
  const t = useT().android;
  return (
    <Page>
      <main className={WRAP}>
        <section className="mobile:pt-9 mobile:pb-8 flex flex-col items-center pt-[72px] pb-12 text-center">
          <Eyebrow>{t.eyebrow}</Eyebrow>
          <h1 className="mobile:text-[clamp(32px,9vw,40px)] mt-5 mb-0 max-w-[18ch] text-[clamp(36px,5vw,60px)] leading-[1.06] font-bold tracking-[-.03em] text-balance [&:lang(ja,ko,zh,th)]:max-w-[30ch]">
            {t.h1a}{" "}
            <em className="text-accent-hi not-italic">{t.h1b}</em>
          </h1>
          <p className="text-soft mobile:text-[16px] mt-6 max-w-[56ch] text-[18px] leading-7">
            {t.lead}
          </p>
          <div className="mobile:w-full mobile:flex-col mt-8 flex flex-wrap justify-center gap-3">
            <Button size="hero" className="mobile:w-full" href={FORM}>
              {t.join}
            </Button>
          </div>
          <p className="text-steel mt-4 text-[14px]">
            {t.free}
          </p>
        </section>

        <section className="pb-12">
          <ol className="tablet:grid-cols-1 m-0 grid list-none grid-cols-3 gap-5 p-0">
            {t.steps.map((s, i) => (
              <li
                className="bg-panel rounded-[20px] px-6 py-7 shadow-[inset_0_0_0_1px_var(--color-line)]"
                key={s.t}>
                <span className="text-accent block text-[40px] leading-none font-medium tracking-[-.03em] opacity-90">
                  0{i + 1}
                </span>
                <h3 className="m-0 mt-4 mb-1.5 text-[17px] font-medium">
                  {s.t}
                </h3>
                <p className="text-steel m-0 text-[15px]">{s.p}</p>
              </li>
            ))}
          </ol>
        </section>

        <section className="mobile:px-5 mx-auto mb-12 max-w-[800px] rounded-3xl px-6 py-12 text-center shadow-[inset_0_0_0_1px_var(--color-line)] [background:radial-gradient(600px_300px_at_50%_0%,rgba(240,170,66,.18),transparent_70%),var(--color-panel)]">
          <h2 className="m-0 text-[clamp(24px,3vw,32px)] leading-[1.15] font-medium tracking-[-.02em]">
            {t.afterH2}
          </h2>
          <p className="text-soft mx-auto mt-4 mb-0 max-w-[52ch]">
            {t.afterP}
          </p>
          <div className="mt-7 flex flex-wrap justify-center gap-3">
            <Button className="mobile:w-full" href={PLAY}>
              {t.play}
            </Button>
            <Button variant="ghost" className="mobile:w-full" href={FORM}>
              {t.joinShort}
            </Button>
          </div>
          <p className="text-steel mt-5 mb-0 text-[13px]">
            {t.note}
          </p>
        </section>
      </main>
    </Page>
  );
}
