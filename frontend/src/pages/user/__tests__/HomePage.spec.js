// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { reactive } from 'vue'

const mocks = vi.hoisted(() => ({
  routeQuery: {},
  fetchHomeFeed: vi.fn(),
  fetchHomeSidebar: vi.fn(),
  searchPosts: vi.fn(),
  push: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: mocks.routeQuery }),
  useRouter: () => ({ push: mocks.push }),
}))

vi.mock('../../../features/home/homeApi', () => ({
  fetchHomeFeed: mocks.fetchHomeFeed,
  fetchHomeSidebar: mocks.fetchHomeSidebar,
  searchPosts: mocks.searchPosts,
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
      PostCard: {
        props: ['post', 'tags', 'communityName'],
        template: '<article class="post-stub">{{ post.title }}|{{ communityName }}|{{ (tags || []).join(",") }}</article>',
      },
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
    expect(wrapper.find('.post-stub').text()).toBe('Post 101|algo|java')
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

  describe('chế độ tìm bài viết', () => {
    const resultItem = (id, title) => ({
      post: { id, title, content: 'body', images: [], files: [], commentCount: 2 },
      communityName: 'algo',
      communityImageUrl: '',
      tags: ['java'],
    })

    beforeEach(() => {
      mocks.fetchHomeFeed.mockResolvedValue({ seed: 's', posts: [], puzzles: [], users: [], communities: [], exhausted: true })
    })

    it('hiện kết quả tìm thay cho feed đề xuất và không tải feed đề xuất', async () => {
      mocks.routeQuery = { q: 'seed', tag: ['java', 'dp'] }
      mocks.searchPosts.mockResolvedValue({ posts: [resultItem(1, 'Seed Post 1'), resultItem(2, 'Seed Post 2')], nextCursor: null })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()

      expect(mocks.searchPosts).toHaveBeenCalledWith({ text: 'seed', tags: ['java', 'dp'] })
      expect(mocks.fetchHomeFeed).not.toHaveBeenCalled()
      expect(wrapper.findAll('.post-stub').map((card) => card.text())).toEqual([
        'Seed Post 1|algo|java',
        'Seed Post 2|algo|java',
      ])
      expect(wrapper.find('.search-head').text()).toContain('“seed”')
      expect(wrapper.find('.search-head').text()).toContain('#java')
      expect(wrapper.find('.search-head').text()).toContain('#dp')
      expect(wrapper.find('.load-more-wrap').exists()).toBe(false)
    })

    it('hiện nhóm tag hoặc dễ đọc và gửi nguyên nhóm cho API', async () => {
      mocks.routeQuery = { tag: ['java||python', 'array'] }
      mocks.searchPosts.mockResolvedValue({ posts: [resultItem(1, 'Grouped')], nextCursor: null })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()

      expect(mocks.searchPosts).toHaveBeenCalledWith({ text: '', tags: ['java||python', 'array'] })
      expect(wrapper.findAll('.search-tag').map((tag) => tag.text())).toEqual(['#java or #python', '#array'])
    })

    it('chỉ có tag cũng là tìm kiếm', async () => {
      mocks.routeQuery = { tag: 'java' }
      mocks.searchPosts.mockResolvedValue({ posts: [resultItem(1, 'Tagged')], nextCursor: null })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()

      expect(mocks.searchPosts).toHaveBeenCalledWith({ text: '', tags: ['java'] })
      expect(wrapper.find('.post-stub').text()).toBe('Tagged|algo|java')
    })

    it('báo không có bài khớp', async () => {
      mocks.routeQuery = { q: 'nothing' }
      mocks.searchPosts.mockResolvedValue({ posts: [], nextCursor: null })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()

      expect(wrapper.find('.empty').text()).toBe('No posts match your search.')
    })

    it('báo lỗi và thử lại được', async () => {
      mocks.routeQuery = { q: 'seed' }
      mocks.searchPosts.mockRejectedValueOnce(new Error('network')).mockResolvedValueOnce({
        posts: [resultItem(1, 'After retry')],
        nextCursor: null,
      })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()
      expect(wrapper.find('.error-box').exists()).toBe(true)

      await wrapper.find('.error-box button').trigger('click')
      await flushPromises()

      expect(wrapper.find('.post-stub').text()).toContain('After retry')
      expect(wrapper.find('.error-box').exists()).toBe(false)
    })

    it('tải thêm bằng con trỏ và nối vào danh sách', async () => {
      mocks.routeQuery = { q: 'seed' }
      mocks.searchPosts
        .mockResolvedValueOnce({ posts: [resultItem(9, 'First page')], nextCursor: 9 })
        .mockResolvedValueOnce({ posts: [resultItem(3, 'Second page')], nextCursor: null })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()
      await wrapper.find('.load-more-wrap button').trigger('click')
      await flushPromises()

      expect(mocks.searchPosts).toHaveBeenLastCalledWith({ text: 'seed', tags: [], before: 9 })
      expect(wrapper.findAll('.post-stub').map((card) => card.text().split('|')[0])).toEqual(['First page', 'Second page'])
      expect(wrapper.find('.load-more-wrap').exists()).toBe(false)
    })

    it('tìm lại khi query trên URL đổi', async () => {
      mocks.routeQuery = reactive({ q: 'first' })
      mocks.searchPosts.mockResolvedValue({ posts: [resultItem(1, 'Hit')], nextCursor: null })

      mount(HomePage, { global: globalStubs })
      await flushPromises()
      mocks.routeQuery.q = 'second'
      await flushPromises()

      expect(mocks.searchPosts).toHaveBeenCalledTimes(2)
      expect(mocks.searchPosts).toHaveBeenLastCalledWith({ text: 'second', tags: [] })
    })

    it('Clear quay về /home và tải feed đề xuất khi query biến mất', async () => {
      mocks.routeQuery = reactive({ q: 'seed' })
      mocks.searchPosts.mockResolvedValue({ posts: [resultItem(1, 'Hit')], nextCursor: null })

      const wrapper = mount(HomePage, { global: globalStubs })
      await flushPromises()
      await wrapper.find('.search-head button').trigger('click')
      expect(mocks.push).toHaveBeenCalledWith('/home')

      delete mocks.routeQuery.q
      await flushPromises()

      expect(mocks.fetchHomeFeed).toHaveBeenCalledTimes(1)
      expect(wrapper.find('.search-head').exists()).toBe(false)
    })

    it('không có q và tag thì vẫn là feed đề xuất', async () => {
      mount(HomePage, { global: globalStubs })
      await flushPromises()

      expect(mocks.searchPosts).not.toHaveBeenCalled()
      expect(mocks.fetchHomeFeed).toHaveBeenCalledTimes(1)
    })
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
