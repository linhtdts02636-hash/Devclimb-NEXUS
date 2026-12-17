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

function mountThread(comment = baseComment) {
  return mount(CommentThread, {
    props: { comment, currentUserId: 5 },
    global: {
      stubs: {
        Avatar: { template: '<span class="avatar-stub" />' },
        CommentComposer: { template: '<div class="composer-stub" />' },
      },
    },
  })
}

// Kiểm tra render reply level-2, mở/đóng nhánh và emit reaction/report
// với đúng commentId cho root hoặc reply.
describe('CommentThread', () => {
  it('renders the content of level-2 replies, not only author and time', async () => {
    const wrapper = mountThread()

    await wrapper.find('.comment-thread__toggle').trigger('click')

    expect(wrapper.text()).toContain('Root comment content')
    expect(wrapper.text()).toContain('Reply content is visible')
  })

  it('emits react for the root comment with the correct comment id', async () => {
    const wrapper = mountThread()

    await wrapper.find('.comment-reaction__btn').trigger('click')

    expect(wrapper.emitted('react')).toEqual([[{ commentId: 1, reactionType: 'LIKE' }]])
  })

  it('emits react for a level-2 reply with the correct comment id', async () => {
    const wrapper = mountThread()
    await wrapper.find('.comment-thread__toggle').trigger('click')

    const replyReaction = wrapper.find('.comment-thread__children .comment-reaction__btn')
    await replyReaction.trigger('click')

    expect(wrapper.emitted('react')).toEqual([[{ commentId: 2, reactionType: 'LIKE' }]])
  })
})
