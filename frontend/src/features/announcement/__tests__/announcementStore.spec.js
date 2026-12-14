import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

const mocks = vi.hoisted(() => ({
  fetchRibbonAnnouncements: vi.fn(),
}))

vi.mock('../announcementApi', () => ({
  fetchRibbonAnnouncements: mocks.fetchRibbonAnnouncements,
}))

import { useAnnouncementStore } from '../announcementStore'

describe('announcementStore', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('caches ribbon items between loadRibbon calls', async () => {
    mocks.fetchRibbonAnnouncements.mockResolvedValue([{ id: 1, title: 'One' }])
    const store = useAnnouncementStore()

    await store.loadRibbon()
    await store.loadRibbon()

    expect(mocks.fetchRibbonAnnouncements).toHaveBeenCalledTimes(1)
    expect(store.ribbonItems).toEqual([{ id: 1, title: 'One' }])
  })

  it('force refresh replaces the cached items', async () => {
    mocks.fetchRibbonAnnouncements
      .mockResolvedValueOnce([{ id: 1, title: 'One' }])
      .mockResolvedValueOnce([{ id: 2, title: 'Two' }])
    const store = useAnnouncementStore()

    await store.loadRibbon()
    await store.refreshRibbon()

    expect(mocks.fetchRibbonAnnouncements).toHaveBeenCalledTimes(2)
    expect(store.ribbonItems).toEqual([{ id: 2, title: 'Two' }])
  })

  it('swallows network errors and keeps the last known items', async () => {
    mocks.fetchRibbonAnnouncements.mockRejectedValue(new Error('offline'))
    const store = useAnnouncementStore()

    const items = await store.loadRibbon()

    expect(items).toEqual([])
    expect(store.ribbonItems).toEqual([])
    expect(store.isLoadingRibbon).toBe(false)
  })
})
