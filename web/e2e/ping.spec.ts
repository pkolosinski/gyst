import { expect, test } from '@playwright/test'
import { ulid } from 'ulid'

const pingApi = /\/api\/pings(?:\/|$)/

test('creates and toggles a ping that stays checked after reload', async ({ page, request }) => {
  const label = `Persistence ${ulid()}`
  await page.goto('/')
  await page.getByRole('textbox', { name: 'New ping' }).fill(label)
  const [created] = await Promise.all([
    page.waitForResponse(
      (response) => pingApi.test(response.url()) && response.request().method() === 'PUT',
    ),
    page.getByRole('button', { name: 'Add ping' }).click(),
  ])

  try {
    expect(created.status()).toBe(200)
    const ping = page.getByRole('checkbox', { name: label, exact: true })
    await expect(ping).not.toBeChecked()
    await ping.click()
    await expect(ping).toBeChecked()

    await page.reload()
    await expect(ping).toBeChecked()
  } finally {
    await expect(await request.delete(created.url())).toBeOK()
  }
})

test('reports an unconfirmed toggle and disables editing when the API is unreachable', async ({
  page,
  request,
}) => {
  const id = ulid()
  const label = `Disconnection ${id}`
  const pingPath = `/api/pings/${id}`

  try {
    await expect(
      await request.put(pingPath, {
        data: { label, done: false, updatedAt: new Date().toISOString() },
      }),
    ).toBeOK()
    await page.goto('/')
    const ping = page.getByRole('checkbox', { name: label, exact: true })
    await expect(ping).toBeEnabled()

    await page.route(pingApi, (route) => route.abort())
    await ping.click()

    const disconnected = page
      .getByRole('alert')
      .filter({ hasText: 'Disconnected from the server.' })
    await expect(disconnected).toContainText('Showing the last loaded list.')
    await expect(
      page.getByRole('alert').filter({ hasText: 'Could not confirm the change.' }),
    ).toBeVisible()
    await expect(ping).not.toBeChecked()
    await expect(ping).toBeDisabled()
    await expect(page.getByRole('textbox', { name: 'New ping' })).toBeDisabled()
    await expect(page.getByRole('button', { name: `Remove ${label}` })).toBeDisabled()

    await page.unroute(pingApi)
    await page.getByRole('button', { name: 'Retry connection' }).click()
    await expect(disconnected).toBeHidden()
    await expect(ping).toBeEnabled()
    await expect(ping).not.toBeChecked()
  } finally {
    await expect(await request.delete(pingPath)).toBeOK()
  }
})
