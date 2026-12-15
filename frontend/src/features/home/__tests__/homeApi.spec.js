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

import { fetchHomeFeed, fetchHomeSidebar, searchPosts } from '../homeApi'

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

  it('searchPosts gửi GET /posts/search với tag lặp lại và con trỏ', async () => {
    mocks.get.mockResolvedValue({ data: { posts: [], nextCursor: 4 } })

    const data = await searchPosts({ text: 'graph', tags: ['java', 'dp'], before: 90, limit: 10 })

    const [url, config] = mocks.get.mock.calls[0]
    expect(url).toBe('/posts/search')
    expect(config.params.toString()).toBe('q=graph&tag=java&tag=dp&before=90&limit=10')
    expect(data).toEqual({ posts: [], nextCursor: 4 })
  })

  it('searchPosts giữ nguyên nhóm hoặc a||b trong một tham số tag đã mã hóa', async () => {
    mocks.get.mockResolvedValue({ data: { posts: [], nextCursor: null } })

    await searchPosts({ tags: ['java||python', 'array'] })

    expect(mocks.get.mock.calls[0][1].params.toString()).toBe('tag=java%7C%7Cpython&tag=array&limit=20')
  })

  it('searchPosts bỏ q và before khi không có, giữ limit mặc định 20', async () => {
    mocks.get.mockResolvedValue({ data: { posts: [], nextCursor: null } })

    await searchPosts({ tags: ['java'] })

    expect(mocks.get.mock.calls[0][1].params.toString()).toBe('tag=java&limit=20')
  })
})
