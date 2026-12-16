// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import UserMenu from '../user/UserMenu.vue'

const profile = { id: 7, name: 'An', imageUrl: '' }

function mountMenu() {
  return mount(UserMenu, {
    props: { profile },
    attachTo: document.body,
    global: { stubs: { RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' }, Avatar: true } },
  })
}

// Kiểm thử menu avatar: mở/đóng, các mục Profile/Settings/Log out.
describe('UserMenu', () => {
  it('ẩn menu lúc đầu và mở khi bấm avatar', async () => {
    const wrapper = mountMenu()
    expect(wrapper.find('[data-test="user-menu-panel"]').isVisible()).toBe(false)

    await wrapper.find('[data-test="user-menu-trigger"]').trigger('click')

    expect(wrapper.find('[data-test="user-menu-panel"]').isVisible()).toBe(true)
    const links = wrapper.findAll('a').map((link) => link.attributes('href'))
    expect(links).toEqual(['/user/7', '/settings'])
    wrapper.unmount()
  })

  it('phát sự kiện logout và đóng menu khi bấm Log out', async () => {
    const wrapper = mountMenu()
    await wrapper.find('[data-test="user-menu-trigger"]').trigger('click')

    await wrapper.find('[data-test="user-menu-logout"]').trigger('click')

    expect(wrapper.emitted('logout')).toHaveLength(1)
    expect(wrapper.find('[data-test="user-menu-panel"]').isVisible()).toBe(false)
    wrapper.unmount()
  })

  it('đóng menu khi bấm ra ngoài hoặc nhấn Escape', async () => {
    const wrapper = mountMenu()
    await wrapper.find('[data-test="user-menu-trigger"]').trigger('click')
    document.body.click()
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-test="user-menu-panel"]').isVisible()).toBe(false)

    await wrapper.find('[data-test="user-menu-trigger"]').trigger('click')
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-test="user-menu-panel"]').isVisible()).toBe(false)
    wrapper.unmount()
  })
})
