// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import AdminStatistics from '../AdminStatistics.vue'
import { fetchAdminStatistics } from '../../../features/admin/adminStatisticsApi'

vi.mock('../../../features/admin/adminStatisticsApi', () => ({
  fetchAdminStatistics: vi.fn(),
}))

vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({
    code: error?.response?.data?.code,
    message: error?.response?.data?.message || 'Something went wrong. Try again in a moment.',
  }),
}))

const STATISTICS = {
  range: { from: '2026-11-03', to: '2026-12-02', timezone: 'Asia/Ho_Chi_Minh' },
  users: { total: 8, newInRange: 3, active: 7, locked: 1 },
  communities: {
    total: 11,
    newInRange: 2,
    byVisibility: [
      { label: 'PUBLIC', count: 9 },
      { label: 'PRIVATE', count: 2 },
    ],
  },
  posts: { total: 52, newInRange: 5 },
  puzzles: {
    total: 27,
    newInRange: 4,
    byDifficulty: [
      { label: 'EASY', count: 7 },
      { label: 'MEDIUM', count: 17 },
      { label: 'HARD', count: 3 },
    ],
    submissions: { total: 66, successful: 27, successRate: 0.4091 },
  },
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

function mountPage() {
  return mount(AdminStatistics, {
    global: {
      stubs: {
        UserNavbar: true,
        AdminDateField: AdminDateFieldStub,
        BreakdownChart: {
          props: ['title', 'items'],
          template: '<div class="chart-stub">{{ title }}: {{ items.length }}</div>',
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

describe('AdminStatistics page', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    fetchAdminStatistics.mockResolvedValue(STATISTICS)
  })

  it('renders all four sections with totals, new counts and success rate', async () => {
    const wrapper = mountPage()
    await flushPromises()

    expect(fetchAdminStatistics).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('Users')
    expect(wrapper.text()).toContain('Communities')
    expect(wrapper.text()).toContain('Posts')
    expect(wrapper.text()).toContain('Puzzles and submissions')
    expect(wrapper.text()).toContain('Nov 03, 2026 to Dec 02, 2026')
    expect(wrapper.text()).not.toContain('Asia/Ho_Chi_Minh')
    expect(wrapper.text()).toContain('40.9%')
    expect(wrapper.text()).toContain('Total submissions')
    expect(wrapper.find('#users-heading').exists()).toBe(true)
    expect(wrapper.findAll('.chart-stub')).toHaveLength(2)
  })

  it('rejects an inverted date range before calling the API', async () => {
    const wrapper = mountPage()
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
    const wrapper = mountPage()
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
    const wrapper = mountPage()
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

  it('shows the empty state when the platform has no data', async () => {
    fetchAdminStatistics.mockResolvedValue({
      ...STATISTICS,
      users: { total: 0, newInRange: 0, active: 0, locked: 0 },
      communities: { total: 0, newInRange: 0, byVisibility: [] },
      posts: { total: 0, newInRange: 0 },
      puzzles: {
        total: 0,
        newInRange: 0,
        byDifficulty: [],
        submissions: { total: 0, successful: 0, successRate: 0 },
      },
    })

    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.text()).toContain('No platform data yet')
    expect(wrapper.find('#users-heading').exists()).toBe(false)
  })

  it('shows an error state and recovers when retried', async () => {
    fetchAdminStatistics.mockRejectedValue({
      response: { status: 403, data: { code: 'ADMIN_ACCESS_DENIED', message: 'Admins only.' } },
    })

    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.text()).toContain('Statistics could not load')
    expect(wrapper.text()).toContain('Admins only.')

    fetchAdminStatistics.mockResolvedValue(STATISTICS)
    await wrapper.find('.state.error .btn').trigger('click')
    await flushPromises()

    expect(wrapper.find('#users-heading').exists()).toBe(true)
    expect(fetchAdminStatistics).toHaveBeenCalledTimes(2)
  })
})
