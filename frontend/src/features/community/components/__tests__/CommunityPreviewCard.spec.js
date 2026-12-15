// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import CommunityPreviewCard from '../CommunityPreviewCard.vue'

describe('CommunityPreviewCard', () => {
  it('hiện tên, mô tả, tag, số thành viên và ngày thành lập', () => {
    const wrapper = mount(CommunityPreviewCard, {
      props: { name: 'java-club', description: 'Học Java', tags: ['java', 'oop'], memberCount: 5, createdAt: '2025-03-10T00:00:00Z' },
    })
    expect(wrapper.text()).toContain('java-club')
    expect(wrapper.text()).toContain('Học Java')
    expect(wrapper.text()).toContain('5 Members')
    expect(wrapper.text()).toContain('Est. Mar 2025')
    expect(wrapper.findAll('.tags li').map((item) => item.text())).toEqual(['java', 'oop'])
  })

  it('chưa có ảnh thì hiện hai chữ cái đầu của tên', () => {
    const wrapper = mount(CommunityPreviewCard, { props: { name: 'java-club' } })
    expect(wrapper.find('.icon span').text()).toBe('ja')
    expect(wrapper.find('.icon img').exists()).toBe(false)
  })

  it('có ảnh thì dùng ảnh và banner xem trước', () => {
    const wrapper = mount(CommunityPreviewCard, { props: { name: 'a', imageUrl: 'http://x/i.png', bannerUrl: 'http://x/b.png' } })
    expect(wrapper.find('.icon img').attributes('src')).toBe('http://x/i.png')
    expect(wrapper.find('.banner').attributes('style')).toContain('http://x/b.png')
  })

  it('ẩn số thành viên và ngày khi thiếu dữ liệu', () => {
    const wrapper = mount(CommunityPreviewCard, { props: { name: 'a' } })
    expect(wrapper.find('.facts').exists()).toBe(false)
  })

  it('cộng đồng riêng tư hiện thẻ Private community thay cho thẻ đầy đủ', () => {
    const wrapper = mount(CommunityPreviewCard, { props: { name: 'secret', isPublic: false, description: 'ẩn' } })
    expect(wrapper.text()).toContain('Private community')
    expect(wrapper.text()).toContain('Only members can see this community')
    expect(wrapper.text()).not.toContain('secret')
  })
})
