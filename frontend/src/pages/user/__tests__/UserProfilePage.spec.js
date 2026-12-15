// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  routeParams: { id: '8' },
  routerPush: vi.fn(),
  routerReplace: vi.fn(),
  fetchUserProfile: vi.fn(),
  fetchUserOverview: vi.fn(),
  fetchUserSolvedPuzzles: vi.fn(),
  fetchUserContests: vi.fn(),
  fetchUserPosts: vi.fn(),
  followUser: vi.fn(),
  unfollowUser: vi.fn(),
  fetchUserBell: vi.fn(),
  setUserBell: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: mocks.routeParams, query: {} }),
  useRouter: () => ({ push: mocks.routerPush, replace: mocks.routerReplace }),
}))

vi.mock('../../../features/user/userApi', () => ({
  fetchUserProfile: mocks.fetchUserProfile,
  fetchUserOverview: mocks.fetchUserOverview,
  fetchUserSolvedPuzzles: mocks.fetchUserSolvedPuzzles,
  fetchUserContests: mocks.fetchUserContests,
  fetchUserPosts: mocks.fetchUserPosts,
  followUser: mocks.followUser,
  unfollowUser: mocks.unfollowUser,
}))

vi.mock('../../../features/notification/notificationApi', () => ({
  fetchUserBell: mocks.fetchUserBell,
  setUserBell: mocks.setUserBell,
}))

import UserProfilePage from '../UserProfilePage.vue'
import ExpandableText from '../../../components/common/ExpandableText.vue'
import { useAuthStore } from '../../../stores/authStore'

// Kiểm thử trang hồ sơ người dùng UserProfilePage: tải profile, overview, follow và chuyển tab.
describe('UserProfilePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    globalThis.IntersectionObserver = class {
      observe() {}
      disconnect() {}
      unobserve() {}
    }
    mocks.routeParams = { id: '8' }
    setActivePinia(createPinia())
    const auth = useAuthStore()
    auth.status = 'authenticated'
    auth.profile = { id: 2, name: 'Linh' }

    mocks.fetchUserProfile.mockResolvedValue({
      id: 8,
      name: 'TargetDev',
      bio: 'Loves DP',
      followingCount: 3,
      followersCount: 10,
      following: false,
    })
    mocks.fetchUserOverview.mockResolvedValue({
      stats: {
        solvedPuzzles: 12,
        solvedBreakdown: '5 Easy · 5 Medium · 2 Hard',
        contestsEntered: 2,
        acceptedRuns: 15,
        totalRuns: 20,
        acceptanceRate: '75.0%',
        streakDays: 3,
        longestStreakDays: 7,
      },
      availableYears: [2026],
      heatmap: [],
      recentPuzzles: [],
      languages: [],
      difficulties: [],
      mostSolvedTags: [{ label: 'dp', count: 5 }],
      achievements: [],
    })
    mocks.fetchUserBell.mockResolvedValue({ subscribed: false })
    mocks.fetchUserSolvedPuzzles.mockResolvedValue({ puzzles: [{ id: 1, title: 'Two Sum' }], totalCount: 1, hasMore: false })
    mocks.followUser.mockResolvedValue({ following: true, followingCount: 3, followersCount: 11 })
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav />' },
      Avatar: { template: '<span />' },
      CalendarHeatmap: { template: '<div />' },
      ContestCatalog: { template: '<div />' },
      PuzzleCatalog: { props: ['items'], template: '<div class="user-puzzles-stub">{{ items.length }}</div>' },
      PostList: { template: '<div />' },
      SubscribeBellButton: { template: '<button />' },
      EditProfileModal: { template: '<div />' },
      ProfileAchievementsCarousel: { template: '<div />' },
      ProfileBreakdownChart: { template: '<div />' },
      TagList: { props: ['tags'], template: '<div class="tag-list-stub">{{ tags.length }}</div>' },
    },
  }

  it('hiển thị thông tin hồ sơ, thống kê overview, thao tác follow và chuyển tab Solved Puzzles', async () => {
    const wrapper = mount(UserProfilePage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.text()).toContain('TargetDev')
    expect(wrapper.text()).toContain('75.0%')
    const bioExpandable = wrapper.findComponent(ExpandableText)
    expect(bioExpandable.exists()).toBe(true)
    expect(bioExpandable.props('text')).toBe('Loves DP')
    expect(bioExpandable.text()).toContain('Loves DP')

    const followBtn = wrapper.findAll('button').find((b) => b.text().trim() === 'Follow')
    expect(followBtn).toBeTruthy()
    await followBtn.trigger('click')
    await flushPromises()
    expect(mocks.followUser).toHaveBeenCalledWith(8)

    const puzzlesTab = wrapper.findAll('button').find((b) => b.text().includes('Solved Puzzles'))
    await puzzlesTab.trigger('click')
    await flushPromises()
    expect(mocks.fetchUserSolvedPuzzles).toHaveBeenCalled()
  })
})
