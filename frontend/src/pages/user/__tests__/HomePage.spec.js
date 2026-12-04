// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import HomePage from '../HomePage.vue'

describe('HomePage recommendation prototype', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav class="user-navbar-stub" />' },
      CommunitySidebar: { template: '<nav class="community-sidebar-stub" />' },
      RouterLink: { template: '<a><slot /></a>' },
      PuzzleCard: { props: ['title'], template: '<article class="puzzle-card-stub">{{ title }}</article>' },
      PostCard: { props: ['post'], template: '<article class="post-stub">{{ post.title }}</article>' },
      CommunityCard: { props: ['name'], template: '<article class="community-card-stub">{{ name }}</article>' },
    },
  }

  it('renders the recommendation batch with the existing card components', () => {
    const wrapper = mount(HomePage, { global: globalStubs })

    // Kiểm tra thanh điều hướng trái dùng CommunitySidebar thay cho HomeLeftRail.
    expect(wrapper.find('.community-sidebar-stub').exists()).toBe(true)
    expect(wrapper.find('.side.l').exists()).toBe(false)
    expect(wrapper.findAll('.puzzle-card-stub').length).toBe(4)
    expect(wrapper.findAll('.post-stub').length).toBe(4)
    expect(wrapper.findAll('.community-card-stub').length).toBe(2)
    expect(wrapper.find('.people-card').exists()).toBe(true)
    expect(wrapper.findAll('.ftab').map((button) => button.text())).toEqual([
      'For you',
      'Puzzles',
      'Posts',
      'Contests',
      'People',
    ])
  })

  it('filters the recommendation batch by tab', async () => {
    const wrapper = mount(HomePage, { global: globalStubs })
    const tabs = wrapper.findAll('.ftab')

    await tabs[1].trigger('click')

    expect(tabs[1].attributes('aria-selected')).toBe('true')
    expect(wrapper.findAll('.puzzle-card-stub').length).toBe(4)
    expect(wrapper.findAll('.post-stub')).toHaveLength(0)
    expect(wrapper.findAll('.community-card-stub')).toHaveLength(0)
  })

  it('opens the clear-glass inspector', async () => {
    const wrapper = mount(HomePage, { global: globalStubs })
    const inspectorButton = wrapper.findAll('button').find((button) => button.text() === 'Clear glass')

    expect(inspectorButton).toBeTruthy()
    await inspectorButton.trigger('click')

    expect(wrapper.find('.glass').exists()).toBe(true)
    expect(wrapper.text()).toContain('Recommendation inspection')
  })
})
