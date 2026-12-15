// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import MaintenancePage from '../MaintenancePage.vue'
import { maintenanceApi } from '../../../features/admin/maintenanceApi'

const replaceMock = vi.fn()

vi.mock('vue-router', () => ({
  useRouter: () => ({ replace: replaceMock }),
}))

vi.mock('../../../features/admin/maintenanceApi', () => ({
  maintenanceApi: { get: vi.fn() },
}))

describe('MaintenancePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('stays on the page while maintenance is still on', async () => {
    maintenanceApi.get.mockResolvedValue(true)

    const wrapper = mount(MaintenancePage)
    await flushPromises()

    expect(wrapper.find('h1').text()).toContain('under maintenance')
    expect(replaceMock).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('goes home once maintenance is over, found by the periodic check', async () => {
    maintenanceApi.get.mockResolvedValueOnce(true).mockResolvedValue(false)

    const wrapper = mount(MaintenancePage)
    await flushPromises()
    expect(replaceMock).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(30000)

    expect(replaceMock).toHaveBeenCalledWith('/')
    wrapper.unmount()
  })

  it('ignores network errors and stops polling after unmount', async () => {
    maintenanceApi.get.mockRejectedValue(new Error('offline'))

    const wrapper = mount(MaintenancePage)
    await flushPromises()
    wrapper.unmount()
    maintenanceApi.get.mockClear()
    await vi.advanceTimersByTimeAsync(60000)

    expect(replaceMock).not.toHaveBeenCalled()
    expect(maintenanceApi.get).not.toHaveBeenCalled()
  })
})
