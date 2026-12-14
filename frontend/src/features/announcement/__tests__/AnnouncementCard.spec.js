// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import AnnouncementCard from '../components/AnnouncementCard.vue'

const BASE_ANNOUNCEMENT = {
  id: 9,
  title: 'Launch night',
  summary: 'Scoring is live for every arena.',
  type: 'RELEASE',
  pinned: false,
  createdAt: '2026-12-10T10:00:00Z',
  updatedAt: null,
  author: { userId: 1, name: 'Admin', imageUrl: null },
}

function mountCard(overrides = {}, props = {}) {
  return mount(AnnouncementCard, {
    props: {
      announcement: { ...BASE_ANNOUNCEMENT, ...overrides },
      ...props,
    },
  })
}

describe('AnnouncementCard', () => {
  it('shows type, title, summary, author and creation date', () => {
    const wrapper = mountCard()

    expect(wrapper.find('.type-badge').text()).toBe('Release')
    expect(wrapper.text()).toContain('Launch night')
    expect(wrapper.text()).toContain('Scoring is live for every arena.')
    expect(wrapper.text()).toContain('Admin')
    expect(wrapper.text()).toContain('Created')
    expect(wrapper.text()).not.toContain('Updated')
    expect(wrapper.text()).not.toContain('Pinned')
  })

  it('shows the updated date only after an edit', () => {
    const wrapper = mountCard({ updatedAt: '2026-12-11T10:00:00Z' })

    expect(wrapper.text()).toContain('Updated')
  })

  it('shows a draft badge only to admins', () => {
    const normalUser = mountCard({ published: false }, { admin: false })
    expect(normalUser.text()).not.toContain('Draft')

    const admin = mountCard({ published: false }, { admin: true })
    expect(admin.text()).toContain('Draft')
  })

  it('shows the pinned badge and still opens the detail', async () => {
    const wrapper = mountCard({ pinned: true })

    expect(wrapper.text()).toContain('Pinned')
    await wrapper.find('.announcement-card').trigger('click')
    expect(wrapper.emitted('open')[0]).toEqual([{ ...BASE_ANNOUNCEMENT, pinned: true }])
  })

  it('opens the detail with the keyboard', async () => {
    const wrapper = mountCard()

    await wrapper.find('.announcement-card').trigger('keydown', { key: 'Enter' })
    expect(wrapper.emitted('open')).toHaveLength(1)
  })

  it('hides admin controls for normal users', () => {
    const wrapper = mountCard({}, { admin: false })

    expect(wrapper.find('[aria-label="Edit announcement"]').exists()).toBe(false)
    expect(wrapper.find('[aria-label="Delete announcement"]').exists()).toBe(false)
    expect(wrapper.find('[aria-label="Pin announcement"]').exists()).toBe(false)
  })

  it('emits edit and pin from admin controls without opening the card', async () => {
    const wrapper = mountCard({}, { admin: true, canPin: true })

    await wrapper.find('[aria-label="Edit announcement"]').trigger('click')
    await wrapper.find('[aria-label="Pin announcement"]').trigger('click')

    expect(wrapper.emitted('edit')).toHaveLength(1)
    expect(wrapper.emitted('pin')).toHaveLength(1)
    expect(wrapper.emitted('open')).toBeUndefined()
  })

  it('emits delete from the admin control without opening the card', async () => {
    const wrapper = mountCard({}, { admin: true })

    await wrapper.find('[aria-label="Delete announcement"]').trigger('click')

    expect(wrapper.emitted('delete')[0]).toEqual([BASE_ANNOUNCEMENT])
    expect(wrapper.emitted('open')).toBeUndefined()
  })

  it('emits unpin for an already pinned announcement', async () => {
    const wrapper = mountCard({ pinned: true }, { admin: true })

    await wrapper.find('[aria-label="Unpin announcement"]').trigger('click')
    expect(wrapper.emitted('unpin')).toHaveLength(1)
  })

  it('disables pin when five announcements are already pinned', async () => {
    const wrapper = mountCard({}, { admin: true, canPin: false })
    const pinButton = wrapper.find('[aria-label="Unpin an announcement first (5/5 pinned)"]')

    expect(pinButton.attributes('disabled')).toBeDefined()
    await pinButton.trigger('click')
    expect(wrapper.emitted('pin')).toBeUndefined()
  })
})
