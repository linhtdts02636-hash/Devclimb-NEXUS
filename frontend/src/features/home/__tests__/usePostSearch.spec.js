import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({ searchPosts: vi.fn() }))

vi.mock('../homeApi', () => ({ searchPosts: mocks.searchPosts }))

import { usePostSearch } from '../usePostSearch'

const item = (id) => ({ post: { id, title: `Post ${id}` }, communityName: 'algo', tags: [] })

function deferred() {
  let resolve
  const promise = new Promise((done) => {
    resolve = done
  })
  return { promise, resolve }
}

describe('usePostSearch', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('ignores the answer of an older search that finishes after a newer one', async () => {
    const older = deferred()
    mocks.searchPosts.mockReturnValueOnce(older.promise).mockResolvedValueOnce({ posts: [item(2)], nextCursor: null })
    const { posts, loading, search } = usePostSearch()

    const first = search({ text: 'old' })
    await search({ text: 'new' })
    older.resolve({ posts: [item(1)], nextCursor: 1 })
    await first

    expect(posts.value.map((entry) => entry.post.id)).toEqual([2])
    expect(loading.value).toBe(false)
  })

  it('passes OR tag groups to the api unchanged', async () => {
    mocks.searchPosts.mockResolvedValue({ posts: [], nextCursor: null })
    const { search } = usePostSearch()

    await search({ text: 'x', tags: ['java||python', 'array'] })

    expect(mocks.searchPosts).toHaveBeenCalledWith({ text: 'x', tags: ['java||python', 'array'] })
  })

  it('keeps already loaded posts and shows the error when loading more fails', async () => {
    mocks.searchPosts.mockResolvedValueOnce({ posts: [item(5)], nextCursor: 5 }).mockRejectedValueOnce(new Error('offline'))
    const { posts, error, nextCursor, search, loadMore } = usePostSearch()

    await search({ text: 'x' })
    await loadMore()

    expect(posts.value).toHaveLength(1)
    expect(error.value).not.toBe('')
    expect(nextCursor.value).toBe(5)
  })

  it('does nothing when there is no next page', async () => {
    mocks.searchPosts.mockResolvedValueOnce({ posts: [item(5)], nextCursor: null })
    const { search, loadMore } = usePostSearch()

    await search({ text: 'x' })
    await loadMore()

    expect(mocks.searchPosts).toHaveBeenCalledTimes(1)
  })

  it('merges an edited post into the results', async () => {
    mocks.searchPosts.mockResolvedValueOnce({ posts: [item(5)], nextCursor: null })
    const { posts, search, replacePost } = usePostSearch()

    await search({ text: 'x' })
    replacePost({ id: 5, title: 'Edited' })

    expect(posts.value[0].post.title).toBe('Edited')
    expect(posts.value[0].communityName).toBe('algo')
  })
})
