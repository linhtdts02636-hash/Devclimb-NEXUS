import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  patch: vi.fn(),
  delete: vi.fn(),
}))

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: mocks.get,
    post: mocks.post,
    patch: mocks.patch,
    delete: mocks.delete,
  },
}))

import {
  deactivateMyAccount,
  fetchMyWarnings,
  fetchUserContests,
  fetchUserOverview,
  fetchUserPosts,
  fetchUserProfile,
  fetchUserSolvedPuzzles,
  followUser,
  searchUsers,
  unfollowUser,
  updateMyEmail,
  updateMyProfile,
} from '../userApi'

// Kiểm thử đầy đủ các hàm gọi API hồ sơ và theo dõi người dùng (LI-UI-05).
describe('userApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.get.mockResolvedValue({ data: {} })
    mocks.post.mockResolvedValue({ data: {} })
    mocks.patch.mockResolvedValue({ data: {} })
    mocks.delete.mockResolvedValue({ data: {} })
  })

  it('gọi đúng đường dẫn và tham số cho search, profile, overview, puzzles, contests, posts', async () => {
    await searchUsers('linh', 5)
    expect(mocks.get).toHaveBeenCalledWith('/users', { params: { q: 'linh', size: 5 } })

    await fetchUserProfile(4)
    expect(mocks.get).toHaveBeenCalledWith('/users/4')

    await fetchUserOverview(4, 2026)
    expect(mocks.get).toHaveBeenCalledWith('/users/4/overview', { params: { year: 2026 } })

    await fetchUserSolvedPuzzles(4, { q: 'dp', difficulty: 'HARD', page: 1, size: 10 })
    expect(mocks.get).toHaveBeenCalledWith('/users/4/puzzles', {
      params: { q: 'dp', difficulty: 'HARD', page: 1, size: 10 },
    })

    await fetchUserContests(4, { q: 'round', page: 0, size: 30 })
    expect(mocks.get).toHaveBeenCalledWith('/users/4/contests', {
      params: { q: 'round', page: 0, size: 30 },
    })

    await fetchUserPosts(4, 99)
    expect(mocks.get).toHaveBeenCalledWith('/users/4/posts', { params: { before: 99 } })
  })

  it('gọi đúng đường dẫn cho updateMyProfile, followUser và unfollowUser', async () => {
    await updateMyProfile({ name: 'Linh', bio: 'hi' })
    expect(mocks.patch).toHaveBeenCalledWith('/users/me', { name: 'Linh', bio: 'hi' })

    await followUser(8)
    expect(mocks.post).toHaveBeenCalledWith('/users/8/follow')

    await unfollowUser(8)
    expect(mocks.delete).toHaveBeenCalledWith('/users/8/follow')

    await fetchMyWarnings()
    expect(mocks.get).toHaveBeenCalledWith('/users/me/warnings')

    await updateMyEmail('new@example.com')
    expect(mocks.patch).toHaveBeenCalledWith('/users/me/email', { email: 'new@example.com' })

    await deactivateMyAccount()
    expect(mocks.post).toHaveBeenCalledWith('/users/me/deactivate')
  })
})
