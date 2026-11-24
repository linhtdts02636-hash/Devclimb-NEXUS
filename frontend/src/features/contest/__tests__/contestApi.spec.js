import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchContests } from '../contestApi'
import { apiClient } from '../../../config/apiClient'

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
    patch: vi.fn(),
  },
}))

describe('contestApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('fetchContests requests paginated global contests when communityId is omitted', async () => {
    const page = { contests: [], hasMore: false }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await fetchContests({ page: 1, size: 6 })

    expect(apiClient.get).toHaveBeenCalledWith('/contests', { params: { page: 1, size: 6 } })
    expect(result).toEqual(page)
  })

  it('fetchContests includes communityId when provided', async () => {
    const page = { contests: [{ id: 3 }], hasMore: true }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await fetchContests({ communityId: 10, page: 0, size: 6 })

    expect(apiClient.get).toHaveBeenCalledWith('/contests', { params: { communityId: 10, page: 0, size: 6 } })
    expect(result).toEqual(page)
  })
})
