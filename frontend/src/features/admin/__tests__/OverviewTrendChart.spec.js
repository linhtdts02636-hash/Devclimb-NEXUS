// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import OverviewTrendChart from '../components/OverviewTrendChart.vue'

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

describe('OverviewTrendChart', () => {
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

  it('switches between line and bars', async () => {
    const wrapper = mountChart()

    expect(wrapper.find('.line-chart').exists()).toBe(true)
    await wrapper.findAll('.seg button')[1].trigger('click')

    expect(wrapper.find('.bar-chart').text()).toBe('2,0,1')
    expect(wrapper.find('.line-chart').exists()).toBe(false)
    expect(wrapper.findAll('.seg button')[1].attributes('aria-pressed')).toBe('true')
  })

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
