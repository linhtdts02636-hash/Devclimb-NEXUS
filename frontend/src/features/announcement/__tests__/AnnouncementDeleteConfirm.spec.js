// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import AnnouncementDeleteConfirm from '../components/AnnouncementDeleteConfirm.vue'

// Stub BaseModal để tránh <dialog> (jsdom không hỗ trợ showModal) nhưng vẫn render footer.
vi.mock('../../../components/common/BaseModal.vue', () => ({
  default: {
    props: ['open', 'title', 'size', 'closeDisabled'],
    emits: ['update:open', 'close'],
    template: `
      <div v-if="open" class="modal-stub">
        <h2>{{ title }}</h2>
        <slot />
        <footer class="modal-footer"><slot name="footer" /></footer>
      </div>
    `,
  },
}))

const ANNOUNCEMENT = {
  id: 9,
  title: 'Launch night',
  type: 'RELEASE',
  pinned: false,
}

function mountConfirm(props = {}) {
  return mount(AnnouncementDeleteConfirm, {
    props: {
      open: true,
      announcement: ANNOUNCEMENT,
      ...props,
    },
  })
}

function buttonByText(wrapper, text) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('AnnouncementDeleteConfirm', () => {
  it('warns that the announcement is deleted permanently', () => {
    const wrapper = mountConfirm()

    expect(wrapper.text()).toContain('Delete announcement')
    expect(wrapper.text()).toContain('Launch night')
    expect(wrapper.text()).toContain('can’t be undone')
  })

  it('emits close from Cancel', async () => {
    const wrapper = mountConfirm()

    await buttonByText(wrapper, 'Cancel').trigger('click')

    expect(wrapper.emitted('close')).toHaveLength(1)
    expect(wrapper.emitted('confirm')).toBeUndefined()
  })

  it('emits confirm from Delete', async () => {
    const wrapper = mountConfirm()

    await buttonByText(wrapper, 'Delete').trigger('click')

    expect(wrapper.emitted('confirm')).toHaveLength(1)
  })

  it('disables both actions while deleting', () => {
    const wrapper = mountConfirm({ deleting: true })

    expect(buttonByText(wrapper, 'Cancel').attributes('disabled')).toBeDefined()
    expect(buttonByText(wrapper, 'Deleting…').attributes('disabled')).toBeDefined()
  })

  it('renders the API error inside the dialog', () => {
    const wrapper = mountConfirm({ error: 'This announcement does not exist.' })

    expect(wrapper.text()).toContain('This announcement does not exist.')
  })
})
