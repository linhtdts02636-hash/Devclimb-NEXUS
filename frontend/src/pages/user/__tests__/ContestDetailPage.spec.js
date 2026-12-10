// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  routeParams: { id: '5' },
  routerPush: vi.fn(),
  fetchContest: vi.fn(),
  fetchContestPuzzles: vi.fn(),
  fetchContestants: vi.fn(),
  joinContest: vi.fn(),
}))

vi.mock('vue-router', () => ({
  RouterLink: { props: ['to'], template: '<a><slot /></a>' },
  useRoute: () => ({ params: mocks.routeParams }),
  useRouter: () => ({ push: mocks.routerPush }),
}))

vi.mock('../../../features/contest/contestApi', () => ({
  fetchContest: mocks.fetchContest,
  fetchContestPuzzles: mocks.fetchContestPuzzles,
  fetchContestants: mocks.fetchContestants,
  joinContest: mocks.joinContest,
}))

import ContestDetailPage from '../ContestDetailPage.vue'
import { useAuthStore } from '../../../stores/authStore'

// Kiểm thử trang chi tiết cuộc thi ContestDetailPage: tải dữ liệu, đăng ký tham gia và xử lý 404.
describe('ContestDetailPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.routeParams = { id: '5' }
    setActivePinia(createPinia())
    const auth = useAuthStore()
    auth.status = 'authenticated'
    auth.profile = { id: 2, name: 'Linh' }
    auth.initialize = vi.fn().mockResolvedValue(true)
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav />' },
      SiteFooter: { template: '<footer />' },
      Avatar: { template: '<span />' },
      ExpandableText: { props: ['text'], template: '<p>{{ text }}</p>' },
      PuzzleCatalog: { props: ['items'], template: '<div class="puzzle-cat-stub">{{ items.length }}</div>' },
    },
  }

  it('hiển thị chi tiết cuộc thi, danh sách puzzle và xử lý tham gia cuộc thi', async () => {
    const start = new Date(Date.now() + 3600_000).toISOString()
    const end = new Date(Date.now() + 7200_000).toISOString()
    mocks.fetchContest.mockResolvedValue({
      id: 5,
      title: 'Weekly Contest 5',
      content: 'Rules',
      startTime: start,
      endTime: end,
      communityId: 1,
      communityName: 'algo',
      registeredCount: 3,
      puzzleCount: 1,
      status: 'UPCOMING',
      joined: false,
    })
    mocks.fetchContestPuzzles.mockResolvedValue([{ id: 10, title: 'P1', difficulty: 'EASY' }])
    mocks.fetchContestants.mockResolvedValue([])
    mocks.joinContest.mockResolvedValue({ joined: true, registeredCount: 4 })

    const wrapper = mount(ContestDetailPage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.text()).toContain('Weekly Contest 5')
    expect(wrapper.find('.puzzle-cat-stub').text()).toBe('1')

    const joinBtn = wrapper.findAll('button').find((b) => b.text().includes('Join Contest'))
    expect(joinBtn).toBeTruthy()
    await joinBtn.trigger('click')
    await flushPromises()
    expect(mocks.joinContest).toHaveBeenCalledWith(5)
  })

  it('hiển thị trạng thái không tìm thấy khi API trả 404', async () => {
    mocks.fetchContest.mockRejectedValueOnce({ response: { status: 404 } })
    mocks.fetchContestPuzzles.mockResolvedValue([])
    mocks.fetchContestants.mockResolvedValue([])

    const wrapper = mount(ContestDetailPage, { global: globalStubs })
    await flushPromises()

    expect(wrapper.text().toLowerCase()).toContain('not found')
  })
})
