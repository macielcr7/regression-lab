import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './protected',
  workers: 1,
  outputDir: 'test-results/auth',
  timeout: 60000,
  reporter: 'list',
  use: {
    baseURL: 'http://127.0.0.1:' + (process.env.REGRESSION_LAB_WEB_PORT ?? '3000'),
    trace: 'off', video: 'off', screenshot: 'off',
  },
})
