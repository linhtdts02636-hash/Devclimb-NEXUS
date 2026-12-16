// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { ref } from 'vue'
import App from '../App.vue'
import { checkMaintenanceAccess } from '../router/guards/maintenanceGuard'

const replace = vi.fn()
const currentRoute = ref({ path: '/home' })

vi.mock('vue-router', () => ({
  useRouter: () => ({ replace, currentRoute }),
  RouterView: { template: '<div />' },
}))
vi.mock('../router/guards/maintenanceGuard', () => ({
  checkMaintenanceAccess: vi.fn(),
  forgetMaintenanceStatus: vi.fn(),
}))

describe('App maintenance watcher', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.clearAllMocks()
    currentRoute.value = { path: '/home' }
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('sends an already-open page to the maintenance page when maintenance turns on', async () => {
    checkMaintenanceAccess.mockResolvedValue('/maintenance')
    const wrapper = mount(App)

    await vi.advanceTimersByTimeAsync(30000)

    expect(checkMaintenanceAccess).toHaveBeenCalledWith({ path: '/home' })
    expect(replace).toHaveBeenCalledWith('/maintenance')
    wrapper.unmount()
  })

  it('leaves the page alone when access is still allowed', async () => {
    checkMaintenanceAccess.mockResolvedValue(true)
    const wrapper = mount(App)

    await vi.advanceTimersByTimeAsync(30000)

    expect(replace).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('stops polling after unmount', async () => {
    checkMaintenanceAccess.mockResolvedValue(true)
    mount(App).unmount()

    await vi.advanceTimersByTimeAsync(60000)

    expect(checkMaintenanceAccess).not.toHaveBeenCalled()
  })
})
