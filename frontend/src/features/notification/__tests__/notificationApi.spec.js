// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiClientMock = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() }))
const fetchEventSourceMock = vi.hoisted(() => vi.fn())
const authMock = vi.hoisted(() => ({ currentUser: { getIdToken: vi.fn() } }))

vi.mock('../../../config/apiClient', () => ({ apiClient: apiClientMock }))
vi.mock('../../../config/firebase', () => ({ auth: authMock }))
vi.mock('@microsoft/fetch-event-source', () => ({ fetchEventSource: fetchEventSourceMock }))

import {
  fetchCommunitySubscription,
  fetchNotifications,
  fetchUnreadCount,
  fetchUserBell,
  markAllNotificationsRead,
  markNotificationRead,
  openNotificationStream,
  setCommunitySubscription,
  setUserBell,
} from '../notificationApi'

describe('notificationApi requests (KH-UI-01)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('loads the first page without any query parameters', async () => {
    apiClientMock.get.mockResolvedValue({ data: { notifications: [{ id: 1 }], nextCursor: null } })

    const page = await fetchNotifications()

    expect(apiClientMock.get).toHaveBeenCalledWith('/notifications', { params: {} })
    expect(page).toEqual({ notifications: [{ id: 1 }], nextCursor: null })
  })

  it('sends cursor, category and unread filter only when they are set', async () => {
    apiClientMock.get.mockResolvedValue({ data: { notifications: [], nextCursor: null } })

    await fetchNotifications({ before: 40, category: 'activity', unread: true })

    expect(apiClientMock.get).toHaveBeenCalledWith('/notifications', {
      params: { before: 40, category: 'activity', unread: true },
    })
  })

  it('keeps a cursor of 0 because 0 is a valid position', async () => {
    apiClientMock.get.mockResolvedValue({ data: {} })

    await fetchNotifications({ before: 0 })

    expect(apiClientMock.get).toHaveBeenCalledWith('/notifications', { params: { before: 0 } })
  })

  it('returns only the count from the unread-count endpoint', async () => {
    apiClientMock.get.mockResolvedValue({ data: { count: 7 } })

    expect(await fetchUnreadCount()).toBe(7)
    expect(apiClientMock.get).toHaveBeenCalledWith('/notifications/unread-count')
  })

  it('marks one notification read with POST (the backend does not accept PATCH)', async () => {
    apiClientMock.post.mockResolvedValue({})

    await markNotificationRead(30)

    expect(apiClientMock.post).toHaveBeenCalledWith('/notifications/30/read')
  })

  it('marks everything read', async () => {
    apiClientMock.post.mockResolvedValue({})

    await markAllNotificationsRead()

    expect(apiClientMock.post).toHaveBeenCalledWith('/notifications/read-all')
  })

  it('rings and mutes a user bell with PUT / DELETE', async () => {
    apiClientMock.put.mockResolvedValue({ data: { subscribed: true } })
    apiClientMock.delete.mockResolvedValue({ data: { subscribed: false } })
    apiClientMock.get.mockResolvedValue({ data: { subscribed: true } })

    expect(await setUserBell(2, true)).toBe(true)
    expect(apiClientMock.put).toHaveBeenCalledWith('/users/2/bell')
    expect(await setUserBell(2, false)).toBe(false)
    expect(apiClientMock.delete).toHaveBeenCalledWith('/users/2/bell')
    expect(await fetchUserBell(2)).toBe(true)
  })

  it('encodes the community name in subscription URLs', async () => {
    apiClientMock.put.mockResolvedValue({ data: { subscribed: true } })
    apiClientMock.get.mockResolvedValue({ data: { subscribed: false } })

    await setCommunitySubscription('c/odd name', true)
    await fetchCommunitySubscription('c/odd name')

    expect(apiClientMock.put).toHaveBeenCalledWith('/communities/c%2Fodd%20name/subscription')
    expect(apiClientMock.get).toHaveBeenCalledWith('/communities/c%2Fodd%20name/subscription')
  })

  it('propagates request failures to the caller', async () => {
    apiClientMock.post.mockRejectedValue(new Error('offline'))

    await expect(markNotificationRead(1)).rejects.toThrow('offline')
  })
})

describe('openNotificationStream (mocked SSE)', () => {
  let streamOptions

  beforeEach(() => {
    vi.clearAllMocks()
    fetchEventSourceMock.mockImplementation((url, options) => {
      streamOptions = { url, ...options }
      return Promise.resolve()
    })
    authMock.currentUser.getIdToken.mockResolvedValue('fresh-token')
  })

  it('opens the stream endpoint and delivers parsed notification events', () => {
    const received = vi.fn()

    openNotificationStream(received)
    streamOptions.onmessage({ event: 'notification', data: JSON.stringify({ id: 9, content: 'hi' }) })

    expect(streamOptions.url).toBe('/api/notifications/stream')
    expect(received).toHaveBeenCalledWith({ id: 9, content: 'hi' })
  })

  it('ignores ready events and heartbeats', () => {
    const received = vi.fn()
    openNotificationStream(received)

    streamOptions.onmessage({ event: 'ready', data: '{}' })
    streamOptions.onmessage({ event: '', data: '' })

    expect(received).not.toHaveBeenCalled()
  })

  it('drops a corrupt packet instead of throwing', () => {
    const received = vi.fn()
    openNotificationStream(received)

    expect(() => streamOptions.onmessage({ event: 'notification', data: '{broken' })).not.toThrow()
    expect(received).not.toHaveBeenCalled()
  })

  it('attaches a fresh Bearer token on every connection attempt', async () => {
    const fetchSpy = vi.spyOn(window, 'fetch').mockResolvedValue({ status: 200 })
    openNotificationStream(vi.fn())

    await streamOptions.fetch('/api/notifications/stream', { headers: { Accept: 'text/event-stream' } })

    expect(fetchSpy).toHaveBeenCalledWith('/api/notifications/stream', {
      headers: { Accept: 'text/event-stream', Authorization: 'Bearer fresh-token' },
    })
    fetchSpy.mockRestore()
  })

  it('treats 4xx as a permanent rejection and 5xx as retryable', async () => {
    openNotificationStream(vi.fn())

    await expect(streamOptions.onopen({ status: 401 })).rejects.toBeInstanceOf(Error)
    await expect(streamOptions.onopen({ status: 503 })).resolves.toBeUndefined()
    await expect(streamOptions.onopen({ status: 200 })).resolves.toBeUndefined()
  })

  it('retries network errors after 5 seconds but rethrows a rejection', async () => {
    openNotificationStream(vi.fn())
    let rejection
    await streamOptions.onopen({ status: 403 }).catch((error) => (rejection = error))

    expect(streamOptions.onerror(new Error('network'))).toBe(5000)
    expect(() => streamOptions.onerror(rejection)).toThrow()
  })

  it('returns a function that aborts the stream', () => {
    const close = openNotificationStream(vi.fn())

    expect(streamOptions.signal.aborted).toBe(false)
    close()

    expect(streamOptions.signal.aborted).toBe(true)
  })

  it('swallows a failed connection so the app keeps running', async () => {
    fetchEventSourceMock.mockRejectedValue(new Error('closed'))

    expect(() => openNotificationStream(vi.fn())).not.toThrow()
    await Promise.resolve()
  })
})
