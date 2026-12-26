// End-to-end smoke test: signs in as each demo role, filters, reviews, approves,
// checks live updates between two browsers, and saves the screenshots used in the README.
// Needs the docker compose stack running with fresh demo data:
//   docker compose up -d --build --wait
//   docker run --rm --network host -v "$PWD/e2e:/work" -v "$PWD/docs/screenshots:/out" -w /work \
//     mcr.microsoft.com/playwright:v1.66.1-noble sh -c "npm install --no-audit --no-fund && node smoke.mjs"
import { chromium } from 'playwright';

const BASE = process.env.BASE_URL ?? 'http://localhost:3000';
const OUT = process.env.OUT_DIR ?? '/out';
const browser = await chromium.launch();
const viewport = { width: 1440, height: 900 };

async function signIn(email) {
  const ctx = await browser.newContext({ viewport });
  const page = await ctx.newPage();
  page.on('pageerror', (e) => console.log('PAGE ERROR', email, e.message));
  await page.goto(`${BASE}/login`);
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill('Demo123!');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('heading', { name: /Welcome back/ }).waitFor();
  return page;
}

// Sign-in page
{
  const ctx = await browser.newContext({ viewport });
  const page = await ctx.newPage();
  await page.goto(`${BASE}/login`);
  await page.getByRole('button', { name: 'Sign in' }).waitFor();
  await page.waitForTimeout(400);
  await page.screenshot({ path: `${OUT}/01-sign-in.png` });
  await ctx.close();
}

const jordan = await signIn('jordan@example.com');
await jordan.getByText('Live', { exact: true }).waitFor({ timeout: 10000 });
await jordan.waitForTimeout(400);
await jordan.screenshot({ path: `${OUT}/02-dashboard.png` });
console.log('dashboard ok, live indicator on');

await jordan.goto(`${BASE}/requests`);
await jordan.getByRole('link', { name: 'Payroll self-service portal' }).waitFor();
await jordan.waitForTimeout(400);
await jordan.screenshot({ path: `${OUT}/03-requests.png` });

// Filter by risk via chips and search
await jordan.getByRole('button', { name: 'High risk' }).click();
await jordan.waitForURL(/risk=HIGH/);
await jordan.getByRole('link', { name: 'Online forms builder' }).waitFor();
await jordan.waitForTimeout(500);
console.log('filter ok:', await jordan.locator('tbody tr').count(), 'high-risk rows');

// Sam's review in progress, with the checklist
const sam = await signIn('sam@example.com');
await sam.goto(`${BASE}/requests/4`);
await sam.getByRole('tab', { name: /Review checklist/ }).click();
await sam.getByTestId('risk-score').waitFor();
await sam.waitForTimeout(400);
await sam.screenshot({ path: `${OUT}/04-review-checklist.png` });

// Record a finding from the UI and check the score moves
const before = await sam.getByTestId('risk-score').textContent();
await sam.getByRole('group', { name: 'Result for NET-01' }).getByRole('button', { name: 'Gap' }).click();
await sam.waitForFunction((b) => document.querySelector('[data-testid="risk-score"]').textContent !== b, before);
console.log('risk score', before, '->', await sam.getByTestId('risk-score').textContent());

// Approved request overview
await jordan.goto(`${BASE}/requests/1`);
await jordan.getByRole('heading', { name: 'Payroll self-service portal' }).waitFor();
await jordan.waitForTimeout(400);
await jordan.screenshot({ path: `${OUT}/05-request-approved.png` });

// Live update: Jordan watches request 5 while Alex comments on it from another browser.
const alex = await signIn('alex@example.com');
await jordan.goto(`${BASE}/requests/5`);
await jordan.getByRole('heading', { name: 'Product analytics' }).waitFor();
await jordan.getByText('Live', { exact: true }).waitFor({ timeout: 10000 });
await alex.goto(`${BASE}/requests/5`);
await alex.getByRole('tab', { name: /Discussion/ }).click();
await alex.getByLabel('Comment').fill('The vendor confirmed data stays in US regions. DPA attached on the overview tab.');
await alex.getByRole('button', { name: 'Comment' }).click();
await jordan.getByText('Alex Kim just updated this request').waitFor({ timeout: 10000 });
await jordan.getByRole('tab', { name: 'Discussion (1)' }).click();
await jordan.waitForTimeout(400);
await jordan.screenshot({ path: `${OUT}/06-live-update.png` });
console.log('live update ok');

// Jordan finishes the review of request 5 from the UI and approves it
await jordan.getByRole('tab', { name: /Review checklist/ }).click();
const groups = jordan.getByRole('group', { name: /Result for/ });
const n = await groups.count();
for (let i = 0; i < n; i++) {
  await groups.nth(i).getByRole('button', { name: 'Pass' }).click();
  await groups.nth(i).locator('[aria-pressed="true"]').waitFor();
}
await jordan.getByText('This request can be approved').waitFor();
await jordan.getByRole('button', { name: 'Approve' }).click();
await jordan.getByRole('dialog').getByRole('button', { name: 'Approve' }).click();
await jordan.getByText('Approved', { exact: true }).first().waitFor();
console.log('approved from the UI after', n, 'findings');

// Submitter's view: new request form
await alex.goto(`${BASE}/requests/new`);
await alex.getByLabel('What are you adopting?').fill('Design collaboration tool');
await alex.getByLabel('Vendor or product').fill('Sketchpad Cloud');
await alex.getByLabel('Business problem').fill('Product designers want to share mockups and collect feedback from engineers.');
await alex.waitForTimeout(400);
await alex.screenshot({ path: `${OUT}/07-new-request.png` });

// Approved solutions: any submitter can see what has passed review, but not other people's requests
const taylor = await signIn('taylor@example.com');
await taylor.goto(`${BASE}/solutions`);
await taylor.getByRole('link', { name: 'Payroll self-service portal' }).waitFor();
await taylor.waitForTimeout(400);
await taylor.screenshot({ path: `${OUT}/09-approved-solutions.png` });
await taylor.getByRole('link', { name: 'Payroll self-service portal' }).click();
await taylor.getByText('Conditions of approval').waitFor();
console.log('approved solutions ok');

// Admin checklist
const admin = await signIn('admin@example.com');
await admin.goto(`${BASE}/admin/checklist`);
await admin.getByText('AUTH-01').waitFor();
await admin.waitForTimeout(400);
await admin.screenshot({ path: `${OUT}/08-admin-checklist.png` });

await browser.close();
console.log('screenshots done');
