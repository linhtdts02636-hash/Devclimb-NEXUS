// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import AnnouncementDetailModal from '../components/AnnouncementDetailModal.vue'

// Stub BaseModal để tránh <dialog> (jsdom không hỗ trợ showModal) nhưng vẫn render footer.
vi.mock('../../../components/common/BaseModal.vue', () => ({
  default: {
    props: ['open', 'title', 'size', 'closeDisabled'],
    emits: ['update:open', 'close'],
    template: `
      <div v-if="open" class="modal-stub">
        <slot />
        <footer class="modal-footer"><slot name="footer" /></footer>
      </div>
    `,
  },
}))

const ANNOUNCEMENT = {
  id: 9,
  title: 'Launch night',
  content: 'Scoring is live.\n\nFull details here.',
  type: 'RELEASE',
  pinned: false,
  createdAt: '2026-12-10T10:00:00Z',
  updatedAt: null,
  author: { userId: 1, name: 'Admin', imageUrl: null },
}

function mountModal(overrides = {}, props = {}) {
  return mount(AnnouncementDetailModal, {
    props: {
      open: true,
      announcement: { ...ANNOUNCEMENT, ...overrides },
      ...props,
    },
  })
}

function buttonByText(wrapper, text) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('AnnouncementDetailModal', () => {
  it('shows the full announcement and only the creation date when never edited', () => {
    const wrapper = mountModal()

    expect(wrapper.text()).toContain('Launch night')
    expect(wrapper.text()).toContain('Scoring is live.')
    expect(wrapper.text()).toContain('Admin')
    expect(wrapper.text()).toContain('Created')
    expect(wrapper.text()).not.toContain('Updated')
  })

  it('shows the updated date after an edit', () => {
    const wrapper = mountModal({ updatedAt: '2026-12-11T10:00:00Z' })

    expect(wrapper.text()).toContain('Updated')
  })

  it('shows a draft badge only to admins', () => {
    const normalUser = mountModal({ published: false }, { admin: false })
    expect(normalUser.text()).not.toContain('Draft')

    const admin = mountModal({ published: false }, { admin: true })
    expect(admin.text()).toContain('Draft')
  })

  it('never offers edit or pin actions to normal users', () => {
    const wrapper = mountModal({}, { admin: false })

    expect(buttonByText(wrapper, 'Edit')).toBeUndefined()
    expect(buttonByText(wrapper, 'Pin')).toBeUndefined()
    expect(buttonByText(wrapper, 'Unpin')).toBeUndefined()
    expect(buttonByText(wrapper, 'Close')).toBeDefined()
  })

  it('emits close and edit for admins', async () => {
    const wrapper = mountModal({}, { admin: true })

    await buttonByText(wrapper, 'Edit').trigger('click')
    await buttonByText(wrapper, 'Close').trigger('click')

    expect(wrapper.emitted('edit')[0][0].id).toBe(9)
    expect(wrapper.emitted('close')).toHaveLength(1)
  })

  it('pins and unpins from the footer', async () => {
    const pinWrapper = mountModal({}, { admin: true, canPin: true })
    await buttonByText(pinWrapper, 'Pin').trigger('click')
    expect(pinWrapper.emitted('pin')[0][0].id).toBe(9)

    const unpinWrapper = mountModal({ pinned: true }, { admin: true })
    await buttonByText(unpinWrapper, 'Unpin').trigger('click')
    expect(unpinWrapper.emitted('unpin')[0][0].id).toBe(9)
  })

  it('disables pin when five announcements are already pinned', () => {
    const wrapper = mountModal({}, { admin: true, canPin: false })
    const pinButton = buttonByText(wrapper, 'Pin')

    expect(pinButton.attributes('disabled')).toBeDefined()
  })

  it('renders the API error instead of content', () => {
    const wrapper = mountModal({}, { error: 'Unable to load this announcement.' })

    expect(wrapper.text()).toContain('Unable to load this announcement.')
    expect(wrapper.text()).not.toContain('Scoring is live.')
  })
})
