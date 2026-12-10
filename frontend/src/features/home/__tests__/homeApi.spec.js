import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  post: vi.fn(),
  get: vi.fn(),
}))

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    post: mocks.post,
    get: mocks.get,
  },
}))

import { fetchHomeFeed, fetchHomeSidebar } from '../homeApi'

// Kiểm thử hợp đồng gọi API trang Home (LI-UI-03).
describe('homeApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('fetchHomeFeed gửi POST /home/feed với tham số mặc định và tùy chỉnh', async () => {
    mocks.post.mockResolvedValue({ data: { seed: 's1', posts: [] } })

    const data = await fetchHomeFeed({ seed: 's1', seenPostIds: [1], batchSize: 50, debug: true })

    expect(mocks.post).toHaveBeenCalledWith('/home/feed', {
      seed: 's1',
      seenPostIds: [1],
      seenPuzzleIds: [],
      seenUserIds: [],
      seenCommunityIds: [],
      batchSize: 50,
      debug: true,
    })
    expect(data).toEqual({ seed: 's1', posts: [] })
  })

  it('fetchHomeSidebar gửi GET /home/sidebar', async () => {
    mocks.get.mockResolvedValue({ data: { upcomingContests: [] } })

    const data = await fetchHomeSidebar()

    expect(mocks.get).toHaveBeenCalledWith('/home/sidebar')
    expect(data).toEqual({ upcomingContests: [] })
  })
})
