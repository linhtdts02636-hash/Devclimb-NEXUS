// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import AnnouncementRibbon from '../components/AnnouncementRibbon.vue'

const mocks = vi.hoisted(() => ({
  fetchRibbonAnnouncements: vi.fn(),
}))

vi.mock('../announcementApi', () => ({
  fetchRibbonAnnouncements: mocks.fetchRibbonAnnouncements,
}))

// Router tối thiểu để RouterLink trong ribbon điều hướng đúng trang changelog.
async function mountRibbon() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: { template: '<div />' } },
      { path: '/announcements', name: 'announcements', component: { template: '<div />' } },
    ],
  })
  await router.push('/')
  await router.isReady()

  const pinia = createPinia()
  setActivePinia(pinia)

  const wrapper = mount(AnnouncementRibbon, {
    global: { plugins: [pinia, router] },
  })
  await flushPromises()
  return { wrapper, router }
}

const ITEMS = [
  { id: 1, title: 'First update', type: 'RELEASE', effectiveAt: '2026-12-10T10:00:00Z' },
  { id: 2, title: 'Second update', type: 'MAINTENANCE', effectiveAt: '2026-12-11T10:00:00Z' },
]

describe('AnnouncementRibbon', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('renders nothing when there is no valid announcement', async () => {
    mocks.fetchRibbonAnnouncements.mockResolvedValue([])

    const { wrapper } = await mountRibbon()

    expect(wrapper.find('.ribbon-slot').exists()).toBe(false)
    wrapper.unmount()
  })

  it('rotates announcement titles every five seconds', async () => {
    mocks.fetchRibbonAnnouncements.mockResolvedValue(ITEMS)

    const { wrapper } = await mountRibbon()
    expect(wrapper.find('.ribbon-title').text()).toBe('First update')
    expect(wrapper.find('.type-badge').text()).toBe('Release')

    await vi.advanceTimersByTimeAsync(5000)
    expect(wrapper.find('.ribbon-title').text()).toBe('Second update')

    await vi.advanceTimersByTimeAsync(5000)
    expect(wrapper.find('.ribbon-title').text()).toBe('First update')
    wrapper.unmount()
  })

  it('navigates to the announcement page with the selected id', async () => {
    mocks.fetchRibbonAnnouncements.mockResolvedValue([ITEMS[1]])

    const { wrapper, router } = await mountRibbon()
    await wrapper.find('a.ribbon').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.name).toBe('announcements')
    expect(router.currentRoute.value.query.announcement).toBe('2')
    wrapper.unmount()
  })

  it('pauses rotation while the pointer is over the ribbon', async () => {
    mocks.fetchRibbonAnnouncements.mockResolvedValue(ITEMS)

    const { wrapper } = await mountRibbon()
    await wrapper.find('.ribbon-slot').trigger('mouseenter')
    await vi.advanceTimersByTimeAsync(5000)
    expect(wrapper.find('.ribbon-title').text()).toBe('First update')

    await wrapper.find('.ribbon-slot').trigger('mouseleave')
    await vi.advanceTimersByTimeAsync(5000)
    expect(wrapper.find('.ribbon-title').text()).toBe('Second update')
    wrapper.unmount()
  })
})
