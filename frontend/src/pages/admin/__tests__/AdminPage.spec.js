// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import AdminPage from '../AdminPage.vue'
import { fetchAdminStatistics } from '../../../features/admin/adminStatisticsApi'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../features/admin/adminStatisticsApi', () => ({
  fetchAdminStatistics: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({
    code: error?.response?.data?.code,
    message: error?.response?.data?.message || 'Something went wrong. Try again in a moment.',
  }),
}))

const STATISTICS = {
  range: { from: '2026-11-03', to: '2026-12-02', timezone: 'Asia/Ho_Chi_Minh' },
  users: {
    total: 8,
    newInRange: 3,
    active: 7,
    locked: 1,
    trend: {
      previousInRange: 1,
      changeRate: 2,
      points: [
        { date: '2026-11-03', count: 2 },
        { date: '2026-12-02', count: 1 },
      ],
    },
  },
  communities: {
    total: 11,
    newInRange: 2,
    byVisibility: [
      { label: 'PUBLIC', count: 9 },
      { label: 'PRIVATE', count: 2 },
    ],
    trend: {
      previousInRange: 1,
      changeRate: 1,
      points: [
        { date: '2026-11-03', count: 0 },
        { date: '2026-12-02', count: 2 },
      ],
    },
  },
  posts: {
    total: 52,
    newInRange: 5,
    trend: {
      previousInRange: 2,
      changeRate: 1.5,
      points: [
        { date: '2026-11-03', count: 3 },
        { date: '2026-12-02', count: 2 },
      ],
    },
  },
  puzzles: {
    total: 27,
    newInRange: 4,
    byDifficulty: [
      { label: 'EASY', count: 7 },
      { label: 'MEDIUM', count: 17 },
      { label: 'HARD', count: 3 },
    ],
    submissions: {
      total: 66,
      successful: 27,
      successRate: 0.4091,
      newInRange: 4,
      trend: {
        previousInRange: 0,
        changeRate: null,
        points: [
          { date: '2026-11-03', count: 0 },
          { date: '2026-12-02', count: 4 },
        ],
      },
    },
  },
}

function emptyStatistics() {
  return {
    ...STATISTICS,
    users: { total: 0, newInRange: 0, active: 0, locked: 0, trend: { previousInRange: 0, changeRate: null, points: [] } },
    communities: {
      total: 0,
      newInRange: 0,
      byVisibility: [],
      trend: { previousInRange: 0, changeRate: null, points: [] },
    },
    posts: { total: 0, newInRange: 0, trend: { previousInRange: 0, changeRate: null, points: [] } },
    puzzles: {
      total: 0,
      newInRange: 0,
      byDifficulty: [],
      submissions: {
        total: 0,
        successful: 0,
        successRate: 0,
        newInRange: 0,
        trend: { previousInRange: 0, changeRate: null, points: [] },
      },
    },
  }
}

// Stub giữ cùng v-model nhưng dùng input thường để test page không phụ thuộc popup lịch thật.
const AdminDateFieldStub = {
  props: ['id', 'label', 'modelValue', 'describedby', 'invalid'],
  emits: ['update:modelValue'],
  template: `
    <input
      :id="id"
      type="date"
      :value="modelValue"
      @input="$emit('update:modelValue', $event.target.value)"
    />
  `,
}

// Chart.js cần canvas thật, nên page test chỉ kiểm tra dữ liệu truyền vào chart.
const OverviewTrendChartStub = {
  props: [
    'title',
    'subtitle',
    'points',
    'current',
    'changeRate',
    'previousDays',
    'unitSingular',
    'unitPlural',
  ],
  template: '<div class="trend-chart-stub">{{ title }}: {{ current }}</div>',
}

async function mountPage() {
  // Router thật để sidebar render RouterLink và đánh dấu đúng trang hiện tại.
  const EmptyPage = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      '/admin',
      '/admin/users',
      '/admin/communities',
      '/admin/posts',
      '/admin/puzzles',
      '/admin/submissions',
    ].map((path) => ({ path, component: EmptyPage })),
  })
  await router.push('/admin')
  await router.isReady()

  return mount(AdminPage, {
    global: {
      plugins: [router],
      stubs: {
        UserNavbar: true,
        AdminDateField: AdminDateFieldStub,
        OverviewTrendChart: OverviewTrendChartStub,
        BreakdownChart: {
          props: ['title', 'items', 'badge', 'compact'],
          template: '<div class="chart-stub">{{ title }}: {{ items.length }}: {{ badge }}</div>',
        },
      },
    },
  })
}

