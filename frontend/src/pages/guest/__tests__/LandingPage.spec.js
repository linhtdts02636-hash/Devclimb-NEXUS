// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  unmountAnimations: vi.fn(),
  mountLandingAnimations: vi.fn(),
  gsapFromTo: vi.fn(),
}))

vi.mock('gsap', () => ({
  gsap: {
    fromTo: mocks.gsapFromTo,
  },
}))

vi.mock('../landingAnimations', () => ({
  mountLandingAnimations: mocks.mountLandingAnimations,
}))

import LandingPage from '../LandingPage.vue'
import { useAuthStore } from '../../../stores/authStore'

describe('LandingPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
    mocks.mountLandingAnimations.mockReturnValue(mocks.unmountAnimations)
    setActivePinia(createPinia())
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  const globalStubs = {
    stubs: {
      GuestNavbar: { template: '<nav class="guest-navbar-stub" />' },
      UserNavbar: { template: '<nav class="user-navbar-stub" />' },
      SiteFooter: { template: '<footer class="site-footer-stub" />' },
      Avatar: { template: '<span class="avatar-stub" />' },
      PuzzleCard: { props: ['title'], template: '<article class="puzzle-card-stub">{{ title }}</article>' },
      ContestCard: { props: ['title'], template: '<article class="contest-card-stub">{{ title }}</article>' },
      PostCard: {
        props: ['post'],
        template: '<article class="post-card-stub"><span>{{ post.author?.name }}</span><h4>{{ post.title }}</h4></article>',
      },
      RouterLink: {
        props: ['to'],
        template: '<a :href="typeof to === \'string\' ? to : to?.path"><slot /></a>',
      },
    },
  }

  it('hiển thị đủ 6 mục, 10 thảo luận puzzle, 10 câu hỏi FAQ, header cộng đồng và không có nút điều khiển carousel', () => {
    const authStore = useAuthStore()
    authStore.initialize = vi.fn()

    const wrapper = mount(LandingPage, { global: globalStubs })
    const text = wrapper.text()

    expect(wrapper.find('.guest-navbar-stub').exists()).toBe(true)
    expect(text).toContain('Puzzle solving')
    expect(text).toContain('Submission evaluation')
    expect(text).toContain('Programming contests')
    expect(text).toContain('Community management')
    expect(text).toContain('Community discussions')
    expect(text).toContain('Frequently asked questions')
    expect(wrapper.findAll('#faq .qa')).toHaveLength(10)
    expect(wrapper.findAll('#bub span')).toHaveLength(10)

    // Đảm bảo không có nút điều khiển carousel và có dùng PuzzleCard, ContestCard, PostCard.
    expect(wrapper.find('.carousel-bar').exists()).toBe(false)
    expect(wrapper.find('#solve .puzzle-carousel .puzzle-card-stub').exists()).toBe(true)
    expect(wrapper.find('#compete .bento .contest-carousel-card .contest-card-stub').exists()).toBe(true)
    expect(wrapper.find('#communities .cm-banner').exists()).toBe(true)
    expect(wrapper.find('#communities .cm-header .avatar-stub').exists()).toBe(true)
    expect(wrapper.find('#posts .posts-carousel .post-card-stub').exists()).toBe(true)

    // Đảm bảo không còn nhãn sample data và không dùng từ "problem".
    expect(text.toLowerCase()).not.toContain('sample data')
    expect(text.toLowerCase()).not.toContain('example communities')
    expect(text.toLowerCase()).not.toContain('problem')

    // Kiểm tra các liên kết điều hướng tới trang thực tế.
    expect(wrapper.find('a.announce').attributes('href')).toBe('/communities')
    expect(wrapper.find('#communities a.link').attributes('href')).toBe('/communities')
    expect(wrapper.find('#ready a.btn:not(.p)').attributes('href')).toBe('/communities')
  })

  it('tự động chuyển slide bằng GSAP và quay về index 0 khi hết danh sách', async () => {
    const authStore = useAuthStore()
    authStore.initialize = vi.fn()

    const wrapper = mount(LandingPage, { global: globalStubs })

    expect(wrapper.find('#solve .puzzle-card-stub').text()).toBe('Two Sum')
    expect(wrapper.find('#compete .contest-card-stub').text()).toBe('Weekly Round 12')
    expect(wrapper.find('#posts .post-card-stub h4').text()).toBe("What's your approach to solving graph puzzles?")

    // Sau 4 giây: chuyển sang slide thứ 2 và gọi GSAP fromTo.
    vi.advanceTimersByTime(4000)
    await flushPromises()
    expect(wrapper.find('#solve .puzzle-card-stub').text()).toBe('Merge Intervals')
    expect(wrapper.find('#compete .contest-card-stub').text()).toBe('SD21304 Mid-term Lab')
    expect(wrapper.find('#posts .post-card-stub h4').text()).toBe("Has anyone figured out this week's assignment?")
    expect(mocks.gsapFromTo).toHaveBeenCalled()

    // Quay về index 0 khi hết vòng (contest có 3 mục -> sau thêm 2 lần 4 giây).
    vi.advanceTimersByTime(8000)
    await flushPromises()
    expect(wrapper.find('#compete .contest-card-stub').text()).toBe('Weekly Round 12')
  })

  it('hiển thị UserNavbar khi đã đăng nhập và dọn animation khi unmount', () => {
    const authStore = useAuthStore()
    authStore.initialize = vi.fn()
    authStore.status = 'authenticated'

    const wrapper = mount(LandingPage, { global: globalStubs })

    expect(wrapper.find('.user-navbar-stub').exists()).toBe(true)
    expect(wrapper.find('.guest-navbar-stub').exists()).toBe(false)
    expect(mocks.mountLandingAnimations).toHaveBeenCalledTimes(1)

    wrapper.unmount()
    expect(mocks.unmountAnimations).toHaveBeenCalledTimes(1)
  })
})
