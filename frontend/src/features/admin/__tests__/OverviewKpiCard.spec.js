// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import OverviewKpiCard from '../components/OverviewKpiCard.vue'

const POINTS = [
  { date: '2026-11-01', count: 2 },
  { date: '2026-11-02', count: 0 },
  { date: '2026-11-03', count: 3 },
]

function mountCard(props = {}) {
  return mount(OverviewKpiCard, {
    props: {
      metric: 'users',
      label: 'Users',
      value: 8,
      current: 3,
      changeRate: 2,
      points: POINTS,
      meta: '3 new · 7 active · 1 locked',
      ...props,
    },
  })
}

describe('OverviewKpiCard', () => {
  it('renders the total, delta, meta and sparkline', () => {
    const wrapper = mountCard()

    expect(wrapper.text()).toContain('Users')
    expect(wrapper.text()).toContain('8')
    expect(wrapper.text()).toContain('+200%')
    expect(wrapper.text()).toContain('3 new · 7 active · 1 locked')
    expect(wrapper.find('.spark path').attributes('d')).toMatch(/^M0\.0/)
  })

  it('emits the metric when clicked', async () => {
    const wrapper = mountCard()

    await wrapper.trigger('click')

    expect(wrapper.emitted('select')).toEqual([['users']])
  })

  it('reflects the selected state for the hero chart', () => {
    const wrapper = mountCard({ selected: true })

    expect(wrapper.classes()).toContain('selected')
    expect(wrapper.attributes('aria-pressed')).toBe('true')
  })

  it('shows New or a dash when there is no previous-period baseline', () => {
    expect(mountCard({ changeRate: null, current: 3 }).text()).toContain('New')
    expect(mountCard({ changeRate: null, current: 0 }).text()).toContain('—')
  })
})
