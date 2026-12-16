// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import CommentThread from '../CommentThread.vue'

const comment = {
  id: 1,
  content: 'Root comment content',
  author: { userId: 5, name: 'Alice' },
  createdAt: '2026-01-01T00:00:00Z',
  reaction: { upvotes: 0, downvotes: 0, myReaction: null },
  directReplyCount: 1,
  nextRepliesCursor: null,
  repliesLoaded: true,
  replies: [
    {
      id: 2,
      content: 'Reply content is visible',
      author: { userId: 7, name: 'Bob' },
      createdAt: '2026-01-01T00:00:00Z',
      reaction: { upvotes: 0, downvotes: 0, myReaction: null },
    },
  ],
}

function mountAs(currentUserId, canRemoveOthers) {
  return mount(CommentThread, {
    props: { comment, currentUserId, canRemoveOthers },
    global: {
      stubs: {
        Avatar: { template: '<span />' },
        CommentComposer: { template: '<div />' },
      },
    },
  })
}

const buttonsLabelled = (wrapper, label) =>
  wrapper.findAll('button.comment-thread__action').filter((button) => button.text() === label)

describe('CommentThread delete of other users comments', () => {
  it('hides Delete on comments of others for a regular viewer', async () => {
    const wrapper = mountAs(99, false)
    await wrapper.find('.comment-thread__toggle').trigger('click')

    expect(buttonsLabelled(wrapper, 'Delete')).toHaveLength(0)
  })

  it('shows Delete on root comment and reply of others for a moderator and emits the ids', async () => {
    const wrapper = mountAs(99, true)
    await wrapper.find('.comment-thread__toggle').trigger('click')

    const deleteButtons = buttonsLabelled(wrapper, 'Delete')
    expect(deleteButtons).toHaveLength(2)
    await deleteButtons[0].trigger('click')
    await deleteButtons[1].trigger('click')

    expect(wrapper.emitted('delete')).toEqual([[1], [2]])
    expect(buttonsLabelled(wrapper, 'Edit')).toHaveLength(0)
  })
})
