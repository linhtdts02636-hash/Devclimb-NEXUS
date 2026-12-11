// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import BreakdownChart from '../components/BreakdownChart.vue'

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

describe('BreakdownChart', () => {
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

  it('shows an empty state when there is nothing to chart', () => {
    const wrapper = mount(BreakdownChart, {
      props: { title: 'Difficulty', items: [] },
    })

    expect(wrapper.text()).toContain('No data to chart yet.')
    expect(wrapper.find('.doughnut-stub').exists()).toBe(false)
  })
})
