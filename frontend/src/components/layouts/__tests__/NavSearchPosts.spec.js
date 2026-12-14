// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  push: vi.fn(),
  fetchPuzzles: vi.fn(),
  fetchTags: vi.fn(),
  fetchLanguages: vi.fn(),
  exploreCommunities: vi.fn(),
  fetchCommunityTags: vi.fn(),
  fetchContests: vi.fn(),
  searchUsers: vi.fn(),
  fetchPostTags: vi.fn(),
  searchPosts: vi.fn(),
}))

vi.mock('vue-router', () => ({ useRouter: () => ({ push: mocks.push }) }))
vi.mock('../../../features/puzzle/puzzleApi', () => ({
  fetchPuzzles: mocks.fetchPuzzles,
  fetchTags: mocks.fetchTags,
  fetchLanguages: mocks.fetchLanguages,
}))
vi.mock('../../../features/community/communityApi', () => ({ exploreCommunities: mocks.exploreCommunities }))
vi.mock('../../../features/community/communityTagApi', () => ({ fetchCommunityTags: mocks.fetchCommunityTags }))
vi.mock('../../../features/contest/contestApi', () => ({ fetchContests: mocks.fetchContests }))
vi.mock('../../../features/user/userApi', () => ({ searchUsers: mocks.searchUsers }))
vi.mock('../../../features/post/postApi', () => ({ fetchPostTags: mocks.fetchPostTags }))
vi.mock('../../../features/home/homeApi', () => ({ searchPosts: mocks.searchPosts }))

import NavSearch from '../NavSearch.vue'
import { useAuthStore } from '../../../stores/authStore'

const SEARCH_DELAY = 250

