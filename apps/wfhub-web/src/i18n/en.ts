// The English texts: the source of every other language (the type `Dict` is made from them).
export const en = {
  nav: {
    features: "Features",
    how: "How it works",
    faq: "FAQ",
    android: "Android",
    github: "GitHub",
    getIos: "Get the iOS app",
    language: "Language",
  },
  home: {
    title: "WFHub — Activity & Market Tracker",
    description:
      "Track live activities, browse the item catalogue, and check market orders with WFHub.",
    banner: "WFHub is now live on iOS",
    bannerCta: "Download →",
    badge: "Now on iOS",
    h1a: "Every Warframe activity,",
    h1b: "one tap away.",
    lead: "Live activities, the full Codex catalogue and the latest market orders. The companion app built for Tenno who don’t want to alt-tab.",
    getIos: "Get the iOS app",
    seeInside: "See what’s inside ↓",
    androidLink: "Android tester? Join the closed test →",
    free: "Free · For iPhone and iPad",
    stats: ["live activities", "languages", "open source", "accounts needed"],
    builtWith: "Built with",
    live: "Live",
    liveH2: "Everything that’s happening, right now.",
    liveLead: "Real-time world state, organised the way you actually play.",
    liveLink: "Explore the app →",
    features: [
      {
        title: "Sorties & Archon Hunts",
        text: "Daily and weekly missions with their modifiers, always current.",
      },
      {
        title: "Void Fissures",
        text: "Filter by tier and mission type to find the run you want.",
      },
      {
        title: "World cycles",
        text: "Day and night for every open world, with time left.",
      },
      {
        title: "Baro Ki'Teer",
        text: "When he lands, where, and everything he brings.",
      },
      {
        title: "Nightwave",
        text: "Every act and its standing, so no rank goes to waste.",
      },
      {
        title: "Market orders",
        text: "Latest buy and sell orders for any item, at a glance.",
      },
    ],
    showcase: [
      "Night in",
      "Arrives at Kronia Relay",
      "3 missions · Corrupted",
      "Act 3 · Week 2",
    ],
    how: "How it works",
    howH2: "From launch to plan in seconds.",
    steps: [
      { t: "Open", p: "Live activities load instantly, no account needed." },
      {
        t: "Browse",
        p: "Search the Codex: warframes, weapons, mods and more.",
      },
      { t: "Price", p: "Check current market orders before you trade." },
      {
        t: "Stay ahead",
        p: "Know what resets next and plan your session.",
      },
    ],
    open: "Open source",
    openH2: "Free, independent, community-built.",
    openLink: "Explore the code →",
    principles: [
      {
        t: "Free to use",
        p: "Install it and go: there is no account to create.",
      },
      {
        t: "Open code",
        p: "A Rust core and native apps. Read it on GitHub.",
      },
      {
        t: "Privacy you can read",
        p: "What is collected, and your choices for ads, are in the privacy policy.",
      },
      {
        t: "Fast everywhere",
        p: "Native apps on a Rust core keep everything snappy.",
      },
    ],
    faq: "FAQ",
    faqH2: "Good to know.",
    faqs: [
      {
        q: "Is WFHub free?",
        a: "Yes. The app is free to use and its code is open source. It shows ads; the privacy policy explains what they involve.",
      },
      {
        q: "Which platforms are supported?",
        a: "WFHub is available on the App Store for iPhone and iPad. The Android version is in closed testing on Google Play.",
      },
      {
        q: "Which languages does it support?",
        a: "15 languages, including the Codex catalogue.",
      },
      {
        q: "Is it affiliated with Digital Extremes?",
        a: "No. WFHub is independent and not endorsed by Digital Extremes. Warframe is their trademark.",
      },
      {
        q: "Where does the data come from?",
        a: "Live world state from the game and the community-maintained WFCD catalogue.",
      },
    ],
    ctaH2: "Your Tenno toolkit is waiting.",
    ctaGithub: "View on GitHub",
  },
  android: {
    title: "Android closed test — WFHub",
    description:
      "Join the WFHub Android closed test: sign up with your email and install the app from Google Play.",
    eyebrow: "Android closed test",
    h1a: "Help us test WFHub on",
    h1b: "Android.",
    lead: "Google Play requires at least 12 testers for 14 days before an app can go public. Join the closed test and help bring WFHub to everyone.",
    join: "Join the test ↗",
    free: "Free · Takes less than a minute",
    steps: [
      {
        t: "Sign up",
        p: "Fill in the short form with the email address of the Google account you use on your Android phone.",
      },
      {
        t: "Wait up to 24 hours",
        p: "We add your email to the closed test and access is granted within 24 hours.",
      },
      {
        t: "Install from Google Play",
        p: "Open the Google Play link below with the same Google account, join the test and install WFHub.",
      },
    ],
    afterH2: "After you sign up",
    afterP:
      "Within 24 hours we will give your email access to the test. Check the link below to join and install the app. Please keep WFHub installed for the full 14 days.",
    play: "Open on Google Play ↗",
    joinShort: "Join the test",
    note: "The Google Play link works only after your email has been added. Use the same Google account you signed up with.",
  },
  footer: {
    tagline: "Activity & market tracker for Warframe. Free and open source.",
    product: "Product",
    project: "Project",
    legal: "Legal",
    languages: "Languages",
    iosApp: "iOS app",
    androidTest: "Android test",
    help: "Help",
    changelog: "Changelog",
    credits: "Credits",
    contact: "Contact",
    privacy: "Privacy",
    privacyChoices: "Privacy choices",
    terms: "Terms",
    disclaimer:
      "WFHub is an independent community project. Warframe is a trademark of Digital Extremes. WFHub is not affiliated with or endorsed by Digital Extremes.",
  },
};

export type Dict = typeof en;
