// @vitest-environment node
import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const css = readFileSync(new URL('./tokens.css', import.meta.url), 'utf8');

function token(name: string): string {
  const match = css.match(new RegExp(`--${name}:\\s*([^;]+);`));
  if (!match?.[1]) throw new Error(`Token --${name} is not defined`);
  return match[1].trim();
}

function luminance(hex: string): number {
  const channels = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255);
  const [r, g, b] = channels.map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4)) as [number, number, number];
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(foreground: string, background: string): number {
  const [light, dark] = [luminance(token(foreground)), luminance(token(background))].sort((a, b) => b - a) as [number, number];
  return (light + 0.05) / (dark + 0.05);
}

describe('design tokens', () => {
  it.each([
    ['color-text', 'color-background'],
    ['color-text', 'color-surface'],
    ['color-text-muted', 'color-background'],
    ['color-text-muted', 'color-surface'],
    ['color-on-primary', 'color-primary'],
    ['color-danger', 'color-background'],
    ['color-danger', 'color-surface'],
  ])('textOn_%s_%s_hasAtLeast4.5To1Contrast', (foreground, background) => {
    expect(contrast(foreground, background)).toBeGreaterThanOrEqual(4.5);
  });

  it.each([
    ['color-border', 'color-background'],
    ['color-focus', 'color-background'],
    ['color-focus', 'color-surface'],
    ['color-primary', 'color-background'],
  ])('control_%s_on_%s_hasAtLeast3To1Contrast', (foreground, background) => {
    expect(contrast(foreground, background)).toBeGreaterThanOrEqual(3);
  });

  it('touchTargetIsAtLeast44Pixels', () => {
    expect(parseFloat(token('touch-target')) * 16).toBeGreaterThanOrEqual(44);
  });
});
