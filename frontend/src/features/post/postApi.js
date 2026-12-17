import { apiClient } from '../../config/apiClient'

// Luồng frontend tạo bài:
// 1) upload file qua uploadPostAttachment để nhận publicUrl/contentType;
// 2) gửi title/content/attachments và interceptor tự gắn Firebase ID token;
// 3) backend trả PostDTO đã có reaction, tag, số comment và role của tác giả.
export async function createPost(communityId, { title, content, attachments = [] }) {
  const { data } = await apiClient.post(`/communities/${communityId}/posts`, { title, content, attachments })
  return data
}

// Xin link ký sẵn rồi đẩy file thẳng lên R2. Backend chọn contentType theo đuôi file nên phải PUT đúng giá trị nó trả về.
export async function uploadPostAttachment(communityId, file) {
  const response = await apiClient.post('/uploads/post-attachment', {
    communityId,
    fileName: file.name,
    contentType: file.type,
    size: file.size,
  })
  const { uploadUrl, publicUrl, contentType } = response.data
  // Dùng fetch thay vì apiClient vì link R2 đã tự mang chữ ký, không được gắn header Authorization của Firebase.
  const uploadResponse = await fetch(uploadUrl, { method: 'PUT', headers: { 'Content-Type': contentType }, body: file })
  if (!uploadResponse.ok) {
    throw new Error(`Uploading ${file.name} failed.`)
  }
  return { url: publicUrl, name: file.name, size: file.size }
}

// Trả về { posts, nextCursor }. Truyền nextCursor của trang trước làm `before` để lấy trang kế; null nghĩa là đã hết bài.
export async function getPosts(communityId, before = null) {
  const { data } = await apiClient.get(`/communities/${communityId}/posts`, { params: before === null ? {} : { before } })
  return data
}

// Tạo bài thảo luận gắn với puzzle; backend để comm_id = null.
export async function createPuzzlePost(puzzleId, { title, content }) {
  const { data } = await apiClient.post(`/puzzles/${puzzleId}/posts`, { title, content })
  return data
}

// Lấy danh sách thảo luận puzzle theo phân trang con trỏ (cuộn vô hạn).
export async function getPuzzlePosts(puzzleId, before = null) {
  const { data } = await apiClient.get(`/puzzles/${puzzleId}/posts`, { params: before === null ? {} : { before } })
  return data
}

// Lấy một bài thảo luận của puzzle cho trang chi tiết (cần đã giải puzzle như danh sách thảo luận).
export async function getPuzzlePost(puzzleId, postId) {
  const { data } = await apiClient.get(`/puzzles/${puzzleId}/posts/${postId}`)
  return data
}

export async function getPinnedPosts(communityId) {
  const { data } = await apiClient.get(`/communities/${communityId}/posts/pinned`)
  return data
}

export async function updatePost(postId, { title, content }) {
  const { data } = await apiClient.put(`/posts/${postId}`, { title, content })
  return data
}

export async function deletePost(postId) {
  await apiClient.delete(`/posts/${postId}`)
}

export async function setPostPinned(postId, pinned) {
  const { data } = pinned ? await apiClient.put(`/posts/${postId}/pin`) : await apiClient.delete(`/posts/${postId}/pin`)
  return data
}

// Dùng apiClient để interceptor tự gắn Firebase ID token.
export async function setPostReaction(postId, type) {
  const { data } = await apiClient.put(`/posts/${postId}/reaction`, { type })
  return data
}

export async function removePostReaction(postId) {
  const { data } = await apiClient.delete(`/posts/${postId}/reaction`)
  return data
}

// Một bài trong cộng đồng; dùng làm đích khi bấm vào thông báo.
export async function getPost(postId) {
  const { data } = await apiClient.get(`/posts/${postId}`)
  return data
}

// Tìm tối đa 10 thẻ bài viết (#tag) khớp từ khóa kèm số lượt sử dụng.
export async function fetchPostTags(search = '') {
  const { data } = await apiClient.get('/post-tags', {
    params: search ? { search } : undefined,
  })
  return data
}
