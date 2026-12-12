import { apiClient } from '../../config/apiClient'

const communityPath = (name) => `/communities/${encodeURIComponent(name)}`

export async function createCommunity(community) {
  const response = await apiClient.post('/communities', community)
  return response.data
}

export async function fetchMyCommunities() {
  const response = await apiClient.get('/communities/mine')
  return response.data
}

export async function fetchCommunitiesByIds(ids) {
  if (!ids.length) return []
  const response = await apiClient.get('/communities', { params: { ids: ids.join(',') } })
  return response.data
}

/** Trang khám phá: { items, page, size, total, hasMore }. Nhiều tag được ghép theo AND (cộng đồng phải có đủ mọi tag). */
export async function exploreCommunities({ query = '', tags = [], sort = 'members', page = 0, size = 12 }) {
  // Mỗi tag là một tham số ctag riêng (?ctag=a&ctag=b) để tag có dấu phẩy không bị tách đôi.
  const params = new URLSearchParams()
  if (query) params.set('q', query)
  tags.forEach((tag) => params.append('ctag', tag))
  params.set('sort', sort)
  params.set('page', String(page))
  params.set('size', String(size))
  const response = await apiClient.get('/communities/explore', { params })
  return response.data
}

export async function fetchCommunity(name) {
  const response = await apiClient.get(communityPath(name))
  return response.data
}

export async function updateCommunity(name, changes) {
  const response = await apiClient.patch(communityPath(name), changes)
  return response.data
}

export async function deleteCommunity(name, confirmName) {
  await apiClient.delete(communityPath(name), { data: { confirmName } })
}

export async function fetchMembers(name) {
  const response = await apiClient.get(`${communityPath(name)}/members`)
  return response.data
}

// Lấy danh sách puzzle thuộc về cộng đồng từ backend
export async function fetchCommunityPuzzles(name) {
  const response = await apiClient.get(`${communityPath(name)}/puzzles`)
  return response.data
}

export async function joinCommunity(name) {
  const response = await apiClient.post(`${communityPath(name)}/members`)
  return response.data
}

export async function leaveCommunity(name) {
  await apiClient.delete(`${communityPath(name)}/members/me`)
}

// Trang cộng đồng có nhiều thành phần cùng cần danh sách vai trò. Máy chủ mất khoảng 2 giây cho mỗi lần gọi,
// nên các lần gọi trùng nhau đang chạy dở dùng chung một yêu cầu. Xong là xoá, lần sau luôn lấy dữ liệu mới.
const rolesRequestsInFlight = new Map()

export function fetchRoles(name) {
  const pending = rolesRequestsInFlight.get(name)
  if (pending) return pending
  const request = apiClient
    .get(`${communityPath(name)}/roles`)
    .then((response) => response.data)
    .finally(() => rolesRequestsInFlight.delete(name))
  rolesRequestsInFlight.set(name, request)
  return request
}

export async function createRole(name, role) {
  const response = await apiClient.post(`${communityPath(name)}/roles`, role)
  return response.data
}

export async function updateRole(name, roleId, role) {
  const response = await apiClient.patch(`${communityPath(name)}/roles/${roleId}`, role)
  return response.data
}

export async function deleteRole(name, roleId) {
  await apiClient.delete(`${communityPath(name)}/roles/${roleId}`)
}

export async function assignRole(name, userId, roleId) {
  await apiClient.put(`${communityPath(name)}/members/${userId}/roles/${roleId}`)
}

export async function unassignRole(name, userId, roleId) {
  await apiClient.delete(`${communityPath(name)}/members/${userId}/roles/${roleId}`)
}

export async function removeMember(name, userId) {
  await apiClient.delete(`${communityPath(name)}/members/${userId}`)
}

/** Trả về { activeWarns, maxWarns, banned }; banned = true nghĩa là lần cảnh cáo này đã vượt giới hạn và thành viên bị cấm. */
export async function warnMember(name, userId, { content, durationDays, postId = null }) {
  const { data } = await apiClient.post(`${communityPath(name)}/members/${userId}/warnings`, { content, durationDays, postId })
  return data
}

/** Cảnh cáo còn hiệu lực của chính người đang đăng nhập: { content, warnerName, postId, postTitle, startDate, endDate }. */
export async function fetchMyWarnings(name) {
  const { data } = await apiClient.get(`${communityPath(name)}/warnings/mine`)
  return data
}

export async function banMember(name, userId) {
  await apiClient.post(`${communityPath(name)}/members/${userId}/ban`)
}

export async function unbanMember(name, userId) {
  await apiClient.delete(`${communityPath(name)}/members/${userId}/ban`)
}

export async function fetchBannedMembers(name) {
  const { data } = await apiClient.get(`${communityPath(name)}/bans`)
  return data
}

/** Những ai đang có nhiều cảnh cáo còn hiệu lực hơn giới hạn mới, kèm từng cảnh cáo để chủ chọn gỡ. */
export async function fetchOverLimitMembers(name, maxWarns) {
  const { data } = await apiClient.get(`${communityPath(name)}/max-warns/over-limit`, { params: { maxWarns } })
  return data
}

/** Gỡ các cảnh cáo đã chọn rồi đổi giới hạn; ai còn vượt giới hạn bị ban ngay. Trả về { maxWarns, bannedMembers }. */
export async function changeMaxWarns(name, { maxWarns, endedWarnIds }) {
  const { data } = await apiClient.put(`${communityPath(name)}/max-warns`, { maxWarns, endedWarnIds })
  return data
}
