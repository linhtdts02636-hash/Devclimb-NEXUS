import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiMocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  apiClient: apiMocks,
}))

import { toPuzzleCard } from '../puzzleMapper'
import { createPuzzle, fetchPuzzle, fetchPuzzles, fetchTags, invalidateTags } from '../puzzleApi'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('puzzleMapper & puzzleApi', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateTags()
    apiMocks.get.mockResolvedValue({ data: [] })
    apiMocks.post.mockResolvedValue({ data: {} })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chuyển đổi PuzzleDTO sang model hiển thị card với fallback cộng đồng', () => {
    const card = toPuzzleCard({
      id: 7,
      title: 'Two Sum',
      content: 'Find pair',
      difficulty: 'HARD',
      languages: [{ languageName: 'Python' }, { languageName: 'Java' }],
      tags: ['array'],
      authorName: 'Alice',
      createdAt: '2026-11-20T00:00:00Z',
      communityId: 3,
      communityName: 'algo',
      communityImageUrl: 'https://cdn.example.com/c.png',
    })

    expect(card.index).toBe('#7')
    expect(card.difficulty).toBe('Hard')
    expect(card.languages).toEqual(['Python', 'Java'])
    expect(card.community.name).toBe('algo')

    const fallback = toPuzzleCard({ communityId: 9 })
    expect(fallback.title).toBe('Untitled puzzle')
    expect(fallback.difficulty).toBe('Medium')
    expect(fallback.community.name).toBe('Community #9')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('gọi API tìm kiếm, chi tiết, tạo puzzle và cache danh sách tag', async () => {
    await fetchPuzzles({ q: 'two', difficulty: 'EASY', page: 1, size: 30 })
    expect(apiMocks.get).toHaveBeenCalledWith('/puzzles', {
      params: { page: 1, size: 30, q: 'two', difficulty: 'EASY' },
    })

    await fetchPuzzle(7)
    expect(apiMocks.get).toHaveBeenCalledWith('/puzzles/7')

    await createPuzzle({ title: 'Test' })
    expect(apiMocks.post).toHaveBeenCalledWith('/puzzles', { title: 'Test' })

    apiMocks.get.mockResolvedValueOnce({ data: [{ name: 'dp' }] })
    expect(await fetchTags()).toEqual([{ name: 'dp' }])
    expect(await fetchTags()).toEqual([{ name: 'dp' }])
    expect(apiMocks.get).toHaveBeenCalledTimes(3)
  })
})
