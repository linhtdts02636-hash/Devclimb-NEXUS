// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import HomeFeedCard from '../components/HomeFeedCard.vue'

const globalStubs = { stubs: { RouterLink: { template: '<a><slot /></a>' } } }

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('HomeFeedCard', () => {
  const puzzleItem = {
    id: 'p1',
    puzzleId: 1,
    type: 'puzzle',
    title: 'Longest Consecutive Sequence',
    diff: 'med',
    tags: ['hash set', 'array'],
    acc: '38%',
    friends: ['LC', 'MT'],
    fcount: 2,
  }

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('hiển thị puzzle bằng PuzzleCard thật', () => {
    const wrapper = mount(HomeFeedCard, {
      props: { item: puzzleItem },
      global: globalStubs,
    })

    expect(wrapper.find('.puzzle-card').exists()).toBe(true)
    expect(wrapper.text()).toContain('Longest Consecutive Sequence')
    expect(wrapper.text()).toContain('Medium')
    expect(wrapper.text()).toContain('38% acceptance')
    expect(wrapper.text()).toContain('2 people you follow solved this')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('hiển thị bài viết bằng PostCard thật', () => {
    const wrapper = mount(HomeFeedCard, {
      props: {
        item: {
          id: 's1',
          type: 'post',
          comm: 'fpt-algo-club',
          chan: '#editorials',
          author: 'hung.dev',
          ago: '3 h',
          title: 'Round 12 editorial',
          body: 'Bucketing neighbours by wildcard pattern is faster.',
          tags: ['editorial'],
          likes: 42,
          comments: 9,
        },
      },
      global: globalStubs,
    })

    expect(wrapper.find('.post').exists()).toBe(true)
    expect(wrapper.text()).toContain('Round 12 editorial')
    expect(wrapper.text()).toContain('hung.dev')
    expect(wrapper.text()).toContain('42')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('phát sự kiện theo dõi cho thẻ gợi ý người dùng', async () => {
    const wrapper = mount(HomeFeedCard, {
      props: {
        item: {
          id: 'u1',
          type: 'people',
          people: [{ initials: 'LC', handle: 'linh_cp', meta: '498 pts' }],
        },
      },
      global: globalStubs,
    })

    await wrapper.find('.people-card__follow').trigger('click')
    expect(wrapper.emitted('toggle-follow')).toEqual([['linh_cp']])
  })
})
