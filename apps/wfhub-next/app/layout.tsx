import type { Metadata, Viewport } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "WFHub — Activity & Market Tracker",
  description:
    "Track live activities, browse the item catalogue, and check market orders with WFHub.",
  icons: { icon: "/assets/icon.png" },
};

export const viewport: Viewport = { themeColor: "#06121a" };

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html
      lang="en"
      className="bg-bg overflow-x-clip scroll-smooth [color-scheme:dark]">
      <head>
        <link rel="preconnect" href="https://fonts.googleapis.com" />
        <link
          rel="preconnect"
          href="https://fonts.gstatic.com"
          crossOrigin="anonymous"
        />
        <link
          rel="stylesheet"
          href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap"
        />
      </head>
      <body className="bg-bg text-fg m-0 flex min-h-screen flex-col overflow-x-clip font-sans text-[16px] leading-[1.6] antialiased">
        {children}
      </body>
    </html>
  );
}
