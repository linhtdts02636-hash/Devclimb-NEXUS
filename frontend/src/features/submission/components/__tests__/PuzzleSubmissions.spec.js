// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  getPuzzleSubmissions: vi.fn(),
}))

vi.mock('../../submissionApi', () => ({
  getPuzzleSubmissions: mocks.getPuzzleSubmissions,
}))

import PuzzleSubmissions from '../PuzzleSubmissions.vue'

describe('PuzzleSubmissions', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('hiển thị trạng thái rỗng khi chưa có bài nộp và phát sự kiện count', async () => {
    mocks.getPuzzleSubmissions.mockResolvedValue([])
    const wrapper = mount(PuzzleSubmissions, {
      props: { puzzleId: 7, authReady: Promise.resolve(true) },
    })
    await flushPromises()

    expect(mocks.getPuzzleSubmissions).toHaveBeenCalledWith(7)
    expect(wrapper.emitted('count')?.at(-1)).toEqual([0])
    expect(wrapper.text()).toContain('No submissions')
  })

  it('hiển thị danh sách bài nộp và tải lại khi có latestSubmission', async () => {
    mocks.getPuzzleSubmissions
      .mockResolvedValueOnce([{ status: 'ACCEPTED', time: 12, createdAt: '2026-11-23T06:40:00Z', code: 'pass' }])
      .mockResolvedValueOnce([
        { status: 'ACCEPTED', time: 10, createdAt: '2026-11-23T06:41:00Z', code: 'return 1' },
        { status: 'ACCEPTED', time: 12, createdAt: '2026-11-23T06:40:00Z', code: 'pass' },
      ])

    const wrapper = mount(PuzzleSubmissions, {
      props: { puzzleId: 7, authReady: Promise.resolve(true) },
    })
    await flushPromises()
    expect(wrapper.emitted('count')?.at(-1)).toEqual([1])

    await wrapper.setProps({ latestSubmission: { submissionId: 99 } })
    await flushPromises()
    expect(wrapper.emitted('count')?.at(-1)).toEqual([2])
  })

  it('hiển thị lỗi và cho phép thử lại khi tải thất bại', async () => {
    mocks.getPuzzleSubmissions.mockRejectedValueOnce({ response: { data: { message: 'Load failed.' } } })
    const wrapper = mount(PuzzleSubmissions, {
      props: { puzzleId: 7, authReady: Promise.resolve(true) },
    })
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toContain('Load failed.')
  })
})
