import { describe, expect, it } from 'vitest'

import {
  applyFlatReplyDeletion,
  collectFlatDescendantIds,
  findCommentById,
  findRootCommentId,
  normalizeComment,
  removeCommentTree,
  updateCommentTree,
} from '../commentTree'

// Kiểm tra các helper biến đổi cây comment/reply: chuẩn hóa dữ liệu,
// cập nhật bất biến, tìm root và xử lý cascade khi xóa reply.
describe('commentTree helpers', () => {
  it('normalizeComment fills reply/thread defaults', () => {
    const normalized = normalizeComment({ id: 1, content: 'hi' })
    expect(normalized.replies).toEqual([])
    expect(normalized.directReplyCount).toBe(0)
    expect(normalized.nextRepliesCursor).toBeNull()
    expect(normalized.repliesLoaded).toBe(false)
  })

  it('updateCommentTree updates nested node immutably', () => {
    const items = [{ id: 1, content: 'a', replies: [{ id: 2, content: 'b', replies: [] }] }]
    const next = updateCommentTree(items, 2, (node) => ({ ...node, content: 'b2' }))
    expect(next).not.toBe(items)
    expect(next[0]).not.toBe(items[0])
    expect(next[0].replies[0].content).toBe('b2')
    expect(items[0].replies[0].content).toBe('b')
  })

  it('removeCommentTree removes a nested node and its nested children', () => {
    const items = [
      { id: 1, replies: [{ id: 2, replies: [{ id: 3, replies: [] }] }] },
      { id: 4, replies: [] },
    ]
    const next = removeCommentTree(items, 2)
    expect(next).toEqual([{ id: 1, replies: [] }, { id: 4, replies: [] }])
  })

  it('findCommentById finds nested nodes', () => {
    const items = [{ id: 1, replies: [{ id: 2, replies: [] }] }]
    expect(findCommentById(items, 2)?.id).toBe(2)
    expect(findCommentById(items, 999)).toBeNull()
  })

  it('findRootCommentId resolves root for level-2 replies', () => {
    const comments = [
      { id: 10, replies: [{ id: 11 }, { id: 12 }] },
      { id: 20, replies: [{ id: 21 }] },
    ]
    expect(findRootCommentId(comments, 12)).toBe(10)
    expect(findRootCommentId(comments, 20)).toBe(20)
  })

  it('collectFlatDescendantIds includes target and descendants in flat reply list', () => {
    const flatReplies = [
      { id: 11, parentId: 10 },
      { id: 12, parentId: 11 }, // reply-of-reply (flat level 2)
      { id: 13, parentId: 12 },
      { id: 14, parentId: 10 },
    ]
    const ids = collectFlatDescendantIds(flatReplies, 11)
    expect([...ids].sort((a, b) => a - b)).toEqual([11, 12, 13])
  })

  it('applyFlatReplyDeletion removes deleted reply subtree and updates count/cursor', () => {
    const root = {
      id: 10,
      directReplyCount: 4,
      nextRepliesCursor: 13,
      replies: [
        { id: 11, parentId: 10 },
        { id: 12, parentId: 11 },
        { id: 13, parentId: 12 },
        { id: 14, parentId: 10 },
      ],
    }

    const result = applyFlatReplyDeletion(root, 11)

    expect(result.removedCount).toBe(3)
    expect(result.root.replies.map((r) => r.id)).toEqual([14])
    // cursor trỏ vào item bị xóa -> lùi về item cuối còn lại
    expect(result.root.nextRepliesCursor).toBe(14)
    expect(result.root.directReplyCount).toBe(1)
  })

  it('applyFlatReplyDeletion keeps nextCursor when deleted nodes do not include cursor', () => {
    const root = {
      id: 10,
      directReplyCount: 5,
      nextRepliesCursor: 99,
      replies: [
        { id: 11, parentId: 10 },
        { id: 12, parentId: 11 },
      ],
    }

    const result = applyFlatReplyDeletion(root, 12)

    expect(result.root.replies.map((r) => r.id)).toEqual([11])
    expect(result.root.nextRepliesCursor).toBe(99)
    expect(result.root.directReplyCount).toBe(4)
  })

  it('applyFlatReplyDeletion is safe when target does not exist', () => {
    const root = { id: 10, directReplyCount: 2, nextRepliesCursor: 22, replies: [{ id: 21, parentId: 10 }] }
    const result = applyFlatReplyDeletion(root, 999)
    expect(result.removedCount).toBe(0)
    expect(result.root).toBe(root)
  })
})
