import React from 'react';

export const WEB_LINKS = {
  home: 'https://sites.google.com/view/prayrtimings/home',
  privacy: 'https://sites.google.com/view/prayrtimings/Privacy',
  terms: 'https://sites.google.com/view/prayrtimings/terms-conditions',
  email: 'asmatullah9327@gmail.com',
  packageName: 'com.timing.prayer',
  appName: 'Prayer Times',
};

const Navbar: React.FC<{ activePage: 'home' | 'privacy' | 'terms' }> = ({ activePage }) => (
  <header
    style={{
      position: 'sticky',
      top: 0,
      zIndex: 50,
      backgroundColor: 'rgba(250, 247, 240, 0.92)',
      backdropFilter: 'blur(10px)',
      borderBottom: '1px solid #D5CEC0',
    }}
  >
    <div
      style={{
        maxWidth: '1080px',
        margin: '0 auto',
        padding: '14px 20px',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        flexWrap: 'wrap',
        gap: '12px',
      }}
    >
      <a
        href={WEB_LINKS.home}
        style={{
          display: 'flex',
          alignItems: 'center',
          gap: '10px',
          textDecoration: 'none',
          color: '#0F4C3A',
          fontFamily: 'Georgia, "Times New Roman", serif',
          fontSize: '22px',
          fontWeight: 700,
        }}
      >
        <span
          style={{
            width: '34px',
            height: '34px',
            borderRadius: '10px',
            background: 'linear-gradient(135deg, #0F4C3A, #07291E)',
            color: '#C89B3C',
            display: 'inline-flex',
            alignItems: 'center',
            justifyContent: 'center',
            fontSize: '18px',
          }}
        >
          ☽
        </span>
        <span>{WEB_LINKS.appName}</span>
      </a>
      <nav style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
        <NavLink href={WEB_LINKS.home} active={activePage === 'home'}>
          Home
        </NavLink>
        <NavLink href={WEB_LINKS.privacy} active={activePage === 'privacy'}>
          Privacy Policy
        </NavLink>
        <NavLink href={WEB_LINKS.terms} active={activePage === 'terms'}>
          Terms &amp; Conditions
        </NavLink>
        <NavLink href={`mailto:${WEB_LINKS.email}`} active={false}>
          Contact
        </NavLink>
      </nav>
    </div>
  </header>
);

const NavLink: React.FC<{ href: string; active: boolean; children: React.ReactNode }> = ({
  href,
  active,
  children,
}) => (
  <a
    href={href}
    style={{
      textDecoration: 'none',
      backgroundColor: active ? '#0F4C3A' : 'transparent',
      color: active ? '#FFFFFF' : '#171C19',
      fontSize: '14px',
      fontWeight: 600,
      padding: '8px 14px',
      borderRadius: '999px',
    }}
  >
    {children}
  </a>
);

const Footer: React.FC = () => (
  <footer
    style={{
      borderTop: '1px solid #D5CEC0',
      backgroundColor: '#F2ECE1',
      padding: '32px 20px',
    }}
  >
    <div
      style={{
        maxWidth: '1080px',
        margin: '0 auto',
        display: 'flex',
        flexWrap: 'wrap',
        justifyContent: 'space-between',
        alignItems: 'center',
        gap: '16px',
        fontSize: '13.5px',
        color: '#4E5651',
      }}
    >
      <div>
        <strong>{WEB_LINKS.appName}</strong> (<code>{WEB_LINKS.packageName}</code>) &nbsp;·&nbsp; ©
        2026 All rights reserved.
      </div>
      <div style={{ display: 'flex', gap: '18px', flexWrap: 'wrap' }}>
        <a href={WEB_LINKS.home} style={{ color: '#0F4C3A', textDecoration: 'none', fontWeight: 600 }}>
          Home
        </a>
        <a href={WEB_LINKS.privacy} style={{ color: '#0F4C3A', textDecoration: 'none', fontWeight: 600 }}>
          Privacy Policy
        </a>
        <a href={WEB_LINKS.terms} style={{ color: '#0F4C3A', textDecoration: 'none', fontWeight: 600 }}>
          Terms &amp; Conditions
        </a>
        <a
          href={`mailto:${WEB_LINKS.email}`}
          style={{ color: '#0F4C3A', textDecoration: 'none', fontWeight: 600 }}
        >
          {WEB_LINKS.email}
        </a>
      </div>
    </div>
  </footer>
);

