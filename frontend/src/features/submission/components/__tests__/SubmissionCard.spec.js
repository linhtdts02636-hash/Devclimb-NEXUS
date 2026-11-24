// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import SubmissionCard from '../SubmissionCard.vue'

describe('SubmissionCard', () => {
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
