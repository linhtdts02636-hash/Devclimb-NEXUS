// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { defineComponent, nextTick } from 'vue'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import AnnouncementPage from '../AnnouncementPage.vue'

const mocks = vi.hoisted(() => ({
  fetchAnnouncements: vi.fn(),
  fetchAnnouncement: vi.fn(),
  fetchRibbonAnnouncements: vi.fn(),
  createAnnouncement: vi.fn(),
  updateAnnouncement: vi.fn(),
  deleteAnnouncement: vi.fn(),
  pinAnnouncement: vi.fn(),
  unpinAnnouncement: vi.fn(),
  auth: {
    status: 'authenticated',
    profile: { admin: false },
    initialize: vi.fn(),
  },
}))

vi.mock('../../../features/announcement/announcementApi', () => ({
  fetchAnnouncements: mocks.fetchAnnouncements,
  fetchAnnouncement: mocks.fetchAnnouncement,
  fetchRibbonAnnouncements: mocks.fetchRibbonAnnouncements,
  createAnnouncement: mocks.createAnnouncement,
  updateAnnouncement: mocks.updateAnnouncement,
  deleteAnnouncement: mocks.deleteAnnouncement,
  pinAnnouncement: mocks.pinAnnouncement,
  unpinAnnouncement: mocks.unpinAnnouncement,
}))

vi.mock('../../../stores/authStore', () => ({
  useAuthStore: () => mocks.auth,
}))

vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({
    message: error?.message || 'Something went wrong. Try again in a moment.',
  }),
}))

const DetailStub = defineComponent({
  name: 'AnnouncementDetailModal',
  props: ['open', 'announcement', 'admin', 'canPin', 'loading', 'error'],
  emits: ['close', 'edit', 'pin', 'unpin'],
  template: '<div class="detail-stub">{{ announcement?.title }}</div>',
})

const FormStub = defineComponent({
  name: 'AnnouncementFormModal',
  props: ['open', 'announcement', 'saving', 'error'],
  emits: ['close', 'submit'],
  template: '<div class="form-stub" />',
})

const DeleteStub = defineComponent({
  name: 'AnnouncementDeleteConfirm',
  props: ['open', 'announcement', 'deleting', 'error'],
  emits: ['close', 'confirm'],
  template: '<div class="delete-stub">{{ announcement?.title }}</div>',
})

const SUMMARY = {
  id: 9,
  title: 'Launch night',
  summary: 'Scoring is live for every arena.',
  type: 'RELEASE',
  pinned: false,
  createdAt: '2026-12-10T10:00:00Z',
  updatedAt: null,
  author: { userId: 1, name: 'Admin', imageUrl: null },
}

const FULL = {
  ...SUMMARY,
  content: 'Scoring is live.\n\nFull details here.',
}

function pageData(overrides = {}) {
  return {
    items: [SUMMARY],
    page: 0,
    size: 20,
    total: 1,
    hasMore: false,
    pinnedCount: 0,
    ...overrides,
  }
}

async function mountPage(path = '/announcements') {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: { template: '<div />' } },
      { path: '/announcements', name: 'announcements', component: { template: '<div />' } },
    ],
  })
  await router.push(path)
  await router.isReady()

  const wrapper = mount(AnnouncementPage, {
    global: {
      plugins: [createPinia(), router],
      stubs: {
        UserNavbar: true,
        GuestNavbar: true,
        SiteFooter: true,
        AnnouncementDetailModal: DetailStub,
        AnnouncementFormModal: FormStub,
        AnnouncementDeleteConfirm: DeleteStub,
      },
    },
  })
  await flushPromises()
  return { wrapper, router }
}

function buttonByText(wrapper, text) {
  return wrapper.findAll('button').find((button) => button.text().includes(text))
}

