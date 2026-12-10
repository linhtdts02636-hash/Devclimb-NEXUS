import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const apiMock = vi.hoisted(() => ({
  fetchNotifications: vi.fn(),
  fetchUnreadCount: vi.fn(),
  markAllNotificationsRead: vi.fn(),
  markNotificationRead: vi.fn(),
  openNotificationStream: vi.fn(),
}))
vi.mock('../notificationApi', () => apiMock)
vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({ message: error.message }),
}))

import { useNotificationStore } from '../notificationStore'

function notification(id, overrides = {}) {
  return { id, kind: 'MENTION', content: `n${id}`, read: false, createdAt: '2026-12-01T00:00:00Z', ...overrides }
}

describe('notificationStore (KH-UI-01)', () => {
  let store
  let pushFromStream
  let closeStream

  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
    setActivePinia(createPinia())
    store = useNotificationStore()
    closeStream = vi.fn()
    apiMock.openNotificationStream.mockImplementation((onNotification) => {
      pushFromStream = onNotification
      return closeStream
    })
    apiMock.fetchUnreadCount.mockResolvedValue(0)
    apiMock.fetchNotifications.mockResolvedValue({ notifications: [], nextCursor: null })
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('loads the list and the next cursor', async () => {
    apiMock.fetchNotifications.mockResolvedValue({ notifications: [notification(2), notification(1)], nextCursor: 1 })

    await store.load()

    expect(store.notifications.map((item) => item.id)).toEqual([2, 1])
    expect(store.nextCursor).toBe(1)
    expect(store.isLoading).toBe(false)
    expect(apiMock.fetchNotifications).toHaveBeenCalledWith({ before: null, category: '', unread: false })
  })

  it('appends the next page using the cursor', async () => {
    apiMock.fetchNotifications.mockResolvedValueOnce({ notifications: [notification(2)], nextCursor: 2 })
    await store.load()
    apiMock.fetchNotifications.mockResolvedValueOnce({ notifications: [notification(1)], nextCursor: null })

    await store.load({ append: true })

    expect(apiMock.fetchNotifications).toHaveBeenLastCalledWith({ before: 2, category: '', unread: false })
    expect(store.notifications.map((item) => item.id)).toEqual([2, 1])
    expect(store.nextCursor).toBeNull()
  })

  it('shows the error message and stops loading when the request fails', async () => {
    apiMock.fetchNotifications.mockRejectedValue(new Error('Could not load'))

    await store.load()

    expect(store.errorMessage).toBe('Could not load')
    expect(store.isLoading).toBe(false)
  })

  it('reloads from the first page when category or unread filter changes', async () => {
    store.setCategory('content')
    store.setUnreadOnly(true)
    await vi.runAllTimersAsync()

    expect(apiMock.fetchNotifications).toHaveBeenCalledWith({ before: null, category: 'content', unread: false })
    expect(apiMock.fetchNotifications).toHaveBeenLastCalledWith({ before: null, category: 'content', unread: true })
  })

  it('does not reload when the same category is selected again', () => {
    store.setCategory('')

    expect(apiMock.fetchNotifications).not.toHaveBeenCalled()
  })

  it('discards the result of an outdated load', async () => {
    let resolveFirst
    apiMock.fetchNotifications.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
    const firstLoad = store.load()
    apiMock.fetchNotifications.mockResolvedValueOnce({ notifications: [notification(5)], nextCursor: null })
    await store.load()

    resolveFirst({ notifications: [notification(99)], nextCursor: null })
    await firstLoad

    expect(store.notifications.map((item) => item.id)).toEqual([5])
  })

  describe('realtime stream', () => {
    it('opens the stream once and syncs the unread badge on connect', async () => {
      apiMock.fetchUnreadCount.mockResolvedValue(4)

      store.connect()
      store.connect()
      await vi.runAllTimersAsync()

      expect(apiMock.openNotificationStream).toHaveBeenCalledTimes(1)
      expect(store.unreadCount).toBe(4)
    })

    it('keeps the old badge when the unread count request fails', async () => {
      store.unreadCount = 3
      apiMock.fetchUnreadCount.mockRejectedValue(new Error('offline'))

      await store.refreshUnreadCount()

      expect(store.unreadCount).toBe(3)
    })

    it('increments the badge, prepends the item and shows a toast on a new event', () => {
      store.notifications = [notification(1)]
      store.connect()

      pushFromStream(notification(2))

      expect(store.unreadCount).toBe(1)
      expect(store.notifications.map((item) => item.id)).toEqual([2, 1])
      expect(store.toast.id).toBe(2)
    })

    it('does not list the same notification twice but still counts the badge', () => {
      store.notifications = [notification(2)]
      store.connect()

      pushFromStream(notification(2))

      expect(store.notifications).toHaveLength(1)
      expect(store.unreadCount).toBe(1)
    })

    it('adds an event to the badge but not to a list filtered to another category', () => {
      store.category = 'content'
      store.connect()

      pushFromStream(notification(3, { kind: 'MENTION' }))

      expect(store.unreadCount).toBe(1)
      expect(store.notifications).toEqual([])
    })

    it('hides the toast by itself after 5 seconds', () => {
      store.connect()
      pushFromStream(notification(2))

      vi.advanceTimersByTime(4999)
      expect(store.toast).not.toBeNull()
      vi.advanceTimersByTime(1)

      expect(store.toast).toBeNull()
    })

    it('replaces the toast and restarts the timer when another event arrives', () => {
      store.connect()
      pushFromStream(notification(2))
      vi.advanceTimersByTime(4000)

      pushFromStream(notification(3))
      vi.advanceTimersByTime(4000)

      expect(store.toast.id).toBe(3)
    })
  })

  describe('marking as read', () => {
    it('marks one item read, lowers the badge and calls the API', async () => {
      const item = notification(1)
      store.notifications = [item]
      store.unreadCount = 2
      apiMock.markNotificationRead.mockResolvedValue()

      await store.markRead(item)

      expect(item.read).toBe(true)
      expect(store.unreadCount).toBe(1)
      expect(apiMock.markNotificationRead).toHaveBeenCalledWith(1)
    })

    it('does nothing for an item that is already read', async () => {
      const item = notification(1, { read: true })
      store.unreadCount = 2

      await store.markRead(item)

      expect(store.unreadCount).toBe(2)
      expect(apiMock.markNotificationRead).not.toHaveBeenCalled()
    })

    it('never lets the badge go below zero', async () => {
      const item = notification(1)
      apiMock.markNotificationRead.mockResolvedValue()

      await store.markRead(item)

      expect(store.unreadCount).toBe(0)
    })

    it('puts the item and the badge back when the request fails', async () => {
      const item = notification(1)
      store.unreadCount = 2
      apiMock.markNotificationRead.mockRejectedValue(new Error('offline'))

      await store.markRead(item)

      expect(item.read).toBe(false)
      expect(store.unreadCount).toBe(2)
    })

    it('marks everything read and resets the badge', async () => {
      store.notifications = [notification(1), notification(2)]
      store.unreadCount = 2
      apiMock.markAllNotificationsRead.mockResolvedValue()

      await store.markAllRead()

      expect(store.notifications.every((item) => item.read)).toBe(true)
      expect(store.unreadCount).toBe(0)
    })

    it('empties the list when mark-all-read is used on the unread-only view', async () => {
      store.unreadOnly = true
      store.notifications = [notification(1)]
      apiMock.markAllNotificationsRead.mockResolvedValue()

      await store.markAllRead()

      expect(store.notifications).toEqual([])
    })

    it('keeps the unread state and reports the error when mark-all-read fails', async () => {
      store.notifications = [notification(1)]
      store.unreadCount = 1
      apiMock.markAllNotificationsRead.mockRejectedValue(new Error('Server down'))

      await store.markAllRead()

      expect(store.notifications[0].read).toBe(false)
      expect(store.unreadCount).toBe(1)
      expect(store.errorMessage).toBe('Server down')
    })
  })

  it('disconnect closes the stream and wipes every piece of per-session state', () => {
    store.connect()
    pushFromStream(notification(2))
    store.category = 'content'

    store.disconnect()

    expect(closeStream).toHaveBeenCalledTimes(1)
    expect(store.notifications).toEqual([])
    expect(store.unreadCount).toBe(0)
    expect(store.toast).toBeNull()
    expect(store.category).toBe('')
    store.connect()
    expect(apiMock.openNotificationStream).toHaveBeenCalledTimes(2)
  })
})
