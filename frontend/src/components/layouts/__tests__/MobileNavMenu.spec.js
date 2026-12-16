// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import MobileNavMenu from '../MobileNavMenu.vue'

vi.mock('../../../features/community/components/CommunitySidebar.vue', () => ({
  default: { template: '<div data-test="communities" />' },
}))

const links = [
  { label: 'Puzzles', to: '/puzzles' },
  { label: 'Contests', to: '/contests' },
]

async function mountMenu(props = {}) {
  const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }] })
  router.push('/')
  await router.isReady()
  return mount(MobileNavMenu, { props: { links, ...props }, global: { plugins: [router] }, attachTo: document.body })
}

describe('MobileNavMenu', () => {
  it('stays closed until the button is pressed, then lists the links', async () => {
    const wrapper = await mountMenu()
    expect(wrapper.find('[data-test=mobile-nav-panel]').exists()).toBe(false)

    await wrapper.get('[data-test=mobile-nav-button]').trigger('click')

    expect(wrapper.findAll('.mobile-nav__links a').map((link) => link.text())).toEqual(['Puzzles', 'Contests'])
    wrapper.unmount()
  })

  it('shows the communities list only when asked', async () => {
    const wrapper = await mountMenu({ showCommunities: true })
    await wrapper.get('[data-test=mobile-nav-button]').trigger('click')

    expect(wrapper.find('[data-test=communities]').exists()).toBe(true)
    wrapper.unmount()
  })

  it('closes on Escape', async () => {
    const wrapper = await mountMenu()
    await wrapper.get('[data-test=mobile-nav-button]').trigger('click')

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()

    expect(wrapper.find('[data-test=mobile-nav-panel]').exists()).toBe(false)
    wrapper.unmount()
  })
})
