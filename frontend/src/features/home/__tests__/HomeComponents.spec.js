// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ClearGlassBreakdown from '../components/ClearGlassBreakdown.vue'
import CommunityCarousel from '../components/CommunityCarousel.vue'
import HomeGreeting from '../components/HomeGreeting.vue'
import HomeRightRail from '../components/HomeRightRail.vue'
import UserCarousel from '../components/UserCarousel.vue'

// Kiểm thử các component giao diện trang Home (LI-UI-04).
describe('Home UI components', () => {
  const routerStub = {
    RouterLink: { props: ['to'], template: '<a><slot /></a>' },
  }

  it('ClearGlassBreakdown hiển thị công thức chuẩn hóa và đóng/mở chi tiết', async () => {
    const traceEntry = {
      rank: 2,
      score: 0.75,
      u: 0.5,
      k: 0.39685,
      seed: 's1',
      candidateCount: 10,
      weightTotal: 150,
      features: [
        {
          key: 'likes',
          label: 'Likes',
          method: 'logNorm',
          formula: 'log1p(5) / log1p(10) × (35 / 150)',
          rawDisplay: '5 / max 10',
          weight: 0.2333,
          raw: 5,
          normalized: 0.75,
          weighted: 0.175,
        },
      ],
    }

    const wrapper = mount(ClearGlassBreakdown, {
      props: { itemType: 'post', itemId: 10, traceEntry },
    })

    expect(wrapper.text()).toContain('0.7500')
    await wrapper.find('button').trigger('click')
    expect(wrapper.text()).toContain('Likes')
    expect(wrapper.text()).toContain('log1p(5) / log1p(10)')
  })

  it('CommunityCarousel và UserCarousel phát sự kiện toggle-join / toggle-follow', async () => {
    const commWrapper = mount(CommunityCarousel, {
      props: {
        communities: [{ id: 1, name: 'algo', memberCount: 12, shoutout: 'Hi' }],
        joinedCommunities: { algo: false },
      },
      global: { stubs: { ...routerStub, Avatar: { template: '<span />' } } },
    })

    await commWrapper.find('button.vertical-card__action').trigger('click')
    expect(commWrapper.emitted('toggle-join')?.[0]?.[0]?.name).toBe('algo')

    const userWrapper = mount(UserCarousel, {
      props: {
        users: [{ id: 2, name: 'linh', followerCount: 5, solvedCount: 9, followsViewer: true }],
        followedUserIds: { 2: false },
      },
      global: { stubs: { ...routerStub, Avatar: { template: '<span />' } } },
    })

    expect(userWrapper.text()).toContain('5 followers')
    await userWrapper.find('button.vertical-card__action').trigger('click')
    expect(userWrapper.emitted('toggle-follow')?.[0]?.[0]?.id).toBe(2)
  })

  it('HomeRightRail hiển thị nhãn 7 ngày và HomeGreeting hiển thị tên người dùng', () => {
    const rail = mount(HomeRightRail, {
      props: {
        upcomingContests: [],
        trendingPuzzleTags: [{ label: 'dp', count: 6 }],
        trendingPostTags: [{ label: 'java', count: 4 }],
      },
      global: {
        stubs: {
          MinimizedContestCard: { template: '<div />' },
          TagList: { props: ['title', 'tags'], template: '<div><h4>{{ title }}</h4><span>{{ tags.length }}</span></div>' },
        },
      },
    })

    expect(rail.text()).toContain('Trending puzzle tags this week')
    expect(rail.text()).toContain('Trending post tags this week')

    const greeting = mount(HomeGreeting, {
      props: { displayName: 'Linh', messages: ['Keep climbing!'] },
    })
    expect(greeting.text()).toContain('Linh')
    expect(greeting.text()).toContain('Keep climbing!')
  })
})
