import { defineStore } from 'pinia'
import { ref } from 'vue'
import { describeApiError } from '../../config/apiClient'
import {
  fetchNotifications,
  fetchUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
  openNotificationStream,
} from './notificationApi'
import { categoryOfKind } from './notificationDisplay'

const TOAST_MILLISECONDS = 5000

export const useNotificationStore = defineStore('notification', () => {
  const notifications = ref([])
  const nextCursor = ref(null)
  const unreadCount = ref(0)
  const category = ref('')
  const unreadOnly = ref(false)
  const isLoading = ref(false)
  const errorMessage = ref('')
  const toast = ref(null)
  let closeStream = null
  let toastTimer = null
  // Mỗi lần đổi bộ lọc hoặc đóng phiên, kết quả của lượt tải cũ phải bị bỏ.
  let loadToken = 0

  function matchesFilters(notification) {
    if (unreadOnly.value && notification.read) return false
    return !category.value || categoryOfKind(notification.kind) === category.value
  }

  function showToast(notification) {
    toast.value = notification
    clearTimeout(toastTimer)
    toastTimer = setTimeout(() => {
      toast.value = null
    }, TOAST_MILLISECONDS)
  }

  function dismissToast() {
    clearTimeout(toastTimer)
    toast.value = null
  }

  function receive(notification) {
    unreadCount.value += 1
    if (matchesFilters(notification) && !notifications.value.some((existing) => existing.id === notification.id)) {
      notifications.value = [notification, ...notifications.value]
    }
    showToast(notification)
  }

  async function load({ append = false } = {}) {
    const token = ++loadToken
    isLoading.value = true
    errorMessage.value = ''
    try {
      const page = await fetchNotifications({
        before: append ? nextCursor.value : null,
        category: category.value,
        unread: unreadOnly.value,
      })
      if (token !== loadToken) return
      notifications.value = append ? [...notifications.value, ...page.notifications] : page.notifications
      nextCursor.value = page.nextCursor
    } catch (error) {
      if (token === loadToken) errorMessage.value = describeApiError(error).message
    } finally {
      if (token === loadToken) isLoading.value = false
    }
  }

  function setCategory(value) {
    if (category.value === value) return
    category.value = value
    load()
  }

  function setUnreadOnly(value) {
    unreadOnly.value = value
    load()
  }

  async function refreshUnreadCount() {
    try {
      unreadCount.value = await fetchUnreadCount()
    } catch {
      // Huy hiệu giữ số cũ; lần đồng bộ kế tiếp sẽ sửa lại.
    }
  }

  async function markRead(notification) {
    if (notification.read) return
    notification.read = true
    unreadCount.value = Math.max(0, unreadCount.value - 1)
    try {
      await markNotificationRead(notification.id)
    } catch {
      notification.read = false
      unreadCount.value += 1
    }
  }

  async function markAllRead() {
    try {
      await markAllNotificationsRead()
      notifications.value.forEach((notification) => {
        notification.read = true
      })
      unreadCount.value = 0
      if (unreadOnly.value) notifications.value = []
    } catch (error) {
      errorMessage.value = describeApiError(error).message
    }
  }

  function connect() {
    if (closeStream) return
    refreshUnreadCount()
    closeStream = openNotificationStream(receive)
  }

  function disconnect() {
    closeStream?.()
    closeStream = null
    loadToken += 1
    dismissToast()
    notifications.value = []
    nextCursor.value = null
    unreadCount.value = 0
    category.value = ''
    unreadOnly.value = false
    isLoading.value = false
    errorMessage.value = ''
  }

  return {
    notifications,
    nextCursor,
    unreadCount,
    category,
    unreadOnly,
    isLoading,
    errorMessage,
    toast,
    load,
    setCategory,
    setUnreadOnly,
    markRead,
    markAllRead,
    refreshUnreadCount,
    dismissToast,
    connect,
    disconnect,
  }
})
