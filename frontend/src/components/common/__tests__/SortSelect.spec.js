// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SortSelect from '../SortSelect.vue'

const OPTIONS = [
  { value: 'members', label: 'Most members' },
  { value: 'newest', label: 'Newest' },
  { value: 'name', label: 'Name A to Z' },
]

function mountSelect() {
  return mount(SortSelect, { props: { modelValue: 'members', options: OPTIONS, label: 'Sort' }, attachTo: document.body })
}

describe('SortSelect', () => {
  it('opens on click and picks an option', async () => {
    const wrapper = mountSelect()
    await wrapper.get('button').trigger('click')
    expect(wrapper.findAll('[role=option]')).toHaveLength(3)
    await wrapper.findAll('[role=option]')[1].trigger('click')
    expect(wrapper.emitted('update:modelValue')[0]).toEqual(['newest'])
    expect(wrapper.find('[role=listbox]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('moves with arrows and chooses with Enter', async () => {
    const wrapper = mountSelect()
    await wrapper.get('button').trigger('click')
    const list = wrapper.get('[role=listbox]')
    await list.trigger('keydown', { key: 'ArrowDown' })
    await list.trigger('keydown', { key: 'Enter' })
    expect(wrapper.emitted('update:modelValue')[0]).toEqual(['newest'])
    wrapper.unmount()
  })

  it('closes on Tab without blocking the browser focus move', async () => {
    const wrapper = mountSelect()
    await wrapper.get('button').trigger('click')
    const event = new KeyboardEvent('keydown', { key: 'Tab', cancelable: true, bubbles: true })
    wrapper.get('[role=listbox]').element.dispatchEvent(event)
    await wrapper.vm.$nextTick()
    expect(event.defaultPrevented).toBe(false)
    expect(wrapper.find('[role=listbox]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('closes on Escape', async () => {
    const wrapper = mountSelect()
    await wrapper.get('button').trigger('click')
    await wrapper.get('[role=listbox]').trigger('keydown', { key: 'Escape' })
    expect(wrapper.find('[role=listbox]').exists()).toBe(false)
    wrapper.unmount()
  })
})
