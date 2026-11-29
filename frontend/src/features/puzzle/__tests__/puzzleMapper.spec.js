import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiMocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
}))

vi.mock('../../../config/apiClient', () => ({
  apiClient: apiMocks,
}))

import { toPuzzleCard } from '../puzzleMapper'
import { createPuzzle, fetchPuzzle, fetchPuzzles, fetchTags, invalidateTags } from '../puzzleApi'

describe('puzzleMapper & puzzleApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateTags()
    apiMocks.get.mockResolvedValue({ data: [] })
    apiMocks.post.mockResolvedValue({ data: {} })
  })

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
