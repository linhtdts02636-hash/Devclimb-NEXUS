// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ExploreCommunityCard from '../ExploreCommunityCard.vue'

function mountCard(bannerUrl) {
  return mount(ExploreCommunityCard, {
    props: { community: { id: 1, name: 'algo', shoutout: '', bannerUrl, imageUrl: null, memberCount: 3, isPublic: true, isMember: false, tags: [] } },
    global: { stubs: { RouterLink: true, Avatar: true } },
  })
}

describe('ExploreCommunityCard banner', () => {
  it('uses the banner url as the background image', () => {
    const style = mountCard('https://cdn.example.com/banner.png').get('.banner').attributes('style')
    expect(style).toContain('https://cdn.example.com/banner.png')
  })

  it('falls back to a gradient without a banner', () => {
    expect(mountCard(null).get('.banner').attributes('style')).toContain('linear-gradient')
  })
})
