// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import HomeFeedCard from '../components/HomeFeedCard.vue'

describe('HomeFeedCard', () => {
  const puzzleItem = {
    id: 'p1',
    puzzleId: 1,
    type: 'puzzle',
    title: 'Longest Consecutive Sequence',
    diff: 'med',
    tags: ['hash set', 'array'],
    acc: '38%',
    reason: 'You solved 3 hash map puzzles this week',
    friends: ['LC', 'MT'],
    fcount: 2,
    score: [
      ['topic match', 0.41],
      ['community', 0.22],
    ],
  }

  it('hiển thị thẻ puzzle với nhãn puzzle và mở rộng bảng Why this?', async () => {
    const wrapper = mount(HomeFeedCard, {
      props: { item: puzzleItem, isWhyOpen: false },
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })

    expect(wrapper.text()).toContain('recommended puzzle')
    expect(wrapper.text()).toContain('Longest Consecutive Sequence')
    expect(wrapper.text().toLowerCase()).not.toContain('problem')

    await wrapper.find('.whyb').trigger('click')
    expect(wrapper.emitted('toggle-why')).toEqual([['p1']])

    await wrapper.setProps({ isWhyOpen: true })
    expect(wrapper.find('.score').exists()).toBe(true)
    expect(wrapper.text()).toContain('0.63')
  })

  it('hiển thị trạng thái đã ẩn kèm nút Undo khi isHidden = true', async () => {
    const wrapper = mount(HomeFeedCard, {
      props: { item: puzzleItem, isHidden: true },
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })

    expect(wrapper.text()).toContain('Hidden. You will see less like this.')
    await wrapper.find('button').trigger('click')
    expect(wrapper.emitted('undo-hide')).toEqual([['p1']])
  })
})
