import { apiClient } from '../../config/apiClient'

// Các hàm gọi API announcement; axios tự gắn Bearer token nếu người dùng đã đăng nhập.
export async function fetchAnnouncements({ page = 0, size = 20 } = {}) {
  const { data } = await apiClient.get('/announcements', { params: { page, size } })
  return data
}

export async function fetchAnnouncement(announcementId) {
  const { data } = await apiClient.get(`/announcements/${announcementId}`)
  return data
}

export async function fetchRibbonAnnouncements() {
  const { data } = await apiClient.get('/announcements/ribbon')
  return data
}

export async function createAnnouncement(payload) {
  const { data } = await apiClient.post('/announcements', payload)
  return data
}

export async function updateAnnouncement(announcementId, payload) {
  const { data } = await apiClient.put(`/announcements/${announcementId}`, payload)
  return data
}

export async function pinAnnouncement(announcementId) {
  const { data } = await apiClient.patch(`/announcements/${announcementId}/pin`)
  return data
}

export async function unpinAnnouncement(announcementId) {
  const { data } = await apiClient.patch(`/announcements/${announcementId}/unpin`)
  return data
}

// Xóa cứng; backend trả id tb cũ hơn liền kề để trang có thể chuyển hướng nếu cần.
export async function deleteAnnouncement(announcementId) {
  const { data } = await apiClient.delete(`/announcements/${announcementId}`)
  return data
}
