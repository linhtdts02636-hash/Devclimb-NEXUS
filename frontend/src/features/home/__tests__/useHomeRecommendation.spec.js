import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  fetchHomeFeed: vi.fn(),
  followUser: vi.fn(),
  unfollowUser: vi.fn(),
  joinCommunity: vi.fn(),
  leaveCommunity: vi.fn(),
}))

vi.mock('../homeApi', () => ({
  fetchHomeFeed: mocks.fetchHomeFeed,
}))

vi.mock('../../user/userApi', () => ({
  followUser: mocks.followUser,
  unfollowUser: mocks.unfollowUser,
}))

vi.mock('../../community/communityApi', () => ({
  joinCommunity: mocks.joinCommunity,
  leaveCommunity: mocks.leaveCommunity,
}))

import { useHomeRecommendation } from '../useHomeRecommendation'

// Kiểm thử composable useHomeRecommendation: batch tăng dần, chống trùng, xả carousel và thao tác lạc quan (LI-UI-03).
describe('useHomeRecommendation', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('tải theo lịch batch 25 -> 25 -> 50, chèn carousel mỗi 10 mục và xả khi hết bài/puzzle', async () => {
    const makePosts = (start, count) =>
      Array.from({ length: count }, (_, idx) => ({
        post: { id: start + idx, title: `P${start + idx}` },
      }))

    // Batch 1 (size 25): trả 10 bài + 3 community -> đủ mốc 10 để chèn 1 community-carousel.
    mocks.fetchHomeFeed.mockResolvedValueOnce({
      seed: 'seed-fixed',
      posts: makePosts(1, 10),
      puzzles: [],
      users: [{ id: 201, name: 'u1' }, { id: 202, name: 'u2' }, { id: 203, name: 'u3' }],
      communities: [
        { id: 301, name: 'c1', joined: false },
        { id: 302, name: 'c2', joined: true },
        { id: 303, name: 'c3', joined: false },
      ],
      exhausted: false,
      trace: {
        seed: 'seed-fixed',
        types: { post: { candidateCount: 10, weightTotal: 150, ranked: [{ id: 1, rank: 1, score: 0.9, features: [] }] } },
      },
    })

    const state = useHomeRecommendation({ debug: true })
    await state.loadInitial()

    expect(mocks.fetchHomeFeed).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({ batchSize: 25, debug: true }),
    )
    expect(state.seed.value).toBe('seed-fixed')
    expect(state.getTraceFor('post', 1)?.rank).toBe(1)
    expect(state.joinedCommunities.value.c2).toBe(true)
    expect(state.feedStream.value.some((b) => b.kind === 'community-carousel')).toBe(true)

    // Batch 2 (size 25): hết bài & puzzle (mixedBatch rỗng) nhưng vẫn còn user -> phải xả user-carousel ngay.
    mocks.fetchHomeFeed.mockResolvedValueOnce({
      seed: 'seed-fixed',
      posts: makePosts(1, 1), // Trùng ID 1 phải bị lọc bỏ bởi appendUnique.
      puzzles: [],
      users: [{ id: 204, name: 'u4' }],
      communities: [],
      exhausted: true,
    })

    await state.loadMore()

    expect(mocks.fetchHomeFeed).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({ batchSize: 25, seenPostIds: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] }),
    )
    expect(state.feedStream.value.some((b) => b.kind === 'user-carousel')).toBe(true)
    expect(state.hasMore.value).toBe(false)
  })

  it('cập nhật lạc quan Follow/Join và hoàn tác khi API lỗi', async () => {
    mocks.fetchHomeFeed.mockResolvedValueOnce({
      seed: 's',
      posts: [],
      puzzles: [],
      users: [{ id: 10, name: 'u10' }],
      communities: [{ id: 20, name: 'c20', joined: false }],
      exhausted: true,
    })
    mocks.followUser.mockRejectedValueOnce(new Error('network'))
    mocks.joinCommunity.mockResolvedValueOnce({})

    const state = useHomeRecommendation()
    await state.loadInitial()

    await state.toggleFollowUser({ id: 10 })
    // Thất bại -> trạng thái phải hoàn tác về false và ghi thông báo lỗi.
    expect(state.followedUserIds.value[10]).toBe(false)
    expect(state.error.value).toBeTruthy()

    await state.toggleJoinCommunity({ name: 'c20' })
    expect(state.joinedCommunities.value.c20).toBe(true)
    expect(mocks.joinCommunity).toHaveBeenCalledWith('c20')
  })
})
