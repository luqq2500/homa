import type { NextConfig } from 'next';

const config: NextConfig = {
  // The store build must be static output with client-side fetching (plan §4.1), so the web build is the same export.
  output: 'export',
  trailingSlash: true,
  images: { unoptimized: true },
  reactStrictMode: true,
  // Only *.page.tsx files are routes, so a page can have its test and its styles beside it.
  pageExtensions: ['page.tsx'],
};

export default config;
