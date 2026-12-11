// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  fetchMyWarnings: vi.fn(),
}))

vi.mock('../../communityApi', () => ({
  fetchMyWarnings: mocks.fetchMyWarnings,
}))

import MyWarnings from '../MyWarnings.vue'

describe('MyWarnings', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('ẩn hoàn toàn khi không có cảnh cáo hoặc tải thất bại', async () => {
    mocks.fetchMyWarnings.mockResolvedValueOnce([])
    const wrapper = mount(MyWarnings, { props: { communityName: 'algo' } })
    await flushPromises()
    expect(wrapper.find('section').exists()).toBe(false)

    mocks.fetchMyWarnings.mockRejectedValueOnce(new Error('network'))
    await wrapper.setProps({ communityName: 'other' })
    await flushPromises()
    expect(wrapper.find('section').exists()).toBe(false)
  })

  it('hiển thị danh sách cảnh cáo kèm người cảnh cáo và tiêu đề bài viết', async () => {
    mocks.fetchMyWarnings.mockResolvedValue([
      {
        id: 1,
        content: 'Please stay on topic.',
        warnerName: 'ModAlice',
        postTitle: 'Off-topic rant',
        endDate: '2026-12-31T00:00:00Z',
      },
    ])

    const wrapper = mount(MyWarnings, { props: { communityName: 'algo' } })
    await flushPromises()

    expect(wrapper.text()).toContain('Please stay on topic.')
    expect(wrapper.text()).toContain('ModAlice')
    expect(wrapper.text()).toContain('Off-topic rant')
  })
})
