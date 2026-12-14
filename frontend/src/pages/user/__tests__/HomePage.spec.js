// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  routeQuery: {},
  fetchHomeFeed: vi.fn(),
  fetchHomeSidebar: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: mocks.routeQuery }),
}))

vi.mock('../../../features/home/homeApi', () => ({
  fetchHomeFeed: mocks.fetchHomeFeed,
  fetchHomeSidebar: mocks.fetchHomeSidebar,
}))

import HomePage from '../HomePage.vue'
import { useAuthStore } from '../../../stores/authStore'

// Kiểm thử trang HomePage thật với API đề xuất, carousel và chế độ Clear-Glass (LI-UI-01).
describe('HomePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.routeQuery = {}
    setActivePinia(createPinia())
    const authStore = useAuthStore()
    authStore.profile = { id: 2, name: 'Linh' }

    mocks.fetchHomeSidebar.mockResolvedValue({
      upcomingContests: [],
      trendingPuzzleTags: [{ label: 'dp', count: 5 }],
      trendingPostTags: [{ label: 'java', count: 4 }],
    })
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav class="user-navbar-stub" />' },
      CommunitySidebar: { template: '<nav class="community-sidebar-stub" />' },
      HomeRightRail: {
        props: ['trendingPuzzleTags', 'trendingPostTags'],
        template: '<aside class="right-rail-stub">{{ trendingPuzzleTags.length }}-{{ trendingPostTags.length }}</aside>',
      },
      PuzzleCard: { props: ['title'], template: '<article class="puzzle-card-stub">{{ title }}</article>' },
      PostCard: { props: ['post'], template: '<article class="post-stub">{{ post.title }}</article>' },
      CommunityCarousel: {
        props: ['communities'],
        template: '<section class="comm-carousel-stub">{{ communities.length }}</section>',
      },
      UserCarousel: {
        props: ['users'],
        template: '<section class="user-carousel-stub">{{ users.length }}</section>',
      },
      ClearGlassBreakdown: {
        props: ['itemType', 'itemId'],
        template: '<div class="clear-glass-stub">{{ itemType }}:{{ itemId }}</div>',
      },
    },
  }

  it('tải feed đề xuất ban đầu, hiển thị bài viết/puzzle/carousel và nút Load more', async () => {
    mocks.fetchHomeFeed.mockResolvedValue({
      seed: 'seed-abc',
      posts: [
        {
          post: { id: 101, title: 'Post 101', content: 'body', images: [], files: [] },
          communityName: 'algo',
          communityImageUrl: '',
          tags: ['java'],
        },
      ],
      puzzles: [
        {
          id: 201,
          title: 'Two Sum',
          content: 'desc',
          difficulty: 'EASY',
          communityId: 1,
          communityName: 'algo',
          authorName: 'u1',
          languages: [],
          tags: ['arrays'],
        },
      ],
      users: [{ id: 11, name: 'u11', followerCount: 2, solvedCount: 1, followsViewer: false }],
      communities: [{ id: 12, name: 'c12', isPublic: true, memberCount: 5 }],
      exhausted: false,
      trace: null,
    })

    const wrapper = mount(HomePage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.find('.community-sidebar-stub').exists()).toBe(true)
    expect(wrapper.find('.right-rail-stub').text()).toBe('1-1')
    expect(wrapper.find('.post-stub').text()).toBe('Post 101')
    expect(wrapper.find('.puzzle-card-stub').text()).toBe('Two Sum')
    expect(wrapper.find('button.btn').text()).toBe('Load more')
  })

  it('bật chế độ ?debug=true hiển thị ô Seed ID và bảng ClearGlassBreakdown', async () => {
    mocks.routeQuery = { debug: 'true' }
    mocks.fetchHomeFeed.mockResolvedValue({
      seed: 'dbg-seed',
      posts: [
        {
          post: { id: 101, title: 'Debug Post', content: 'body', images: [], files: [] },
          communityName: '',
          communityImageUrl: '',
          tags: [],
        },
      ],
      puzzles: [],
      users: [],
      communities: [],
      exhausted: true,
      trace: {
        seed: 'dbg-seed',
        types: {
          post: { candidateCount: 1, weightTotal: 150, ranked: [{ id: 101, rank: 1, score: 0.8, features: [] }] },
        },
      },
    })

    const wrapper = mount(HomePage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.find('.seed-input').exists()).toBe(true)
    expect(wrapper.find('.clear-glass-stub').text()).toBe('post:101')
    // Khi exhausted = true thì không hiển thị nút Load more.
    expect(wrapper.find('.load-more-wrap').exists()).toBe(false)
  })

  it('cấu hình sentinel với rootMargin 700% (7 viewport) và tự tải batch tiếp theo khi giao nhau', async () => {
    const originalIO = globalThis.IntersectionObserver
    let observerCallback = null
    let observedOptions = null

    globalThis.IntersectionObserver = class {
      constructor(cb, options) {
        observerCallback = cb
        observedOptions = options
      }
      observe() {}
      disconnect() {}
    }

    try {
      mocks.fetchHomeFeed.mockResolvedValue({
        seed: 'seed-io',
        posts: [
          {
            post: { id: 101, title: 'Post 101', content: 'body', images: [], files: [] },
            communityName: 'algo',
            communityImageUrl: '',
            tags: [],
          },
        ],
        puzzles: [],
        users: [],
        communities: [],
        exhausted: false,
        trace: null,
      })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()

      expect(observedOptions).toEqual({ rootMargin: '0px 0px 700% 0px' })
      expect(mocks.fetchHomeFeed).toHaveBeenCalledTimes(1)

      observerCallback([{ isIntersecting: true }])
      await flushPromises()

      expect(mocks.fetchHomeFeed).toHaveBeenCalledTimes(2)
      wrapper.unmount()
    } finally {
      globalThis.IntersectionObserver = originalIO
    }
  })
})
