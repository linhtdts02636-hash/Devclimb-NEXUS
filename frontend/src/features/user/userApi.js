import { apiClient } from '../../config/apiClient'

/** Tìm người dùng theo tên: [{ id, name, imageUrl }]. Chữ trống trả danh sách rỗng. */
export async function searchUsers(query, size = 8) {
  const response = await apiClient.get('/users', { params: { q: query, size } })
  return response.data
}

export async function fetchUserProfile(userId) {
  const response = await apiClient.get(`/users/${encodeURIComponent(userId)}`)
  return response.data
}

export async function fetchUserOverview(userId, year) {
  const params = year != null ? { year } : undefined
  const response = await apiClient.get(`/users/${encodeURIComponent(userId)}/overview`, { params })
  return response.data
}

export async function fetchUserSolvedPuzzles(userId, { q = '', difficulty = '', page = 0, size = 10 } = {}) {
  const response = await apiClient.get(`/users/${encodeURIComponent(userId)}/puzzles`, {
    params: { q, difficulty, page, size },
  })
  return response.data
}

export async function fetchUserContests(userId, { q = '', page = 0, size = 50 } = {}) {
  const response = await apiClient.get(`/users/${encodeURIComponent(userId)}/contests`, {
    params: { q, page, size },
  })
  return response.data
}

export async function fetchUserPosts(userId, before = null) {
  const params = before != null ? { before } : undefined
  const response = await apiClient.get(`/users/${encodeURIComponent(userId)}/posts`, { params })
  return response.data
}

export async function updateMyProfile(profile) {
  const response = await apiClient.patch('/users/me', profile)
  return response.data
}

export async function fetchMyWarnings() {
  const response = await apiClient.get('/users/me/warnings')
  return response.data
}

export async function updateMyEmail(email) {
  const response = await apiClient.patch('/users/me/email', { email })
  return response.data
}

export async function deactivateMyAccount() {
  await apiClient.post('/users/me/deactivate')
}

export async function fetchFollowingUsers() {
  const response = await apiClient.get('/users/me/following')
  return response.data
}

export async function followUser(userId) {
  const response = await apiClient.post(`/users/${encodeURIComponent(userId)}/follow`)
  return response.data
}

export async function unfollowUser(userId) {
  const response = await apiClient.delete(`/users/${encodeURIComponent(userId)}/follow`)
  return response.data
}