// Tạo promise chủ động resolve/reject để mô phỏng response chậm và test race condition.
function deferred() {
  let resolve
  let reject
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise
    reject = rejectPromise
  })
  return { promise, resolve, reject }
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('AdminPage page', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
    fetchAdminStatistics.mockResolvedValue(STATISTICS)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders the overview KPI cards, hero chart and breakdown donuts', async () => {
    const wrapper = await mountPage()
    await flushPromises()

    expect(fetchAdminStatistics).toHaveBeenCalledTimes(1)
    expect(wrapper.find('h1').text()).toBe('Overview')
    expect(wrapper.find('.kpi-grid').findAll('.kpi-card')).toHaveLength(4)
    expect(wrapper.text()).toContain('Nov 03, 2026 to Dec 02, 2026')
    expect(wrapper.text()).not.toContain('Asia/Ho_Chi_Minh')
    expect(wrapper.text()).toContain('3 new · 7 active · 1 locked')
    expect(wrapper.text()).toContain('2 new · 9 public · 2 private')
    expect(wrapper.text()).toContain('5 new in the selected range')
    expect(wrapper.text()).toContain('4 new · 40.9% success rate')
    expect(wrapper.text()).toContain('New users: 3')
    const chartStubs = wrapper.findAll('.chart-stub')
    expect(chartStubs).toHaveLength(2)
    expect(chartStubs[0].text()).toContain('Visibility: 2: All time')
    expect(chartStubs[1].text()).toContain('Difficulty: 3: 4 new in range')
    expect(wrapper.find('.admin-sidebar [aria-current="page"]').text()).toContain('Overview')
    expect(wrapper.findAll('.admin-sidebar a')).toHaveLength(6)
    expect(wrapper.text()).not.toContain('Soon')
    expect(wrapper.find('#users-heading').exists()).toBe(false)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('changes the hero chart when a KPI card is selected', async () => {
    const wrapper = await mountPage()
    await flushPromises()

    const cards = wrapper.findAll('.kpi-card')
    expect(cards[0].attributes('aria-pressed')).toBe('true')

    await cards[1].trigger('click')

    expect(cards[1].attributes('aria-pressed')).toBe('true')
    expect(cards[0].attributes('aria-pressed')).toBe('false')
    expect(wrapper.find('.trend-chart-stub').text()).toBe('New communities: 2')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows a skeleton that mirrors the loaded layout while the first request is pending', async () => {
    const pending = deferred()
    fetchAdminStatistics.mockReturnValueOnce(pending.promise)

    const wrapper = await mountPage()
    expect(wrapper.find('.overview-skeleton').exists()).toBe(true)
    expect(wrapper.find('.kpi-card').exists()).toBe(false)

    pending.resolve(STATISTICS)
    await flushPromises()

    expect(wrapper.find('.overview-skeleton').exists()).toBe(false)
    expect(wrapper.findAll('.kpi-card')).toHaveLength(4)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('rejects an inverted date range before calling the API', async () => {
    const wrapper = await mountPage()
    await flushPromises()

    await wrapper.find('#statistics-from').setValue('2026-12-03')
    await wrapper.find('#statistics-to').setValue('2026-12-02')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(fetchAdminStatistics).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('The start date must be on or before the end date.')
  })

  // Response của request cũ không được ghi đè ngày người dùng vừa nhập.
  it('does not overwrite draft dates when an older request resolves after an invalid submit', async () => {
    const wrapper = await mountPage()
    await flushPromises()

    const pending = deferred()
    fetchAdminStatistics.mockReturnValueOnce(pending.promise)

    await wrapper.find('#statistics-from').setValue('2026-11-10')
    await wrapper.find('#statistics-to').setValue('2026-11-20')
    await wrapper.find('form').trigger('submit')

    await wrapper.find('#statistics-from').setValue('2026-12-03')
    await wrapper.find('#statistics-to').setValue('2026-12-02')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    pending.resolve({
      ...STATISTICS,
      range: { from: '2026-11-10', to: '2026-11-20', timezone: 'Asia/Ho_Chi_Minh' },
    })
    await flushPromises()

    expect(wrapper.find('#statistics-from').element.value).toBe('2026-12-03')
    expect(wrapper.find('#statistics-to').element.value).toBe('2026-12-02')
    expect(wrapper.text()).toContain('The start date must be on or before the end date.')
  })

  // Retry phải dùng range vừa thất bại, không phải range thành công trước đó.
  it('retries the range that failed instead of the last successful range', async () => {
    const wrapper = await mountPage()
    await flushPromises()

    fetchAdminStatistics.mockRejectedValueOnce({
      response: { status: 500, data: { message: 'Refresh failed.' } },
    })
    await wrapper.find('#statistics-from').setValue('2026-11-10')
    await wrapper.find('#statistics-to').setValue('2026-11-20')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('Refresh failed.')
    expect(fetchAdminStatistics).toHaveBeenLastCalledWith({ from: '2026-11-10', to: '2026-11-20' })

    fetchAdminStatistics.mockResolvedValueOnce({
      ...STATISTICS,
      range: { from: '2026-11-10', to: '2026-11-20', timezone: 'Asia/Ho_Chi_Minh' },
    })
    await wrapper.find('.inline-error .btn').trigger('click')
    await flushPromises()

    expect(fetchAdminStatistics).toHaveBeenLastCalledWith({ from: '2026-11-10', to: '2026-11-20' })
    expect(wrapper.find('.inline-error').exists()).toBe(false)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows the empty state when the platform has no data', async () => {
    fetchAdminStatistics.mockResolvedValue(emptyStatistics())

    const wrapper = await mountPage()
    await flushPromises()

    expect(wrapper.text()).toContain('No platform data yet')
    expect(wrapper.find('.kpi-card').exists()).toBe(false)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows an error state and recovers when retried', async () => {
    fetchAdminStatistics.mockRejectedValue({
      response: { status: 403, data: { code: 'ADMIN_ACCESS_DENIED', message: 'Admins only.' } },
    })

    const wrapper = await mountPage()
    await flushPromises()

    expect(wrapper.text()).toContain('Statistics could not load')
    expect(wrapper.text()).toContain('Admins only.')

    fetchAdminStatistics.mockResolvedValue(STATISTICS)
    await wrapper.find('.state.error .btn').trigger('click')
    await flushPromises()

    expect(wrapper.findAll('.kpi-card')).toHaveLength(4)
    expect(fetchAdminStatistics).toHaveBeenCalledTimes(2)
  })
})
