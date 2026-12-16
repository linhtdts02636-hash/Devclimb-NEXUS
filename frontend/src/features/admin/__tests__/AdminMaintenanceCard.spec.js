// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import AdminMaintenanceCard from '../components/AdminMaintenanceCard.vue'
import { maintenanceApi } from '../maintenanceApi'

vi.mock('../maintenanceApi', () => ({
  maintenanceApi: { get: vi.fn(), set: vi.fn() },
}))

vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({
    code: error?.response?.data?.code,
    message: error?.response?.data?.message || 'Something went wrong. Try again in a moment.',
  }),
}))

// jsdom không có dialog.showModal nên thay BaseModal bằng khung đơn giản chỉ hiện nội dung khi open.
const BaseModalStub = {
  props: ['open', 'title'],
  template: '<div v-if="open" class="modal-stub"><slot /><slot name="footer" /></div>',
}

async function mountCard() {
  const wrapper = mount(AdminMaintenanceCard, { global: { stubs: { BaseModal: BaseModalStub } } })
  await flushPromises()
  return wrapper
}

describe('AdminMaintenanceCard', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('shows the current state loaded from the API', async () => {
    maintenanceApi.get.mockResolvedValue(true)

    const wrapper = await mountCard()

    expect(wrapper.find('[role="switch"]').attributes('aria-checked')).toBe('true')
    expect(wrapper.text()).toContain('Only admins can use DevClimb')
    wrapper.unmount()
  })

  it('asks for confirmation before turning maintenance on', async () => {
    maintenanceApi.get.mockResolvedValue(false)
    maintenanceApi.set.mockResolvedValue(true)
    const wrapper = await mountCard()

    await wrapper.find('[role="switch"]').trigger('click')
    expect(maintenanceApi.set).not.toHaveBeenCalled()
    expect(wrapper.find('.modal-stub').text()).toContain('Regular users will not be able to use the site')

    await wrapper.findAll('.modal-stub button').find((button) => button.text() === 'Turn on').trigger('click')
    await flushPromises()

    expect(maintenanceApi.set).toHaveBeenCalledWith(true)
    expect(wrapper.find('[role="switch"]').attributes('aria-checked')).toBe('true')
    wrapper.unmount()
  })

  it('turns maintenance off right away without confirmation', async () => {
    maintenanceApi.get.mockResolvedValue(true)
    maintenanceApi.set.mockResolvedValue(false)
    const wrapper = await mountCard()

    await wrapper.find('[role="switch"]').trigger('click')
    await flushPromises()

    expect(maintenanceApi.set).toHaveBeenCalledWith(false)
    expect(wrapper.find('[role="switch"]').attributes('aria-checked')).toBe('false')
    wrapper.unmount()
  })

  it('shows an error when saving fails and keeps the old state', async () => {
    maintenanceApi.get.mockResolvedValue(true)
    maintenanceApi.set.mockRejectedValue({ response: { data: { code: 'ADMIN_REQUIRED', message: 'Only platform administrators can do that.' } } })
    const wrapper = await mountCard()

    await wrapper.find('[role="switch"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('.error').text()).toBe('Only platform administrators can do that.')
    expect(wrapper.find('[role="switch"]').attributes('aria-checked')).toBe('true')
    wrapper.unmount()
  })
})
