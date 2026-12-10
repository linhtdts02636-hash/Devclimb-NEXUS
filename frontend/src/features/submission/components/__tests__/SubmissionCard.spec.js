// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import SubmissionCard from '../SubmissionCard.vue'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('SubmissionCard', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders status, runtime, and toggles + copies code', async () => {
    const writeText = vi.fn().mockResolvedValue()
    Object.assign(navigator, { clipboard: { writeText } })

    const wrapper = mount(SubmissionCard, {
      props: {
        submission: {
          status: 'ACCEPTED',
          time: 18,
          submittedAt: '2026-11-23T06:40:00Z',
          code: 'def solve():\n    return 42',
        },
      },
    })

    expect(wrapper.text()).toContain('Accepted')
    expect(wrapper.text()).toContain('18 ms')
    expect(wrapper.text()).toContain('2 lines')
    expect(wrapper.find('pre.submission-code').exists()).toBe(false)

    await wrapper.find('.submission-code-toggle').trigger('click')
    expect(wrapper.find('pre.submission-code').text()).toBe('def solve():\n    return 42')

    await wrapper.find('.submission-copy-btn').trigger('click')
    expect(writeText).toHaveBeenCalledWith('def solve():\n    return 42')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders dash runtime and empty code notice when code is missing', () => {
    const wrapper = mount(SubmissionCard, {
      props: {
        submission: {
          status: 'TIME_LIMIT',
          time: null,
          submittedAt: '2026-11-23T06:40:00Z',
          code: '',
        },
      },
    })

    expect(wrapper.text()).toContain('Time Limit')
    expect(wrapper.text()).toContain('—')
    expect(wrapper.text()).toContain('No source code recorded.')
  })
})
