import { configureAxe } from 'vitest-axe';

/**
 * Accessibility check for a rendered screen. jsdom has no layout or canvas, so axe cannot measure colour contrast here:
 * contrast is proven on the design tokens themselves (src/styles/tokens.test.ts).
 */
export const axe = configureAxe({ rules: { 'color-contrast': { enabled: false } } });
