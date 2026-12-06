import { fetchEventSource } from '@microsoft/fetch-event-source'
import { apiClient } from '../../config/apiClient'
import { auth } from '../../config/firebase'

// category: '' (tất cả) | 'activity' | 'content' | 'moderation'. Trả về { notifications, nextCursor }.
export async function fetchNotifications({ before = null, category = '', unread = false } = {}) {
  const params = {}
  if (before !== null) params.before = before
  if (category) params.category = category
  if (unread) params.unread = true
  const { data } = await apiClient.get('/notifications', { params })
  return data
}

export async function fetchUnreadCount() {
  const { data } = await apiClient.get('/notifications/unread-count')
  return data.count
}

export async function markNotificationRead(notificationId) {
  await apiClient.post(`/notifications/${notificationId}/read`)
}

export async function markAllNotificationsRead() {
  await apiClient.post('/notifications/read-all')
}

export async function fetchUserBell(userId) {
  const { data } = await apiClient.get(`/users/${userId}/bell`)
  return data.subscribed
}

export async function setUserBell(userId, subscribed) {
  const { data } = await (subscribed ? apiClient.put(`/users/${userId}/bell`) : apiClient.delete(`/users/${userId}/bell`))
  return data.subscribed
}

export async function fetchCommunitySubscription(communityName) {
  const { data } = await apiClient.get(`/communities/${encodeURIComponent(communityName)}/subscription`)
  return data.subscribed
}

export async function setCommunitySubscription(communityName, subscribed) {
  const url = `/communities/${encodeURIComponent(communityName)}/subscription`
  const { data } = await (subscribed ? apiClient.put(url) : apiClient.delete(url))
  return data.subscribed
}

class StreamRejectedError extends Error {}

// Mở luồng realtime bằng fetch để gửi được header Bearer (EventSource thì không). Mỗi lần thử lại đều lấy token mới,
// nên token Firebase hết hạn mỗi giờ không làm đứt luồng. Trả về hàm đóng luồng.
export function openNotificationStream(onNotification) {
  const controller = new AbortController()
  fetchEventSource('/api/notifications/stream', {
    signal: controller.signal,
    openWhenHidden: true,
    async fetch(input, init) {
      const idToken = await auth.currentUser?.getIdToken()
      return window.fetch(input, { ...init, headers: { ...init.headers, Authorization: `Bearer ${idToken}` } })
    },
    async onopen(response) {
      // Lỗi 4xx (hết phiên, bị khoá) không thử lại được; lỗi 5xx và mạng thì để thư viện thử lại.
      if (response.status >= 400 && response.status < 500) throw new StreamRejectedError()
    },
    onmessage(message) {
      if (message.event !== 'notification') return
      try {
        onNotification(JSON.parse(message.data))
      } catch {
        // Gói tin hỏng thì bỏ qua, danh sách sẽ đồng bộ lại ở lần mở chuông kế tiếp.
      }
    },
    onerror(error) {
      if (error instanceof StreamRejectedError) throw error
      return 5000
    },
  }).catch(() => {})
  return () => controller.abort()
}
