import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  patch: vi.fn(),
  delete: vi.fn(),
}))

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: mocks.get,
    post: mocks.post,
    put: mocks.put,
    patch: mocks.patch,
    delete: mocks.delete,
  },
}))

import {
  createAnnouncement,
  deleteAnnouncement,
  fetchAnnouncement,
  fetchAnnouncements,
  fetchRibbonAnnouncements,
  pinAnnouncement,
  unpinAnnouncement,
  updateAnnouncement,
} from '../announcementApi'

describe('announcementApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('lists announcements with page and size params', async () => {
    mocks.get.mockResolvedValue({ data: { items: [] } })

    const result = await fetchAnnouncements({ page: 2, size: 20 })

    expect(mocks.get).toHaveBeenCalledWith('/announcements', { params: { page: 2, size: 20 } })
    expect(result).toEqual({ items: [] })
  })

  it('fetches ribbon and detail endpoints', async () => {
    mocks.get.mockResolvedValue({ data: [] })

    await fetchRibbonAnnouncements()
    await fetchAnnouncement(9)

    expect(mocks.get).toHaveBeenNthCalledWith(1, '/announcements/ribbon')
    expect(mocks.get).toHaveBeenNthCalledWith(2, '/announcements/9')
  })

  it('uses the manage endpoints when drafts are requested', async () => {
    mocks.get.mockResolvedValue({ data: { items: [] } })

    await fetchAnnouncements({ page: 0, size: 20, includeDrafts: true })
    await fetchAnnouncement(9, { includeDrafts: true })

    expect(mocks.get).toHaveBeenNthCalledWith(1, '/announcements/manage', { params: { page: 0, size: 20 } })
    expect(mocks.get).toHaveBeenNthCalledWith(2, '/announcements/manage/9')
  })

  it('creates and updates announcements', async () => {
    const payload = { title: 'Launch', content: 'Details', type: 'RELEASE' }
    mocks.post.mockResolvedValue({ data: { id: 1 } })
    mocks.put.mockResolvedValue({ data: { id: 1 } })

    await createAnnouncement(payload)
    await updateAnnouncement(1, payload)

    expect(mocks.post).toHaveBeenCalledWith('/announcements', payload)
    expect(mocks.put).toHaveBeenCalledWith('/announcements/1', payload)
  })

  it('pins and unpins announcements', async () => {
    mocks.patch.mockResolvedValue({ data: { id: 1 } })

    await pinAnnouncement(1)
    await unpinAnnouncement(1)

    expect(mocks.patch).toHaveBeenNthCalledWith(1, '/announcements/1/pin')
    expect(mocks.patch).toHaveBeenNthCalledWith(2, '/announcements/1/unpin')
  })

  it('deletes an announcement and returns the older neighbour id', async () => {
    mocks.delete.mockResolvedValue({ data: { nextAnnouncementId: 5 } })

    const result = await deleteAnnouncement(1)

    expect(mocks.delete).toHaveBeenCalledWith('/announcements/1')
    expect(result).toEqual({ nextAnnouncementId: 5 })
  })
})
