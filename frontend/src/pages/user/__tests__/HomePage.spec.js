// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import HomePage from '../HomePage.vue'

describe('HomePage', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav class="user-navbar-stub" />' },
      RouterLink: { template: '<a><slot /></a>' },
      PuzzleCard: { props: ['title'], template: '<article class="puzzle-card-stub">{{ title }}</article>' },
      PostCard: { props: ['post'], template: '<article class="post-stub">{{ post.title }}</article>' },
      ContestCard: { props: ['title'], template: '<article class="challenge-card-stub">{{ title }}</article>' },
      CommunityCard: { props: ['name'], template: '<article class="community-card-stub">{{ name }}</article>' },
    },
  }

  it('hiển thị thẻ onboarding cho người dùng mới và chuyển được sang chế độ Returning', async () => {
    const wrapper = mount(HomePage, { global: globalStubs })

    expect(wrapper.find('.onb').exists()).toBe(true)
    expect(wrapper.text()).toContain('Welcome to DevClimb')

    // Bấm nút preview "Returning" để chuyển sang giao diện feed đầy đủ.
    const previewButtons = wrapper.findAll('.prev button')
    await previewButtons[1].trigger('click')

    expect(wrapper.find('.onb').exists()).toBe(false)
    expect(wrapper.findAll('.ftab').map((b) => b.text())).toEqual([
      'For you',
      'Puzzles',
      'Posts',
      'Contests',
      'People',
    ])
  })

  it('dùng card thật và đặt contest, community trong carousel', () => {
    localStorage.setItem('dc-home-mode', 'returning')
    const wrapper = mount(HomePage, { global: globalStubs })

    expect(wrapper.findAll('.puzzle-card-stub').length).toBeGreaterThan(0)
    expect(wrapper.findAll('.post-stub').length).toBeGreaterThan(0)
    expect(wrapper.findAll('.challenge-card-stub').length).toBeGreaterThan(1)
    expect(wrapper.findAll('.community-card-stub').length).toBeGreaterThan(0)
  })

  it('lọc feed theo tab Puzzles và hỗ trợ phím mũi tên giữa các tab', async () => {
    localStorage.setItem('dc-home-mode', 'returning')
    const wrapper = mount(HomePage, { global: globalStubs })

    const tabs = wrapper.findAll('.ftab')
    await tabs[0].trigger('keydown', { key: 'ArrowRight' })

    expect(tabs[1].attributes('aria-selected')).toBe('true')
    expect(wrapper.findAll('.puzzle-card-stub').length).toBeGreaterThan(0)
    expect(wrapper.findAll('.post-stub')).toHaveLength(0)
    expect(wrapper.findAll('.challenge-card-stub')).toHaveLength(0)
  })
})
