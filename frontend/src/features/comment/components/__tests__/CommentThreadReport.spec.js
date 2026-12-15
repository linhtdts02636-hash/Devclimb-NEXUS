// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import CommentThread from '../CommentThread.vue'

const baseComment = {
  id: 1,
  content: 'Root comment content',
  author: { userId: 5, name: 'Alice' },
  createdAt: '2026-01-01T00:00:00Z',
  reaction: { upvotes: 2, downvotes: 0, myReaction: null },
  directReplyCount: 1,
  nextRepliesCursor: null,
  repliesLoaded: true,
  replies: [
    {
      id: 2,
      content: 'Reply content is visible',
      author: { userId: 7, name: 'Bob' },
      createdAt: '2026-01-01T00:00:00Z',
      reaction: { upvotes: 1, downvotes: 0, myReaction: null },
    },
  ],
}

function mountAs(currentUserId) {
  return mount(CommentThread, {
    props: { comment: baseComment, currentUserId },
    global: {
      stubs: {
        Avatar: { template: '<span class="avatar-stub" />' },
        CommentComposer: { template: '<div class="composer-stub" />' },
      },
    },
  })
}

const reportButtons = (wrapper) =>
  wrapper.findAll('button.comment-thread__action').filter((button) => button.text() === 'Report')

describe('CommentThread report', () => {
  it('emits report with id and content when another user reports a root comment', async () => {
    const wrapper = mountAs(99)

    await reportButtons(wrapper)[0].trigger('click')

    expect(wrapper.emitted('report')).toEqual([[{ commentId: 1, content: 'Root comment content' }]])
  })

  it('emits report for a level-2 reply with the reply id', async () => {
    const wrapper = mountAs(99)
    await wrapper.find('.comment-thread__toggle').trigger('click')

    await reportButtons(wrapper)[1].trigger('click')

    expect(wrapper.emitted('report')).toEqual([[{ commentId: 2, content: 'Reply content is visible' }]])
  })

  it('hides Report on the own comment but keeps it on the reply of someone else', async () => {
    const wrapper = mountAs(5)
    await wrapper.find('.comment-thread__toggle').trigger('click')

    expect(reportButtons(wrapper)).toHaveLength(1)
    await reportButtons(wrapper)[0].trigger('click')
    expect(wrapper.emitted('report')[0][0].commentId).toBe(2)
  })

  it('hides every Report button when nobody is signed in', async () => {
    const wrapper = mountAs(null)
    await wrapper.find('.comment-thread__toggle').trigger('click')

    expect(reportButtons(wrapper)).toHaveLength(0)
  })
})
