import { beforeEach, describe, expect, it, vi } from 'vitest'

const get = vi.fn()
vi.mock('../../../config/apiClient', () => ({ apiClient: { get } }))

describe('exploreCommunities', () => {
  beforeEach(() => get.mockReset().mockResolvedValue({ data: { items: [] } }))

  it('sends each tag as its own ctag param so a comma stays inside the tag', async () => {
    const { exploreCommunities } = await import('../communityApi')
    await exploreCommunities({ query: 'code', tags: ['a,b', 'c'], sort: 'newest', page: 2, size: 12 })
    const params = get.mock.calls[0][1].params
    expect(params.getAll('ctag')).toEqual(['a,b', 'c'])
    expect(params.get('q')).toBe('code')
    expect(params.get('sort')).toBe('newest')
    expect(params.get('page')).toBe('2')
  })

  it('omits q and ctag when empty', async () => {
    const { exploreCommunities } = await import('../communityApi')
    await exploreCommunities({})
    const params = get.mock.calls[0][1].params
    expect(params.has('q')).toBe(false)
    expect(params.has('ctag')).toBe(false)
  })
})
