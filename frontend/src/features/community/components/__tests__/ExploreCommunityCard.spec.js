// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ExploreCommunityCard from '../ExploreCommunityCard.vue'

function mountCard(bannerUrl, tags = []) {
  return mount(ExploreCommunityCard, {
    props: { community: { id: 1, name: 'algo', shoutout: '', bannerUrl, imageUrl: null, memberCount: 3, isPublic: true, isMember: false, tags } },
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

describe('ExploreCommunityCard tags', () => {
  it('shows at most three tags and folds the rest into a +N chip', () => {
    const card = mountCard(null, ['a', 'b', 'c', 'd', 'e'])
    expect(card.findAll('.tags li:not(.more)').map((item) => item.text())).toEqual(['a', 'b', 'c'])
    expect(card.get('.tags .more').text()).toBe('+2')
    expect(card.get('.tags .more').attributes('title')).toBe('d, e')
  })

  it('has no +N chip when all tags fit', () => {
    expect(mountCard(null, ['a', 'b']).find('.more').exists()).toBe(false)
  })
})
