import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPuzzlePost, getPuzzlePosts } from '../postApi'
import { apiClient } from '../../../config/apiClient'

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}))

// Kiểm tra contract giữa frontend và backend cho thảo luận puzzle:
// trang đầu không có cursor, trang sau truyền before và payload tạo bài đúng.
describe('postApi puzzle discussion endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('getPuzzlePosts omits before param on initial page', async () => {
    const page = { posts: [], nextCursor: null }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await getPuzzlePosts(42)

    expect(apiClient.get).toHaveBeenCalledWith('/puzzles/42/posts', { params: {} })
    expect(result).toEqual(page)
  })

  it('getPuzzlePosts passes before param for infinite scroll', async () => {
    const page = { posts: [{ id: 10 }], nextCursor: 10 }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await getPuzzlePosts(42, 25)

    expect(apiClient.get).toHaveBeenCalledWith('/puzzles/42/posts', { params: { before: 25 } })
    expect(result).toEqual(page)
  })

  it('createPuzzlePost posts title and content to puzzle endpoint', async () => {
    const created = { id: 99, title: 'Hint', content: 'Use two pointers' }
    apiClient.post.mockResolvedValue({ data: created })

    const result = await createPuzzlePost(42, { title: 'Hint', content: 'Use two pointers' })

    expect(apiClient.post).toHaveBeenCalledWith('/puzzles/42/posts', {
      title: 'Hint',
      content: 'Use two pointers',
    })
    expect(result).toEqual(created)
  })
})
