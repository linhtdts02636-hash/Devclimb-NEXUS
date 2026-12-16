import { apiClient } from '../../config/apiClient'

// Tạo comment cấp 1 hoặc reply cho một post cộng đồng.
// - parentId = null  -> comment cấp 1
// - parentId != null -> reply cho comment trong cùng cây comment
export async function createPostComment(postId, { content, parentId = null }) {
  const { data } = await apiClient.post(`/posts/${postId}/comments`, { content, parentId })
  return data
}

// Lấy danh sách comment cấp 1 (mới -> cũ). Cursor `before` là id comment cuối cùng của trang trước.
export async function getPostComments(postId, { before = null, limit = 20 } = {}) {
  const params = {}
  if (before != null) params.before = before
  if (limit != null) params.limit = limit
  const { data } = await apiClient.get(`/posts/${postId}/comments`, { params })
  return data
}

// Lấy danh sách reply trực tiếp của một comment (cũ -> mới). Cursor `after` là id reply cuối cùng đã tải.
export async function getCommentReplies(commentId, { after = null, limit = 4 } = {}) {
  const params = {}
  if (after != null) params.after = after
  if (limit != null) params.limit = limit
  const { data } = await apiClient.get(`/comments/${commentId}/replies`, { params })
  return data
}

// Sửa nội dung comment (chỉ chủ comment được phép sửa ở backend).
export async function updateComment(commentId, { content }) {
  const { data } = await apiClient.put(`/comments/${commentId}`, { content })
  return data
}

// Xóa comment và toàn bộ nhánh con (backend cascade).
export async function deleteComment(commentId) {
  await apiClient.delete(`/comments/${commentId}`)
}

// Reaction comment dùng chung endpoint reaction của post (comment cũng là bản ghi post ở backend).
export async function setCommentReaction(commentId, type) {
  const { data } = await apiClient.put(`/posts/${commentId}/reaction`, { type })
  return data
}

export async function removeCommentReaction(commentId) {
  const { data } = await apiClient.delete(`/posts/${commentId}/reaction`)
  return data
}
