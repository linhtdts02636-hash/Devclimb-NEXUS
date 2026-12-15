// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import CommunityHeaderActions from '../CommunityHeaderActions.vue'

function mountActions(membership) {
  return mount(CommunityHeaderActions, {
    props: { community: { name: 'java', isPublic: true, membership } },
    attachTo: document.body,
    global: {
      stubs: {
        SubscribeBellButton: true,
        RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' },
      },
    },
  })
}

// Kiểm thử header cộng đồng: nút Settings nằm trong menu ba chấm, không còn nhãn Owner hay nút bánh răng riêng.
describe('CommunityHeaderActions', () => {
  it('chủ cộng đồng: không có nhãn Owner, menu ba chấm có Settings trỏ đến trang cài đặt', () => {
    const wrapper = mountActions({ isMember: true, isOwner: true })

    expect(wrapper.text()).not.toContain('Owner')
    expect(wrapper.find('a[aria-label="Community settings"]').exists()).toBe(false)
    const settings = wrapper.find('.menu a')
    expect(settings.text()).toBe('Settings')
    expect(settings.attributes('href')).toBe('/community/java/settings')
    wrapper.unmount()
  })

  it('thành viên thường: menu không có Settings, vẫn có Report community', () => {
    const wrapper = mountActions({ isMember: true, isOwner: false })

    expect(wrapper.find('.menu a').exists()).toBe(false)
    expect(wrapper.text()).toContain('Report community')
    expect(wrapper.text()).toContain('Joined')
    wrapper.unmount()
  })
})
