// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  routePath: '/',
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ path: mocks.routePath }),
}))

import GuestNavbar from '../GuestNavbar.vue'

describe('GuestNavbar', () => {
  beforeEach(() => {
    mocks.routePath = '/'
  })

  const mountNavbar = () =>
    mount(GuestNavbar, {
      global: {
        stubs: {
          AppLogo: { template: '<a class="logo-stub" />' },
          AnnouncementRibbon: { template: '<div class="ribbon-stub" />' },
          RouterLink: {
            props: ['to'],
            template: '<a :href="to"><slot /></a>',
          },
        },
      },
    })

  it('chỉ giữ logo, nút Get started và ribbon; bỏ toàn bộ links, search, theme toggle và nút Log in', () => {
    const wrapper = mountNavbar()

    expect(wrapper.find('.logo-stub').exists()).toBe(true)
    expect(wrapper.find('.ribbon-stub').exists()).toBe(true)
    expect(wrapper.find('ul.links').exists()).toBe(false)
    expect(wrapper.find('input').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('Log in')
    expect(wrapper.text()).toContain('Get started')
    expect(wrapper.find('.actions a').attributes('href')).toBe('/login')
  })

  it('ẩn nút Get started khi đang ở trang /login', () => {
    mocks.routePath = '/login'
    const wrapper = mountNavbar()

    expect(wrapper.find('.actions a').exists()).toBe(false)
  })
})
