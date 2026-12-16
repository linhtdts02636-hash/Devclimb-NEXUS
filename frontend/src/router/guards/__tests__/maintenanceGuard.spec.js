// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { checkMaintenanceAccess, forgetMaintenanceStatus, rememberMaintenanceStatus } from '../maintenanceGuard'
import { maintenanceApi } from '../../../features/admin/maintenanceApi'

const authStore = { status: 'signedOut', profile: null, initialize: vi.fn() }

vi.mock('../../../stores/authStore', () => ({ useAuthStore: () => authStore }))
vi.mock('../../../features/admin/maintenanceApi', () => ({ maintenanceApi: { get: vi.fn() } }))

describe('checkMaintenanceAccess', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    forgetMaintenanceStatus()
    authStore.status = 'signedOut'
    authStore.profile = null
    authStore.initialize.mockResolvedValue()
  })

  it('lets everyone through when maintenance is off, without waiting for the session', async () => {
    maintenanceApi.get.mockResolvedValue(false)

    expect(await checkMaintenanceAccess({ path: '/puzzles' })).toBe(true)
    expect(authStore.initialize).not.toHaveBeenCalled()
  })

  it('sends a guest straight to the maintenance page', async () => {
    maintenanceApi.get.mockResolvedValue(true)

    expect(await checkMaintenanceAccess({ path: '/' })).toBe('/maintenance')
  })

  it('sends a signed-in regular user to the maintenance page', async () => {
    maintenanceApi.get.mockResolvedValue(true)
    authStore.status = 'authenticated'
    authStore.profile = { admin: false }

    expect(await checkMaintenanceAccess({ path: '/home' })).toBe('/maintenance')
  })

  it('lets a signed-in admin through', async () => {
    maintenanceApi.get.mockResolvedValue(true)
    authStore.status = 'authenticated'
    authStore.profile = { admin: true }

    expect(await checkMaintenanceAccess({ path: '/admin' })).toBe(true)
  })

  it('keeps /login and /maintenance open without even asking the API', async () => {
    expect(await checkMaintenanceAccess({ path: '/login' })).toBe(true)
    expect(await checkMaintenanceAccess({ path: '/maintenance' })).toBe(true)
    expect(maintenanceApi.get).not.toHaveBeenCalled()
  })

  it('fails open when the status cannot be fetched', async () => {
    maintenanceApi.get.mockRejectedValue(new Error('offline'))

    expect(await checkMaintenanceAccess({ path: '/puzzles' })).toBe(true)
  })

  it('caches the answer between navigations and shares one in-flight request', async () => {
    maintenanceApi.get.mockResolvedValue(true)

    await Promise.all([checkMaintenanceAccess({ path: '/' }), checkMaintenanceAccess({ path: '/puzzles' })])
    await checkMaintenanceAccess({ path: '/home' })

    expect(maintenanceApi.get).toHaveBeenCalledTimes(1)
  })

  it('uses the status remembered by the maintenance page so leaving it is not bounced back', async () => {
    rememberMaintenanceStatus(false)

    expect(await checkMaintenanceAccess({ path: '/' })).toBe(true)
    expect(maintenanceApi.get).not.toHaveBeenCalled()
  })
})
