// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

vi.mock('../../../notification/notificationApi', () => ({
  fetchCommunitySubscription: vi.fn().mockResolvedValue(false),
  setCommunitySubscription: vi.fn().mockResolvedValue(true),
}))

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

  it('thành viên thường: menu không có Settings, vẫn có Report community và nút Leave community trực tiếp', async () => {
    const wrapper = mountActions({ isMember: true, isOwner: false })

    expect(wrapper.find('.menu a').exists()).toBe(false)
    expect(wrapper.text()).toContain('Report community')
    expect(wrapper.text()).not.toContain('Joined')

    const leaveButton = wrapper.find('.actions .pill.leave')
    expect(leaveButton.exists()).toBe(true)
    expect(leaveButton.text()).toBe('Leave community')
    await leaveButton.trigger('click')
    expect(wrapper.emitted('leave')).toHaveLength(1)
    wrapper.unmount()
  })

  it('hiển thị nút chuông thông báo bên cạnh các nút pill trên header cộng đồng', async () => {
    const wrapper = mount(CommunityHeaderActions, {
      props: { community: { name: 'java', isPublic: true, membership: { isMember: true, isOwner: false } } },
      global: {
        stubs: {
          RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' },
        },
      },
    })
    await flushPromises()

    expect(wrapper.find('.actions .bell').exists()).toBe(true)
    expect(wrapper.find('.actions .pill.leave').exists()).toBe(true)
    expect(wrapper.find('.actions .pill.icon').exists()).toBe(true)
    wrapper.unmount()
  })
})
