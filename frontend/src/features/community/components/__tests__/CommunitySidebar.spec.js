// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import CommunitySidebar from '../CommunitySidebar.vue'

const mocks = vi.hoisted(() => ({
  fetchFollowingUsers: vi.fn(),
  fetchMyCommunities: vi.fn(),
  fetchCommunitiesByIds: vi.fn(),
}))

vi.mock('../../../user/userApi', () => ({ fetchFollowingUsers: mocks.fetchFollowingUsers }))
vi.mock('../../communityApi', () => ({
  fetchMyCommunities: mocks.fetchMyCommunities,
  fetchCommunitiesByIds: mocks.fetchCommunitiesByIds,
}))

function mountSidebar() {
  return mount(CommunitySidebar, {
    global: { stubs: { RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' }, Avatar: true } },
  })
}

// Kiểm thử sidebar: mục Following thay cho Resources.
describe('CommunitySidebar Following', () => {
  beforeEach(() => {
    localStorage.clear()
    mocks.fetchMyCommunities.mockResolvedValue([])
    mocks.fetchCommunitiesByIds.mockResolvedValue([])
  })

  it('hiện người đang theo dõi, trỏ về trang profile, và không còn Resources', async () => {
    mocks.fetchFollowingUsers.mockResolvedValue([{ id: 5, name: 'Bob', imageUrl: null }])
    const wrapper = mountSidebar()
    await flushPromises()

    expect(wrapper.text()).toContain('Following')
    expect(wrapper.text()).toContain('Bob')
    expect(wrapper.find('a[href="/user/5"]').exists()).toBe(true)
    expect(wrapper.text()).not.toContain('Resources')
  })

  it('hiện thông báo trống khi chưa theo dõi ai và khi gọi API lỗi', async () => {
    mocks.fetchFollowingUsers.mockRejectedValue(new Error('network'))
    const wrapper = mountSidebar()
    await flushPromises()

    expect(wrapper.text()).toContain('You are not following anyone yet.')
  })
})
