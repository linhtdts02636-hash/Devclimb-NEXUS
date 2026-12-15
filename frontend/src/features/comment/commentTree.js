// Chuẩn hóa comment từ API để UI thread có chỗ lưu replies/cursor local.
export function normalizeComment(comment) {
  return {
    ...comment,
    replies: Array.isArray(comment?.replies) ? comment.replies : [],
    directReplyCount: Number(comment?.directReplyCount || 0),
    nextRepliesCursor: comment?.nextRepliesCursor ?? null,
    repliesLoaded: Boolean(comment?.repliesLoaded),
    isLoadingReplies: false,
    repliesError: "",
  }
}

export function normalizeCommentList(items) {
  return (Array.isArray(items) ? items : []).map(normalizeComment)
}

// Cập nhật 1 node trong cây comment theo id (immutable style để Vue render chắc chắn).
export function updateCommentTree(items, targetId, updater) {
  return items.map((item) => {
    if (item.id === targetId) return updater(item)
    const replies = Array.isArray(item.replies) ? item.replies : []
    if (!replies.length) return item
    const nextReplies = updateCommentTree(replies, targetId, updater)
    if (nextReplies === replies) return item
    return { ...item, replies: nextReplies }
  })
}

// Xóa 1 node khỏi cây comment (dùng cho cấu trúc lồng/cây).
export function removeCommentTree(items, targetId) {
  return items
    .filter((item) => item.id !== targetId)
    .map((item) => {
      const replies = Array.isArray(item.replies) ? item.replies : []
      const nextReplies = removeCommentTree(replies, targetId)
      if (nextReplies.length === replies.length && nextReplies.every((v, i) => v === replies[i])) return item
      return { ...item, replies: nextReplies }
    })
}

export function findCommentById(items, targetId) {
  for (const item of items) {
    if (item.id === targetId) return item
    const found = findCommentById(Array.isArray(item.replies) ? item.replies : [], targetId)
    if (found) return found
  }
  return null
}

export function findRootCommentId(comments, targetId) {
  for (const root of comments) {
    if (root.id === targetId) return root.id
    const replies = Array.isArray(root.replies) ? root.replies : []
    if (replies.some((reply) => reply.id === targetId)) return root.id
  }
  return targetId
}

// Thu thập id của node bị xóa + toàn bộ con/cháu trong danh sách replies phẳng (2 lớp UI).
// Dùng khi xóa reply: backend cascade xóa subtree, nên frontend phải bỏ cả descendants local.
export function collectFlatDescendantIds(flatReplies, targetId) {
  const ids = new Set()
  if (targetId == null) return ids
  const list = Array.isArray(flatReplies) ? flatReplies : []
  // Nếu target không tồn tại trong danh sách hiện tại thì không xóa gì.
  if (!list.some((item) => item?.id === targetId)) return ids

  const queue = [targetId]
  ids.add(targetId)

  // Duyệt theo BFS trên quan hệ parentId trong danh sách phẳng.
  while (queue.length) {
    const current = queue.shift()
    for (const item of list) {
      if (item?.parentId === current && !ids.has(item.id)) {
        ids.add(item.id)
        queue.push(item.id)
      }
    }
  }
  return ids
}

// Xóa các reply theo tập id trong danh sách phẳng và trả về danh sách mới.
export function removeFlatRepliesByIds(flatReplies, idsSet) {
  const list = Array.isArray(flatReplies) ? flatReplies : []
  if (!idsSet || idsSet.size === 0) return list
  return list.filter((item) => !idsSet.has(item.id))
}

// Nếu cursor đang trỏ vào item đã bị xóa thì lùi cursor về id cuối cùng còn lại.
export function fixNextRepliesCursor(flatReplies, nextRepliesCursor, removedIdsSet) {
  if (nextRepliesCursor == null) return null
  if (!removedIdsSet || !removedIdsSet.has(nextRepliesCursor)) return nextRepliesCursor
  const list = Array.isArray(flatReplies) ? flatReplies : []
  return list.length ? list[list.length - 1].id : null
}

// Áp dụng xóa reply trong 1 comment gốc (UI 2 lớp: replies phẳng).
export function applyFlatReplyDeletion(rootComment, targetReplyId) {
  const replies = Array.isArray(rootComment?.replies) ? rootComment.replies : []
  const removedIds = collectFlatDescendantIds(replies, targetReplyId)
  if (removedIds.size === 0) {
    return { root: rootComment, removedIds, removedCount: 0 }
  }

  const nextReplies = removeFlatRepliesByIds(replies, removedIds)
  const oldCount = Number(rootComment?.directReplyCount || 0)
  // Trừ theo số node local thực sự bị bỏ khỏi danh sách. Nếu backend cascade xóa thêm node chưa load,
  // caller sẽ resync với server để lấy state chính xác.
  const nextCount = Math.max(0, oldCount - removedIds.size)
  const nextCursor = fixNextRepliesCursor(nextReplies, rootComment?.nextRepliesCursor ?? null, removedIds)

  return {
    removedIds,
    removedCount: removedIds.size,
    root: {
      ...rootComment,
      replies: nextReplies,
      directReplyCount: nextCount,
      nextRepliesCursor: nextCursor,
      // Nếu đã có cursor thì còn khả năng còn item chưa tải; nếu không có cursor và count <= số đang có thì hết.
      repliesLoaded: rootComment?.repliesLoaded ?? nextReplies.length > 0,
    },
  }
}
