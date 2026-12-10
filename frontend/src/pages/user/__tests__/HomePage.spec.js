// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  fetchHomeFeed: vi.fn(),
  fetchHomeSidebar: vi.fn(),
  routeQuery: {},
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('vue-router', () => ({
  useRoute: () => ({ query: mocks.routeQuery }),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../features/home/homeApi', () => ({
  fetchHomeFeed: mocks.fetchHomeFeed,
  fetchHomeSidebar: mocks.fetchHomeSidebar,
}))

import HomePage from '../HomePage.vue'

function createFeed(overrides = {}) {
  return {
    seed: 'seed-1',
    trace: null,
    exhausted: false,
    posts: [
      {
        post: { id: 11, title: 'Post recommendation', content: 'Post content', images: [], files: [] },
        tags: [],
        communityName: 'DevClimb',
        communityImageUrl: '',
      },
    ],
    puzzles: [{ id: 21, title: 'Puzzle recommendation' }],
    users: [],
    communities: [],
    ...overrides,
  }
}

const globalStubs = {
  stubs: {
    UserNavbar: { template: '<nav class="user-navbar-stub" />' },
    CommunitySidebar: { template: '<nav class="community-sidebar-stub" />' },
    HomeGreeting: { template: '<h1>Welcome</h1>' },
    HomeRightRail: { template: '<aside class="home-right-rail-stub" />' },
    PuzzleCard: { props: ['title'], template: '<article class="puzzle-card-stub">{{ title }}</article>' },
    PostCard: { props: ['post'], template: '<article class="post-stub">{{ post.title }}</article>' },
  },
}

function mountHome() {
  return mount(HomePage, { global: globalStubs })
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('HomePage recommendation feed', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.resetAllMocks()
    setActivePinia(createPinia())
    mocks.routeQuery = {}
    mocks.fetchHomeFeed.mockResolvedValue(createFeed())
    mocks.fetchHomeSidebar.mockResolvedValue({
      upcomingContests: [],
      trendingPuzzleTags: [],
      trendingPostTags: [],
    })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders puzzle and post recommendations from the home feed', async () => {
    const wrapper = mountHome()
    await flushPromises()

    expect(wrapper.find('.community-sidebar-stub').exists()).toBe(true)
    expect(wrapper.find('[role="feed"]').exists()).toBe(true)
    expect(wrapper.find('.puzzle-card-stub').text()).toBe('Puzzle recommendation')
    expect(wrapper.find('.post-stub').text()).toBe('Post recommendation')
    expect(mocks.fetchHomeFeed).toHaveBeenCalledWith(
      expect.objectContaining({ batchSize: 25, debug: false }),
    )
    expect(wrapper.find('.load-more-wrap button').text()).toBe('Load more')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('sends displayed IDs when loading the next batch', async () => {
    mocks.fetchHomeFeed
      .mockResolvedValueOnce(createFeed())
      .mockResolvedValueOnce(createFeed({ exhausted: true }))
    const wrapper = mountHome()
    await flushPromises()

    await wrapper.find('.load-more-wrap button').trigger('click')
    await flushPromises()

    expect(mocks.fetchHomeFeed).toHaveBeenCalledTimes(2)
    expect(mocks.fetchHomeFeed.mock.calls[1][0]).toEqual(
      expect.objectContaining({ seenPostIds: [11], seenPuzzleIds: [21] }),
    )
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('enables seed controls and debug feed requests for debug routes', async () => {
    mocks.routeQuery = { debug: 'true' }
    const wrapper = mountHome()
    await flushPromises()

    expect(wrapper.find('.seed-form').exists()).toBe(true)
    expect(mocks.fetchHomeFeed.mock.calls[0][0].debug).toBe(true)

    await wrapper.find('.seed-input').setValue(' custom-seed ')
    await wrapper.find('.seed-form').trigger('submit')
    await flushPromises()

    expect(mocks.fetchHomeFeed.mock.calls[1][0].seed).toBe('custom-seed')
  })
})