describe('AnnouncementPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.auth.status = 'authenticated'
    mocks.auth.profile = { admin: false }
    mocks.fetchAnnouncements.mockResolvedValue(pageData())
    mocks.fetchAnnouncement.mockResolvedValue(FULL)
    mocks.fetchRibbonAnnouncements.mockResolvedValue([])
    mocks.createAnnouncement.mockResolvedValue(FULL)
    mocks.updateAnnouncement.mockResolvedValue(FULL)
    mocks.deleteAnnouncement.mockResolvedValue({ nextAnnouncementId: null })
    mocks.pinAnnouncement.mockResolvedValue({ ...FULL, pinned: true })
    mocks.unpinAnnouncement.mockResolvedValue({ ...FULL, pinned: false })
  })

  it('opens the matching announcement popup from the ribbon query', async () => {
    const { wrapper } = await mountPage('/announcements?announcement=9')

    expect(mocks.fetchAnnouncement).toHaveBeenCalledWith(9, { includeDrafts: false })
    const detail = wrapper.findComponent(DetailStub)
    expect(detail.props('open')).toBe(true)
    expect(detail.props('announcement').content).toBe(FULL.content)
  })

  it('opens the popup with full content when a card is clicked', async () => {
    const { wrapper } = await mountPage()

    await wrapper.find('.announcement-card').trigger('click')
    await flushPromises()

    expect(mocks.fetchAnnouncement).toHaveBeenCalledWith(9, { includeDrafts: false })
    expect(wrapper.findComponent(DetailStub).props('announcement').content).toBe(FULL.content)
  })

  it('removes the announcement query when the popup closes', async () => {
    const { wrapper, router } = await mountPage('/announcements?announcement=9')

    wrapper.findComponent(DetailStub).vm.$emit('close')
    await flushPromises()
    await nextTick()

    expect(router.currentRoute.value.query.announcement).toBeUndefined()
    expect(wrapper.findComponent(DetailStub).props('open')).toBe(false)
  })

  it('hides admin actions from normal users', async () => {
    const { wrapper } = await mountPage()

    expect(buttonByText(wrapper, 'Create announcement')).toBeUndefined()
    expect(wrapper.find('.admin-badge').exists()).toBe(false)
  })

  it('lets an admin create an announcement and reloads the list', async () => {
    mocks.auth.profile = { admin: true }
    const { wrapper } = await mountPage()

    // Admin tải danh sách qua endpoint quản lý để thấy cả bản nháp.
    expect(mocks.fetchAnnouncements).toHaveBeenNthCalledWith(1, {
      page: 0,
      size: 20,
      includeDrafts: true,
    })

    await buttonByText(wrapper, 'Create announcement').trigger('click')
    const form = wrapper.findComponent(FormStub)
    expect(form.props('open')).toBe(true)

    form.vm.$emit('submit', { title: 'New release', content: 'Details', type: 'RELEASE' })
    await flushPromises()

    expect(mocks.createAnnouncement).toHaveBeenCalledWith({
      title: 'New release',
      content: 'Details',
      type: 'RELEASE',
    })
    expect(mocks.fetchAnnouncements).toHaveBeenCalledTimes(2)
    expect(form.props('open')).toBe(false)
  })

  it('shows the five-pin limit to admins and disables extra pins', async () => {
    mocks.auth.profile = { admin: true }
    mocks.fetchAnnouncements.mockResolvedValue(pageData({ pinnedCount: 5 }))

    const { wrapper } = await mountPage()

    expect(wrapper.text()).toContain('5 of 5 announcements pinned.')
    expect(
      wrapper.find('[aria-label="Unpin an announcement first (5/5 pinned)"]').attributes('disabled'),
    ).toBeDefined()
  })

  it('pins an announcement from the card and refreshes the list', async () => {
    mocks.auth.profile = { admin: true }
    const { wrapper } = await mountPage()

    await wrapper.find('[aria-label="Pin announcement"]').trigger('click')
    await flushPromises()

    expect(mocks.pinAnnouncement).toHaveBeenCalledWith(9)
    expect(mocks.fetchAnnouncements).toHaveBeenCalledTimes(2)
  })

  it('asks for confirmation and deletes an announcement from the card', async () => {
    mocks.auth.profile = { admin: true }
    const { wrapper } = await mountPage()

    await wrapper.find('[aria-label="Delete announcement"]').trigger('click')
    const confirm = wrapper.findComponent(DeleteStub)
    expect(confirm.props('open')).toBe(true)
    expect(confirm.props('announcement').id).toBe(9)

    confirm.vm.$emit('confirm')
    await flushPromises()

    expect(mocks.deleteAnnouncement).toHaveBeenCalledWith(9)
    expect(mocks.fetchAnnouncements).toHaveBeenCalledTimes(2)
    expect(mocks.fetchRibbonAnnouncements).toHaveBeenCalledTimes(1)
    expect(confirm.props('open')).toBe(false)
  })

  it('cancels deletion without calling the API', async () => {
    mocks.auth.profile = { admin: true }
    const { wrapper } = await mountPage()

    await wrapper.find('[aria-label="Delete announcement"]').trigger('click')
    wrapper.findComponent(DeleteStub).vm.$emit('close')
    await flushPromises()

    expect(mocks.deleteAnnouncement).not.toHaveBeenCalled()
    expect(wrapper.findComponent(DeleteStub).props('open')).toBe(false)
  })

  it('keeps the confirmation open and shows the error when deletion fails', async () => {
    mocks.auth.profile = { admin: true }
    mocks.deleteAnnouncement.mockRejectedValue(new Error('This announcement does not exist.'))
    const { wrapper } = await mountPage()

    await wrapper.find('[aria-label="Delete announcement"]').trigger('click')
    wrapper.findComponent(DeleteStub).vm.$emit('confirm')
    await flushPromises()

    const confirm = wrapper.findComponent(DeleteStub)
    expect(confirm.props('open')).toBe(true)
    expect(confirm.props('error')).toBe('This announcement does not exist.')
    expect(mocks.fetchAnnouncements).toHaveBeenCalledTimes(1)
  })

  it('shows the empty state after deleting the last announcement', async () => {
    mocks.auth.profile = { admin: true }
    mocks.fetchAnnouncements
      .mockResolvedValueOnce(pageData())
      .mockResolvedValue(pageData({ items: [], total: 0, pinnedCount: 0 }))
    const { wrapper } = await mountPage()

    await wrapper.find('[aria-label="Delete announcement"]').trigger('click')
    wrapper.findComponent(DeleteStub).vm.$emit('confirm')
    await flushPromises()

    expect(mocks.deleteAnnouncement).toHaveBeenCalledWith(9)
    expect(wrapper.text()).toContain('No announcements yet')
    expect(wrapper.text()).not.toContain('Launch night')
  })

  it('shows an empty state when no announcements exist', async () => {
    mocks.fetchAnnouncements.mockResolvedValue(pageData({ items: [], total: 0 }))

    const { wrapper } = await mountPage()

    expect(wrapper.text()).toContain('No announcements yet')
  })

  it('shows a retry state when the list request fails', async () => {
    mocks.fetchAnnouncements.mockRejectedValue(new Error('Network down'))

    const { wrapper } = await mountPage()

    expect(wrapper.text()).toContain('Could not load announcements')
    expect(wrapper.text()).toContain('Network down')
    expect(buttonByText(wrapper, 'Retry')).toBeDefined()
  })
})
