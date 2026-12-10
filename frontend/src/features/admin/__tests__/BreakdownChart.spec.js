// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import BreakdownChart from '../components/BreakdownChart.vue'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('vue-chartjs', () => ({
  Doughnut: {
    props: ['data', 'options'],
    template: '<div class="doughnut-stub"></div>',
  },
}))

const ITEMS = [
  { label: 'PUBLIC', count: 9 },
  { label: 'PRIVATE', count: 2 },
]

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('BreakdownChart', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders a compact donut with a badge and legend', () => {
    const wrapper = mount(BreakdownChart, {
      props: {
        title: 'Visibility',
        subtitle: 'All communities',
        items: ITEMS,
        labelMap: { PUBLIC: 'Public', PRIVATE: 'Private' },
        badge: 'All time',
        compact: true,
      },
    })

    expect(wrapper.classes()).toContain('compact')
    expect(wrapper.text()).toContain('All time')
    expect(wrapper.text()).toContain('11 total')
    expect(wrapper.text()).toContain('Public')
    expect(wrapper.text()).toContain('82%')
    expect(wrapper.find('.doughnut-stub').exists()).toBe(true)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows an empty state when there is nothing to chart', () => {
    const wrapper = mount(BreakdownChart, {
      props: { title: 'Difficulty', items: [] },
    })

    expect(wrapper.text()).toContain('No data to chart yet.')
    expect(wrapper.find('.doughnut-stub').exists()).toBe(false)
  })
})
