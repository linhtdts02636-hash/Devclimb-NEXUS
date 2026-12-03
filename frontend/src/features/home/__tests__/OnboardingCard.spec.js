// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import OnboardingCard from '../components/OnboardingCard.vue'

describe('OnboardingCard', () => {
  const baseProps = {
    onboarding: {
      step: 1,
      langs: [],
      level: 'beginner',
      d1: false,
      d2: false,
      d3: false,
      finished: false,
    },
    completedCount: 0,
    selectedLanguageLabels: [],
    selectedLevelLabel: 'just starting',
    suggestedCommunities: [{ abbr: 'JB', name: 'java-beginners', meta: '310 members · Java' }],
    joinedCommunities: {},
    joinedCommunityNames: [],
  }

  it('khóa nút Continue ở bước 1 khi chưa chọn ngôn ngữ nào', () => {
    const wrapper = mount(OnboardingCard, {
      props: baseProps,
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })

    const continueBtn = wrapper.find('button.btn.p')
    expect(continueBtn.attributes('disabled')).toBeDefined()
    expect(wrapper.text()).toContain('Pick at least one language to continue.')
  })

  it('phát sự kiện chọn ngôn ngữ và chuyển bước khi hợp lệ', async () => {
    const wrapper = mount(OnboardingCard, {
      props: {
        ...baseProps,
        onboarding: { ...baseProps.onboarding, langs: ['py'] },
        selectedLanguageLabels: ['Python'],
      },
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })

    await wrapper.find('input[value="js"]').trigger('change')
    expect(wrapper.emitted('toggle-language')).toEqual([['js']])

    await wrapper.find('button.btn.p').trigger('click')
    expect(wrapper.emitted('complete-step')).toEqual([[1]])
  })

  it('hiển thị nút Start puzzle ở bước 3 và không dùng từ problem', () => {
    const wrapper = mount(OnboardingCard, {
      props: {
        ...baseProps,
        onboarding: { ...baseProps.onboarding, step: 3, langs: ['py'], d1: true, d2: true },
        completedCount: 2,
      },
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })

    expect(wrapper.text()).toContain('Solve your first puzzle')
    expect(wrapper.text()).toContain('Start puzzle')
    expect(wrapper.text().toLowerCase()).not.toContain('problem')
  })
})
