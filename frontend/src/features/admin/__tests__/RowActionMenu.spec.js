// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import RowActionMenu from '../components/RowActionMenu.vue'

const items = [
  { key: 'warn', label: 'Warn' },
  { key: 'ban', label: 'Ban', disabled: true },
  { key: 'delete', label: 'Delete', danger: true },
]

describe('RowActionMenu', () => {
  let wrapper

  afterEach(() => wrapper?.unmount())

  it('mở menu khi bấm nút ba chấm và phát key của mục được chọn', async () => {
    wrapper = mount(RowActionMenu, { props: { items }, attachTo: document.body })
    expect(document.body.querySelector('[data-test="row-menu"]')).toBeNull()

    await wrapper.get('[data-test="row-menu-button"]').trigger('click')
    const menu = document.body.querySelector('[data-test="row-menu"]')
    expect(menu).not.toBeNull()

    menu.querySelectorAll('button')[0].click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('select')).toEqual([['warn']])
    expect(document.body.querySelector('[data-test="row-menu"]')).toBeNull()
  })

  it('không phát sự kiện cho mục bị vô hiệu hoá', async () => {
    wrapper = mount(RowActionMenu, { props: { items }, attachTo: document.body })
    await wrapper.get('[data-test="row-menu-button"]').trigger('click')
    document.body.querySelectorAll('[data-test="row-menu"] button')[1].click()
    expect(wrapper.emitted('select')).toBeUndefined()
  })

  it('đóng menu khi nhấn Escape', async () => {
    wrapper = mount(RowActionMenu, { props: { items }, attachTo: document.body })
    await wrapper.get('[data-test="row-menu-button"]').trigger('click')
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()
    expect(document.body.querySelector('[data-test="row-menu"]')).toBeNull()
  })
})
