import { defineConfig, devices } from '@playwright/test'

const webUrl = `http://127.0.0.1:${process.env.GYST_WEB_PORT ?? '5173'}`
const serverUrl = `http://localhost:${process.env.GYST_SERVER_PORT ?? '8081'}`
const reuseExistingServer = !process.env.CI

export default defineConfig({
  testDir: './e2e',
  forbidOnly: !!process.env.CI,
  use: { baseURL: webUrl, trace: 'retain-on-failure' },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      name: 'Ktor',
      command: 'just server',
      cwd: '..',
      url: `${serverUrl}/health`,
      reuseExistingServer,
      timeout: 120_000,
    },
    {
      name: 'Vite',
      command: 'pnpm dev --host 127.0.0.1',
      url: webUrl,
      reuseExistingServer,
    },
  ],
})
