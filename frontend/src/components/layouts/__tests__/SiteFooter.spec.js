// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('gsap', () => ({
  gsap: { registerPlugin: vi.fn() },
}))

vi.mock('gsap/ScrollTrigger', () => ({
  ScrollTrigger: { create: vi.fn() },
}))

import SiteFooter from '../SiteFooter.vue'

describe('SiteFooter', () => {
  beforeEach(() => {
    window.matchMedia = vi.fn(() => ({ matches: false }))
    Object.defineProperty(document, 'fonts', {
      configurable: true,
      value: { ready: new Promise(() => {}) },
    })
  })

  it('hiển thị đúng liên kết điều hướng và bỏ cột Help cùng liên kết FAQ', () => {
    const wrapper = mount(SiteFooter, {
      global: {
        stubs: {
          AppLogo: { template: '<a class="logo-stub" />' },
          RouterLink: {
            props: ['to'],
            template: '<a :href="typeof to === \'string\' ? to : `${to.path}${to.hash || \'\'}`"><slot /></a>',
          },
        },
      },
    })

    const headings = wrapper.findAll('h3').map((h) => h.text())
    expect(headings).toEqual(['Navigation', 'Project'])
    expect(wrapper.text()).not.toContain('Help')
    expect(wrapper.text()).not.toContain('FAQ')

    const hrefs = wrapper.findAll('a:not(.logo-stub)').map((a) => a.attributes('href'))
    expect(hrefs).toEqual([
      '/home',
      '/puzzles',
      '/contests',
      '/explore/communities',
      '/people',
      '/announcements',
      '/login',
    ])
  })
})
