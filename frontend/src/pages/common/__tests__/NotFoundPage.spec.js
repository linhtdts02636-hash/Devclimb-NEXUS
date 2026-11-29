// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import NotFoundPage from '../NotFoundPage.vue'

const pushMock = vi.fn()
const backMock = vi.fn()
const initializeMock = vi.fn()

vi.mock('vue-router', () => ({
  useRoute: () => ({ fullPath: '/missing/route?tab=1' }),
  useRouter: () => ({ push: pushMock, back: backMock }),
}))

vi.mock('../../../stores/authStore', () => ({
  useAuthStore: () => ({
    status: 'guest',
    initialize: initializeMock,
  }),
}))

describe('NotFoundPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('renders 404 details with requested path and copies trace', async () => {
    const writeText = vi.fn().mockResolvedValue()
    Object.assign(navigator, { clipboard: { writeText } })

    const wrapper = mount(NotFoundPage, {
      global: {
        stubs: {
          UserNavbar: true,
          GuestNavbar: true,
          SiteFooter: true,
          RouterLink: {
            template: '<a><slot /></a>',
          },
        },
      },
    })

    expect(initializeMock).toHaveBeenCalled()
    expect(wrapper.text()).toContain('404')
    expect(wrapper.text()).toContain('Page Not Found')
    expect(wrapper.text()).toContain('/missing/route?tab=1')

    await wrapper.find('.trace-copy').trigger('click')
    expect(writeText).toHaveBeenCalledWith('path: "/missing/route?tab=1"\nstatus: 404 NOT_FOUND')
  })
})