describe('NavSearch posts', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.clearAllMocks()
    window.localStorage.clear()
    setActivePinia(createPinia())
    useAuthStore().status = 'authenticated'
    mocks.fetchPuzzles.mockResolvedValue([])
    mocks.exploreCommunities.mockResolvedValue({ items: [] })
    mocks.fetchContests.mockResolvedValue({ contests: [] })
    mocks.searchUsers.mockResolvedValue([])
    mocks.searchPosts.mockResolvedValue({ posts: [], nextCursor: null })
    mocks.fetchPostTags.mockResolvedValue([])
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  async function typeInto(wrapper, value) {
    const input = wrapper.find('input')
    await input.setValue(value)
    // Con trỏ ở cuối chuỗi: jsdom không tự đặt selectionStart theo setValue.
    input.element.setSelectionRange(value.length, value.length)
    await input.trigger('keyup')
    await vi.advanceTimersByTimeAsync(SEARCH_DELAY)
    await flushPromises()
  }

  const options = (wrapper) => wrapper.findAll('[role="option"]')
  const optionWith = (wrapper, text) => options(wrapper).find((option) => option.text().includes(text))

  it('offers an "in Posts" entry that opens Home with the text as q', async () => {
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'binary search')
    await optionWith(wrapper, 'in Posts').trigger('click')

    expect(mocks.push).toHaveBeenCalledWith({ path: '/home', query: { q: 'binary search' } })
  })

  it('turns each tag: command into one tag param (a||b stays one OR group) and locks to the Posts catalog', async () => {
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'graph tag:Java tag:dp||greedy ')

    expect(optionWith(wrapper, 'in Puzzles')).toBeUndefined()
    expect(optionWith(wrapper, 'in Communities')).toBeUndefined()
    await optionWith(wrapper, 'in Posts').trigger('click')

    expect(mocks.push).toHaveBeenCalledWith({
      path: '/home',
      query: { q: 'graph', tag: ['java', 'dp||greedy'] },
    })
  })

  it('accepts spaces around || and drops the repeated command name inside one OR group', async () => {
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'tag:java || tag:Python tag:array ')
    await optionWith(wrapper, 'in Posts').trigger('click')

    expect(mocks.push).toHaveBeenCalledWith({ path: '/home', query: { tag: ['java||python', 'array'] } })
  })

  it('suggests tags for the last alternative after || and keeps the earlier ones when inserting', async () => {
    mocks.fetchPostTags.mockResolvedValue([
      { id: 1, name: 'java', postCount: 525 },
      { id: 2, name: 'python', postCount: 80 },
    ])
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'tag:java||py')

    expect(mocks.fetchPostTags).toHaveBeenCalledWith('py')
    const labels = options(wrapper).map((option) => option.text())
    // java đã nằm trong nhóm nên không gợi ý lại.
    expect(labels.some((label) => label.includes('525 posts'))).toBe(false)
    await optionWith(wrapper, '80 posts').trigger('click')
    expect(wrapper.find('input').element.value).toBe('tag:java||python ')
  })

  it('does not query the post catalog for ptag, which stays a puzzle command', async () => {
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'ptag:array ')

    expect(optionWith(wrapper, 'in Posts')).toBeUndefined()
    expect(optionWith(wrapper, 'in Puzzles')).toBeDefined()
  })

  it('suggests post tags with their usage while typing tag:', async () => {
    mocks.fetchPostTags.mockResolvedValue([
      { id: 1, name: 'java', postCount: 525 },
      { id: 2, name: 'javascript', postCount: 1 },
      { id: 3, name: 'unused', postCount: 0 },
    ])
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'tag:ja')

    expect(mocks.fetchPostTags).toHaveBeenCalledWith('ja')
    const labels = options(wrapper).map((option) => option.text())
    expect(labels.some((label) => label.includes('java') && label.includes('525 posts'))).toBe(true)
    expect(labels.some((label) => label.includes('javascript') && label.includes('1 post'))).toBe(true)
    expect(labels.some((label) => label.includes('unused'))).toBe(false)

    await optionWith(wrapper, '525 posts').trigger('click')
    expect(wrapper.find('input').element.value).toBe('tag:java ')
  })

  it('suggests the tag command while typing its first letters', async () => {
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'ta')

    expect(optionWith(wrapper, 'Filter posts by tag')).toBeDefined()
    expect(optionWith(wrapper, 'Include puzzle tag')).toBeUndefined()
  })

  it('shows matching posts as top matches and opens the post detail page', async () => {
    mocks.searchPosts.mockResolvedValue({
      posts: [
        { post: { id: 77, title: 'Seed Post #77', content: '<p>x</p>' }, communityName: 'algo' },
        { post: { id: 78, title: null, content: '<p>Hello <b>world</b></p>' }, communityName: 'algo' },
      ],
      nextCursor: null,
    })
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'seed')

    expect(mocks.searchPosts).toHaveBeenCalledWith({ text: 'seed', limit: 3 })
    expect(optionWith(wrapper, 'Hello world')).toBeDefined()
    await optionWith(wrapper, 'Seed Post #77').trigger('click')

    expect(mocks.push).toHaveBeenCalledWith({ name: 'community-post', params: { name: 'algo', postId: '77' } })
  })

  it('keeps the other catalogs working when the post search fails', async () => {
    mocks.searchPosts.mockRejectedValue(new Error('boom'))
    mocks.fetchContests.mockResolvedValue({ contests: [{ id: 5, title: 'Weekly seed', status: 'OPEN' }] })
    const wrapper = mount(NavSearch)

    await typeInto(wrapper, 'seed')

    expect(optionWith(wrapper, 'Weekly seed')).toBeDefined()
  })

  it('lists the tag command in the syntax help', async () => {
    const wrapper = mount(NavSearch)

    await wrapper.find('button.help').trigger('click')

    expect(optionWith(wrapper, 'tag:a tag:b')).toBeDefined()
    expect(optionWith(wrapper, 'tag:a||b')).toBeDefined()
    expect(optionWith(wrapper, 'Any of these tags (posts)')).toBeDefined()
    expect(optionWith(wrapper, 'Filter posts by tag')).toBeDefined()
  })
})
