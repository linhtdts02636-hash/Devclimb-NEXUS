// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SkeletonCard from '../SkeletonCard.vue'

describe('SkeletonCard', () => {
  it('vẽ khung xương ẩn khỏi trình đọc màn hình, có phần hero và chân thẻ', () => {
    const wrapper = mount(SkeletonCard)

    expect(wrapper.attributes('aria-hidden')).toBe('true')
    expect(wrapper.find('.skeleton-hero').exists()).toBe(true)
    expect(wrapper.find('.skeleton-foot').exists()).toBe(true)
  })

  it('cho nơi dùng thêm class để chỉnh kích thước', () => {
    const wrapper = mount(SkeletonCard, { attrs: { class: 'custom' } })

    expect(wrapper.classes()).toContain('custom')
  })
})
