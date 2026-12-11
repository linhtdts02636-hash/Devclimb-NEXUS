// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  routeQuery: {},
  routerReplace: vi.fn(),
  fetchContests: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: mocks.routeQuery }),
  useRouter: () => ({ replace: mocks.routerReplace }),
}))

vi.mock('../../../features/contest/contestApi', () => ({
  fetchContests: mocks.fetchContests,
}))

import ContestsPage from '../ContestsPage.vue'

// Kiểm thử trang danh sách cuộc thi ContestsPage: tải danh sách, tải thêm và xử lý lỗi.
describe('ContestsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.routeQuery = {}
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav class="user-navbar-stub" />' },
      SiteFooter: { template: '<footer class="site-footer-stub" />' },
      ContestCard: { props: ['title'], template: '<article class="contest-card-stub">{{ title }}</article>' },
    },
  }

  it('tải trang đầu và nhấn Load more để nối thêm cuộc thi', async () => {
    mocks.fetchContests
      .mockResolvedValueOnce({
        contests: [{ id: 1, title: 'Weekly 1', startTime: '2026-12-20T00:00:00Z', endTime: '2026-12-20T02:00:00Z' }],
        hasMore: true,
      })
      .mockResolvedValueOnce({
        contests: [{ id: 2, title: 'Weekly 2', startTime: '2026-12-21T00:00:00Z', endTime: '2026-12-21T02:00:00Z' }],
        hasMore: false,
      })

    const wrapper = mount(ContestsPage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.findAll('.contest-card-stub')).toHaveLength(1)
    const loadMoreBtn = wrapper.findAll('button').find((b) => b.text().includes('Load more'))
    expect(loadMoreBtn).toBeTruthy()

    await loadMoreBtn.trigger('click')
    await flushPromises()

    expect(wrapper.findAll('.contest-card-stub')).toHaveLength(2)
  })

  it('hiển thị thông báo lỗi khi fetchContests thất bại', async () => {
    mocks.fetchContests.mockRejectedValueOnce(new Error('network'))

    const wrapper = mount(ContestsPage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.text()).toContain('Could not load contests. Try again.')
  })
})
