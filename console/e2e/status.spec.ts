import { expect, test } from '@playwright/test';

// Phase 0 exit: the Console's web build, served as static files, reaches the API's /health from a browser.
// Needs the API running with this page's origin allowed (HOMA_CORS_ALLOWED_ORIGINS).

test('theBuildReachesTheApi', async ({ page }) => {
  await page.goto('/');

  await expect(page.getByRole('heading', { level: 1, name: 'Homa Support Console' })).toBeVisible();
  await expect(page.getByRole('status')).toHaveText('The API is up.');
});

test('theBuildSaysItIsOfflineWhenTheApiCannotBeReached', async ({ page }) => {
  await page.route('**/health', (route) => route.abort('failed'));
  await page.goto('/');

  // The client retries a failed request twice before giving up.
  await expect(page.getByRole('heading', { name: "You're offline" })).toBeVisible({ timeout: 15_000 });
  await expect(page.getByRole('button', { name: 'Try again' })).toBeVisible();
});
