// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  unmountAnimations: vi.fn(),
  mountLandingAnimations: vi.fn(),
  gsapTo: vi.fn(),
  gsapSet: vi.fn(),
}))

vi.mock('gsap', () => ({
  gsap: {
    to: mocks.gsapTo,
    set: mocks.gsapSet,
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

  it('hiển thị 6 mục landing, FAQ, nội dung cộng đồng và không có nút điều khiển carousel', () => {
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
    expect(wrapper.findAll('#faq .qa')).toHaveLength(9)

    // Đảm bảo không có nút điều khiển carousel và có dùng PuzzleCard, ContestCard, PostCard.
    expect(wrapper.find('.carousel-bar').exists()).toBe(false)
    expect(wrapper.find('#solve .puzzle-carousel .puzzle-card-stub').exists()).toBe(true)
    expect(wrapper.find('#compete .contest-carousel .contest-card-stub').exists()).toBe(true)
    expect(wrapper.find('#communities .cm-banner').exists()).toBe(true)
    expect(wrapper.find('#communities .cm-header').exists()).toBe(true)
    expect(wrapper.findAll('#posts .posts-carousel .carousel-item')).toHaveLength(5)

    // Đảm bảo không còn nhãn sample data và không dùng từ "problem".
    expect(text.toLowerCase()).not.toContain('sample data')
    expect(text.toLowerCase()).not.toContain('example communities')
    expect(text.toLowerCase()).not.toContain('problem')

    // Kiểm tra các liên kết điều hướng tới trang thực tế.
    expect(wrapper.find('a.announce').attributes('href')).toBe('/communities')
    expect(wrapper.find('#communities a.link').attributes('href')).toBe('/communities')
    expect(wrapper.find('#ready a.btn:not(.p)').attributes('href')).toBe('/communities')
  })

  it('tự động trượt carousel bằng GSAP và đặt lại khi hết một vòng', async () => {
    const authStore = useAuthStore()
    authStore.initialize = vi.fn()

    const wrapper = mount(LandingPage, { global: globalStubs })

    expect(wrapper.find('#solve .puzzle-card-stub').text()).toBe('Two Sum')
    expect(wrapper.find('#compete .contest-card-stub').text()).toBe('Weekly Round 12')
    expect(wrapper.find('#posts .post-card-stub h4').text()).toBe(
      "I've put together a collection of Java practice resources.",
    )

    // Sau một nhịp, track được trượt bằng GSAP thay vì thay nội dung các thẻ.
    vi.advanceTimersByTime(3500)
    await flushPromises()
    const puzzleTrack = wrapper.find('#solve .carousel-track').element
    const contestTrack = wrapper.find('#compete .contest-carousel .carousel-track').element
    const puzzleTween = mocks.gsapTo.mock.calls.find(([target]) => target === puzzleTrack)
    expect(puzzleTween[1].xPercent).toBeCloseTo(-100 / 6)
    expect(wrapper.findAll('#solve .puzzle-card-stub')).toHaveLength(6)

    vi.advanceTimersByTime(7000)
    await flushPromises()
    const contestTweens = mocks.gsapTo.mock.calls.filter(([target]) => target === contestTrack)
    expect(contestTweens).toHaveLength(3)
    expect(contestTweens[2][1].xPercent).toBe(-60)
    contestTweens[2][1].onComplete()
    expect(mocks.gsapSet).toHaveBeenCalledWith(contestTrack, { xPercent: 0 })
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
