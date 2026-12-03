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

  it('lọc feed theo tab Puzzles và hỗ trợ phím mũi tên giữa các tab', async () => {
    localStorage.setItem('dc-home-mode', 'returning')
    const wrapper = mount(HomePage, { global: globalStubs })

    const tabs = wrapper.findAll('.ftab')
    await tabs[0].trigger('keydown', { key: 'ArrowRight' })

    expect(tabs[1].attributes('aria-selected')).toBe('true')
    const cardLabels = wrapper.findAll('article.item .k').map((el) => el.text())
    expect(cardLabels.length).toBeGreaterThan(0)
    expect(cardLabels.every((txt) => txt.includes('recommended puzzle'))).toBe(true)
  })
})
