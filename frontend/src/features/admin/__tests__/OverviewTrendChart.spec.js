// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import OverviewTrendChart from '../components/OverviewTrendChart.vue'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('vue-chartjs', () => ({
  Line: {
    props: ['data', 'options'],
    template: '<div class="line-chart">{{ data.datasets[0].data.join(",") }}</div>',
  },
  Bar: {
    props: ['data', 'options'],
    template: '<div class="bar-chart">{{ data.datasets[0].data.join(",") }}</div>',
  },
}))

const POINTS = [
  { date: '2026-11-03', count: 2 },
  { date: '2026-11-04', count: 0 },
  { date: '2026-12-02', count: 1 },
]

function mountChart(props = {}) {
  return mount(OverviewTrendChart, {
    props: {
      title: 'New users',
      subtitle: 'Daily accounts created in the selected range.',
      points: POINTS,
      current: 3,
      changeRate: 2,
      previousDays: 30,
      unitSingular: 'user',
      unitPlural: 'users',
      ...props,
    },
  })
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('OverviewTrendChart', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders the total, delta, comparison and daily values', () => {
    const wrapper = mountChart()

    expect(wrapper.text()).toContain('New users')
    expect(wrapper.text()).toContain('3')
    expect(wrapper.text()).toContain('+200%')
    expect(wrapper.text()).toContain('vs previous 30 days')
    expect(wrapper.find('.line-chart').text()).toBe('2,0,1')
    expect(wrapper.find('.trend-chart').attributes('aria-label')).toContain(
      'New users: 3 users from Nov 03, 2026 to Dec 02, 2026',
    )
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('switches between line and bars', async () => {
    const wrapper = mountChart()

    expect(wrapper.find('.line-chart').exists()).toBe(true)
    await wrapper.findAll('.seg button')[1].trigger('click')

    expect(wrapper.find('.bar-chart').text()).toBe('2,0,1')
    expect(wrapper.find('.line-chart').exists()).toBe(false)
    expect(wrapper.findAll('.seg button')[1].attributes('aria-pressed')).toBe('true')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows a note when the selected range has no activity', () => {
    const wrapper = mountChart({
      points: [
        { date: '2026-11-03', count: 0 },
        { date: '2026-12-02', count: 0 },
      ],
      current: 0,
      changeRate: null,
    })

    expect(wrapper.text()).toContain('—')
    expect(wrapper.text()).toContain('No new activity in this range.')
  })
})
