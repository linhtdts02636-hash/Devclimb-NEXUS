// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import MaintenancePage from '../MaintenancePage.vue'
import { maintenanceApi } from '../../../features/admin/maintenanceApi'
import { rememberMaintenanceStatus } from '../../../router/guards/maintenanceGuard'

const replaceMock = vi.fn()

vi.mock('vue-router', () => ({
  useRouter: () => ({ replace: replaceMock }),
}))

vi.mock('../../../features/admin/maintenanceApi', () => ({
  maintenanceApi: { get: vi.fn() },
}))

vi.mock('../../../router/guards/maintenanceGuard', () => ({
  rememberMaintenanceStatus: vi.fn(),
}))

// jsdom không có ResizeObserver và matchMedia, mà nền lưới ô cần cả hai.
class ResizeObserverStub {
  observe() {}
  disconnect() {}
}

function mountPage() {
  return mount(MaintenancePage, { global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } } })
}

describe('MaintenancePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
    vi.stubGlobal('ResizeObserver', ResizeObserverStub)
    window.matchMedia = vi.fn().mockReturnValue({ matches: true })
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  it('shows the friendly message, the polling status and an admin sign-in link', async () => {
    maintenanceApi.get.mockResolvedValue(true)

    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.find('main h1').text()).toBe("We'll be right back")
    expect(wrapper.find('[role="status"]').text()).toContain('Checking every 30 seconds')
    expect(wrapper.find('[role="status"]').text()).toContain('Last checked')
    expect(wrapper.text()).toContain('Admin sign in')
    expect(wrapper.text()).not.toContain('503')
    expect(replaceMock).not.toHaveBeenCalled()
    expect(rememberMaintenanceStatus).toHaveBeenCalledWith(true)
    wrapper.unmount()
  })

  it('goes home once maintenance is over, found by the periodic check', async () => {
    maintenanceApi.get.mockResolvedValueOnce(true).mockResolvedValue(false)

    const wrapper = mountPage()
    await flushPromises()
    expect(replaceMock).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(30000)

    expect(rememberMaintenanceStatus).toHaveBeenLastCalledWith(false)
    expect(replaceMock).toHaveBeenCalledWith('/')
    wrapper.unmount()
  })

  it('disables the button while a manual check is running', async () => {
    maintenanceApi.get.mockResolvedValueOnce(true)
    let finishCheck
    maintenanceApi.get.mockReturnValueOnce(new Promise((resolve) => { finishCheck = resolve }))

    const wrapper = mountPage()
    await flushPromises()
    await wrapper.find('button.btn').trigger('click')

    expect(wrapper.find('button.btn').attributes('disabled')).toBeDefined()
    expect(wrapper.find('button.btn').text()).toBe('Checking…')

    finishCheck(true)
    await flushPromises()
    expect(wrapper.find('button.btn').attributes('disabled')).toBeUndefined()
    wrapper.unmount()
  })

  it('ignores network errors and stops polling after unmount', async () => {
    maintenanceApi.get.mockRejectedValue(new Error('offline'))

    const wrapper = mountPage()
    await flushPromises()
    wrapper.unmount()
    maintenanceApi.get.mockClear()
    await vi.advanceTimersByTimeAsync(60000)

    expect(replaceMock).not.toHaveBeenCalled()
    expect(maintenanceApi.get).not.toHaveBeenCalled()
  })
})