export const HomePage: React.FC = () => (
  <div
    style={{
      minHeight: '100vh',
      backgroundColor: '#FAF7F0',
      color: '#171C19',
      fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
      lineHeight: 1.65,
    }}
  >
    <Navbar activePage="home" />
    <section
      style={{
        maxWidth: '1080px',
        margin: '0 auto',
        padding: '64px 20px 48px',
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))',
        gap: '36px',
        alignItems: 'center',
      }}
    >
      <div>
        <div
          style={{
            display: 'inline-block',
            backgroundColor: '#CFE8DD',
            color: '#07291E',
            padding: '6px 14px',
            borderRadius: '999px',
            fontSize: '12px',
            fontWeight: 700,
            letterSpacing: '0.04em',
            marginBottom: '16px',
          }}
        >
          100% OFFLINE-CAPABLE · ZERO ADS · NO TRACKING
        </div>
        <h1
          style={{
            fontFamily: 'Georgia, "Times New Roman", serif',
            fontSize: '44px',
            lineHeight: 1.15,
            color: '#0F4C3A',
            margin: '0 0 16px 0',
          }}
        >
          Sacred Daylight Sanctuary for Your Daily Salah
        </h1>
        <p style={{ fontSize: '17px', color: '#4E5651', margin: '0 0 28px 0' }}>
          <strong>{WEB_LINKS.appName}</strong> (<code>{WEB_LINKS.packageName}</code>) brings
          high-precision astronomical Salah timings, customizable local mosque Jamat &amp; Friday
          Jumu&rsquo;ah schedules, an anti-drift Qibla compass with live magnetic interference
          detection, authentic multi-language Daily Hadiths, and a dual Hijri &amp; Desi Bikrami
          calendar to your Android device.
        </p>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '12px' }}>
          <a
            href={WEB_LINKS.privacy}
            style={{
              backgroundColor: '#0F4C3A',
              color: '#FFFFFF',
              textDecoration: 'none',
              padding: '13px 24px',
              borderRadius: '14px',
              fontWeight: 600,
              fontSize: '15px',
            }}
          >
            Read Privacy Policy
          </a>
          <a
            href={WEB_LINKS.terms}
            style={{
              backgroundColor: '#F2ECE1',
              color: '#0F4C3A',
              border: '1px solid #D5CEC0',
              textDecoration: 'none',
              padding: '13px 22px',
              borderRadius: '14px',
              fontWeight: 600,
              fontSize: '15px',
            }}
          >
            Terms &amp; Conditions
          </a>
        </div>
      </div>
    </section>
    <Footer />
  </div>
);

export const PrivacyPolicyPage: React.FC = () => (
  <div
    style={{
      minHeight: '100vh',
      backgroundColor: '#FAF7F0',
      color: '#171C19',
      fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
      lineHeight: 1.65,
    }}
  >
    <Navbar activePage="privacy" />
    <main style={{ padding: '40px 16px 72px' }}>
      <div
        style={{
          maxWidth: '820px',
          margin: '0 auto',
          backgroundColor: '#F2ECE1',
          border: '1px solid #D5CEC0',
          borderRadius: '24px',
          padding: '40px 32px',
        }}
      >
        <h1
          style={{
            fontFamily: 'Georgia, "Times New Roman", serif',
            fontSize: '36px',
            color: '#0F4C3A',
            margin: '0 0 8px 0',
          }}
        >
          Privacy Policy — {WEB_LINKS.appName}
        </h1>
        <p style={{ fontSize: '14px', color: '#4E5651', marginBottom: '24px' }}>
          <strong>Package ID:</strong> <code>{WEB_LINKS.packageName}</code> &nbsp;·&nbsp;{' '}
          <strong>Effective Date:</strong> November 25, 2026
        </p>
        <p>
          <strong>{WEB_LINKS.appName}</strong> is an offline-first Islamic utility for daily Salah
          timings, Qibla direction, Hijri &amp; Bikrami calendars, Daily Hadith, and Tasbeeh
          counter. We do not collect, store, or share personal user data, do not require accounts,
          and do not include third-party advertising SDKs.
        </p>
        <p>
          Contact us at:{' '}
          <a href={`mailto:${WEB_LINKS.email}`} style={{ color: '#0F4C3A', fontWeight: 600 }}>
            {WEB_LINKS.email}
          </a>
        </p>
      </div>
    </main>
    <Footer />
  </div>
);

export const TermsConditionsPage: React.FC = () => (
  <div
    style={{
      minHeight: '100vh',
      backgroundColor: '#FAF7F0',
      color: '#171C19',
      fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
      lineHeight: 1.65,
    }}
  >
    <Navbar activePage="terms" />
    <main style={{ padding: '40px 16px 72px' }}>
      <div
        style={{
          maxWidth: '820px',
          margin: '0 auto',
          backgroundColor: '#F2ECE1',
          border: '1px solid #D5CEC0',
          borderRadius: '24px',
          padding: '40px 32px',
        }}
      >
        <h1
          style={{
            fontFamily: 'Georgia, "Times New Roman", serif',
            fontSize: '36px',
            color: '#0F4C3A',
            margin: '0 0 8px 0',
          }}
        >
          Terms &amp; Conditions — {WEB_LINKS.appName}
        </h1>
        <p style={{ fontSize: '14px', color: '#4E5651', marginBottom: '24px' }}>
          <strong>Package ID:</strong> <code>{WEB_LINKS.packageName}</code> &nbsp;·&nbsp;{' '}
          <strong>Effective Date:</strong> November 25, 2026
        </p>
        <p>
          By downloading or using <strong>{WEB_LINKS.appName}</strong>, you agree to use the app for
          personal, religious, and educational purposes. Prayer timings and compass readings are
          calculated on-device; please verify congregation (Jamat &amp; Jumu&rsquo;ah) timings with
          your local mosque.
        </p>
        <p>
          Contact us at:{' '}
          <a href={`mailto:${WEB_LINKS.email}`} style={{ color: '#0F4C3A', fontWeight: 600 }}>
            {WEB_LINKS.email}
          </a>
        </p>
      </div>
    </main>
    <Footer />
  </div>
);
