import { beforeEach, describe, expect, it, vi } from 'vitest'
import { maintenanceApi } from '../maintenanceApi'
import { apiClient } from '../../../config/apiClient'

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    put: vi.fn(),
  },
}))

describe('maintenanceApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('reads the public maintenance state', async () => {
    apiClient.get.mockResolvedValue({ data: { enabled: true } })

    expect(await maintenanceApi.get()).toBe(true)
    expect(apiClient.get).toHaveBeenCalledWith('/maintenance')
  })

  it('treats a missing body as off', async () => {
    apiClient.get.mockResolvedValue({ data: {} })

    expect(await maintenanceApi.get()).toBe(false)
  })

  it('sends the switch value to the admin endpoint', async () => {
    apiClient.put.mockResolvedValue({ data: { enabled: false } })

    expect(await maintenanceApi.set(false)).toBe(false)
    expect(apiClient.put).toHaveBeenCalledWith('/admin/maintenance', { enabled: false })
  })
})
