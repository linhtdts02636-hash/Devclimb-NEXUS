import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPuzzlePost, getPuzzlePosts } from '../postApi'
import { apiClient } from '../../../config/apiClient'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}))

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('postApi puzzle discussion endpoints', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('getPuzzlePosts omits before param on initial page', async () => {
    const page = { posts: [], nextCursor: null }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await getPuzzlePosts(42)

    expect(apiClient.get).toHaveBeenCalledWith('/puzzles/42/posts', { params: {} })
    expect(result).toEqual(page)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('getPuzzlePosts passes before param for infinite scroll', async () => {
    const page = { posts: [{ id: 10 }], nextCursor: 10 }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await getPuzzlePosts(42, 25)

    expect(apiClient.get).toHaveBeenCalledWith('/puzzles/42/posts', { params: { before: 25 } })
    expect(result).toEqual(page)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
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
