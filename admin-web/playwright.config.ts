import { defineConfig } from "@playwright/test";
const baseURL=process.env.PHASE5_WEB_URL??"http://127.0.0.1:3000";
if(!/^http:\/\/127\.0\.0\.1:\d{1,5}$/.test(baseURL))throw new Error("Test browser requires an explicit loopback URL");
export default defineConfig({
  testDir: "./tests/e2e",
  workers: 1,
  retries: 0,
  timeout: 180000,
  expect: { timeout: 20000 },
  reporter: [["list"], ["json", { outputFile: "test-results/results.json" }]],
  use: {
    actionTimeout: 15000,
    baseURL,
    browserName: "chromium",
    headless: true,
    viewport: { width: 1440, height: 1000 },
    trace: "off",
    video: "off",
    screenshot: "only-on-failure",
  },
});
