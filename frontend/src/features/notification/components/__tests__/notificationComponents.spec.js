// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiMock = vi.hoisted(() => ({
  fetchNotifications: vi.fn(),
  fetchUnreadCount: vi.fn(),
  markAllNotificationsRead: vi.fn(),
  markNotificationRead: vi.fn(),
  openNotificationStream: vi.fn(),
}))
const routerMock = vi.hoisted(() => ({ push: vi.fn() }))
vi.mock('../../notificationApi', () => apiMock)
vi.mock('../../../../config/apiClient', () => ({ describeApiError: (error) => ({ message: error.message }) }))
vi.mock('vue-router', () => ({ useRouter: () => routerMock }))

import { useNotificationStore } from '../../notificationStore'
import NotificationBell from '../NotificationBell.vue'
import NotificationItem from '../NotificationItem.vue'
import NotificationList from '../NotificationList.vue'
import NotificationToast from '../NotificationToast.vue'

const RouterLinkStub = { props: ['to'], template: '<a :href="to"><slot /></a>' }

function mention(id, overrides = {}) {
  return {
    id,
    kind: 'MENTION',
    content: 'user2 mentioned you in a post',
    actorName: 'user2',
    read: false,
    important: false,
    createdAt: new Date().toISOString(),
    postId: 5,
    communityName: 'algorithms',
    ...overrides,
  }
}

function mountWithStore(component, options = {}) {
  return mount(component, {
    attachTo: document.body,
    global: { stubs: { RouterLink: RouterLinkStub }, ...options.global },
    ...options,
  })
}

describe('Notification components (KH-UI-02)', () => {
  let store
  let pushFromStream

  beforeEach(() => {
    vi.clearAllMocks()
    document.body.innerHTML = ''
    setActivePinia(createPinia())
    store = useNotificationStore()
    apiMock.fetchUnreadCount.mockResolvedValue(0)
    apiMock.fetchNotifications.mockResolvedValue({ notifications: [], nextCursor: null })
    apiMock.markNotificationRead.mockResolvedValue()
    apiMock.openNotificationStream.mockImplementation((onNotification) => {
      pushFromStream = onNotification
      return vi.fn()
    })
  })

  describe('NotificationBell', () => {
    it('shows the unread count in a badge', async () => {
      apiMock.fetchUnreadCount.mockResolvedValue(3)
      const wrapper = mountWithStore(NotificationBell)
      await flushPromises()

      expect(wrapper.find('.unread-badge').text()).toBe('3')
      expect(wrapper.find('.unread-badge').attributes('aria-label')).toBe('3 unread')
    })

    it('caps the badge at 99+', async () => {
      apiMock.fetchUnreadCount.mockResolvedValue(150)
      const wrapper = mountWithStore(NotificationBell)
      await flushPromises()

      expect(wrapper.find('.unread-badge').text()).toBe('99+')
    })

    it('hides the badge when nothing is unread', async () => {
      const wrapper = mountWithStore(NotificationBell)
      await flushPromises()

      expect(wrapper.find('.unread-badge').exists()).toBe(false)
    })

    it('connects to the realtime stream when it appears', () => {
      mountWithStore(NotificationBell)

      expect(apiMock.openNotificationStream).toHaveBeenCalledTimes(1)
    })

    it('opens the dropdown with the loaded notifications when clicked', async () => {
      apiMock.fetchNotifications.mockResolvedValue({ notifications: [mention(1), mention(2)], nextCursor: null })
      const wrapper = mountWithStore(NotificationBell)
      expect(wrapper.find('[role="dialog"]').exists()).toBe(false)

      await wrapper.find('button.bell').trigger('click')
      await flushPromises()

      expect(wrapper.find('[role="dialog"]').exists()).toBe(true)
      expect(wrapper.find('button.bell').attributes('aria-expanded')).toBe('true')
      expect(wrapper.findAllComponents(NotificationItem)).toHaveLength(2)
      expect(wrapper.find('.foot a').attributes('href')).toBe('/notifications')
    })

    it('opens the destination route when an item is clicked, marks it read and closes the panel', async () => {
      apiMock.fetchNotifications.mockResolvedValue({ notifications: [mention(1)], nextCursor: null })
      store.unreadCount = 1
      const wrapper = mountWithStore(NotificationBell)
      await wrapper.find('button.bell').trigger('click')
      await flushPromises()

      await wrapper.find('button.item').trigger('click')
      await flushPromises()

      expect(routerMock.push).toHaveBeenCalledWith('/community/algorithms/posts/5')
      expect(apiMock.markNotificationRead).toHaveBeenCalledWith(1)
      expect(store.unreadCount).toBe(0)
      expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
    })

    it('does not navigate when the notification has no destination', async () => {
      apiMock.fetchNotifications.mockResolvedValue({
        notifications: [mention(1, { postId: null, communityName: null })],
        nextCursor: null,
      })
      const wrapper = mountWithStore(NotificationBell)
      await wrapper.find('button.bell').trigger('click')
      await flushPromises()

      await wrapper.find('button.item').trigger('click')
      await flushPromises()

      expect(routerMock.push).not.toHaveBeenCalled()
      expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
    })

    it('closes on Escape and on a click outside', async () => {
      const wrapper = mountWithStore(NotificationBell)
      await wrapper.find('button.bell').trigger('click')
      expect(wrapper.find('[role="dialog"]').exists()).toBe(true)

      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
      await flushPromises()
      expect(wrapper.find('[role="dialog"]').exists()).toBe(false)

      await wrapper.find('button.bell').trigger('click')
      document.body.click()
      await flushPromises()
      expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
    })

    it('raises the badge when a realtime notification arrives', async () => {
      const wrapper = mountWithStore(NotificationBell)
      await flushPromises()

      pushFromStream(mention(7))
      await flushPromises()

      expect(wrapper.find('.unread-badge').text()).toBe('1')
    })
  })

  describe('NotificationToast', () => {
    it('is hidden until a realtime notification arrives, then shows its text', async () => {
      const wrapper = mountWithStore(NotificationToast)
      store.connect()
      expect(wrapper.find('.toast').exists()).toBe(false)

      pushFromStream(mention(7, { content: 'user2 mentioned you in a post' }))
      await flushPromises()

      expect(wrapper.find('.toast').exists()).toBe(true)
      expect(wrapper.find('.message').text()).toBe('user2 mentioned you in a post')
    })

    it('uses the important style for important notifications', async () => {
      const wrapper = mountWithStore(NotificationToast)
      store.connect()

      pushFromStream(mention(7, { important: true, kind: 'BANNED' }))
      await flushPromises()

      expect(wrapper.find('.toast').classes()).toContain('important')
    })

    it('navigates to the destination, marks read and disappears when clicked', async () => {
      const wrapper = mountWithStore(NotificationToast)
      store.connect()
      pushFromStream(mention(7))
      await flushPromises()

      await wrapper.find('.message').trigger('click')
      await flushPromises()

      expect(routerMock.push).toHaveBeenCalledWith('/community/algorithms/posts/5')
      expect(apiMock.markNotificationRead).toHaveBeenCalledWith(7)
      expect(wrapper.find('.toast').exists()).toBe(false)
    })

    it('can be dismissed without navigating', async () => {
      const wrapper = mountWithStore(NotificationToast)
      store.connect()
      pushFromStream(mention(7))
      await flushPromises()

      await wrapper.find('.close').trigger('click')
      await flushPromises()

      expect(routerMock.push).not.toHaveBeenCalled()
      expect(wrapper.find('.toast').exists()).toBe(false)
    })
  })

  describe('NotificationItem', () => {
    it('marks an unread item and makes the actor name and community bold', () => {
      const wrapper = mountWithStore(NotificationItem, {
        props: { notification: mention(1, { content: 'user2 posted in c/algorithms', kind: 'NEW_POST' }) },
      })

      expect(wrapper.find('button').classes()).toContain('unread')
      expect(wrapper.find('.sr').text()).toContain('Unread')
      expect(wrapper.findAll('strong').map((element) => element.text())).toEqual(['user2', 'c/algorithms'])
    })

    it('has no unread marker once read', () => {
      const wrapper = mountWithStore(NotificationItem, { props: { notification: mention(1, { read: true }) } })

      expect(wrapper.find('button').classes()).not.toContain('unread')
      expect(wrapper.find('.sr').exists()).toBe(false)
    })

    it('emits open with the notification when clicked', async () => {
      const item = mention(1)
      const wrapper = mountWithStore(NotificationItem, { props: { notification: item } })

      await wrapper.find('button').trigger('click')

      expect(wrapper.emitted('open')[0]).toEqual([item])
    })

    it('does not break on an actor name that contains regular-expression characters', () => {
      const wrapper = mountWithStore(NotificationItem, {
        props: { notification: mention(1, { actorName: 'a.b(c)+', content: 'a.b(c)+ followed you' }) },
      })

      expect(wrapper.find('strong').text()).toBe('a.b(c)+')
    })
  })

  describe('NotificationList', () => {
    it('loads on mount and groups items under a date heading', async () => {
      apiMock.fetchNotifications.mockResolvedValue({ notifications: [mention(1), mention(2)], nextCursor: null })
      const wrapper = mountWithStore(NotificationList)
      await flushPromises()

      expect(apiMock.fetchNotifications).toHaveBeenCalledTimes(1)
      expect(wrapper.find('.group-title').text()).toBe('Today')
      expect(wrapper.findAllComponents(NotificationItem)).toHaveLength(2)
    })

    it('switches category when a tab is clicked', async () => {
      const wrapper = mountWithStore(NotificationList)
      await flushPromises()

      await wrapper.findAll('[role="tab"]')[1].trigger('click')
      await flushPromises()

      expect(store.category).toBe('activity')
      expect(apiMock.fetchNotifications).toHaveBeenLastCalledWith({ before: null, category: 'activity', unread: false })
    })

    it('toggles the unread-only filter', async () => {
      const wrapper = mountWithStore(NotificationList)
      await flushPromises()

      await wrapper.find('[role="switch"]').trigger('click')
      await flushPromises()

      expect(store.unreadOnly).toBe(true)
    })

    it('marks everything read from the header button', async () => {
      apiMock.markAllNotificationsRead.mockResolvedValue()
      apiMock.fetchNotifications.mockResolvedValue({ notifications: [mention(1)], nextCursor: null })
      const wrapper = mountWithStore(NotificationList)
      await flushPromises()

      await wrapper.find('.text-btn').trigger('click')
      await flushPromises()

      expect(apiMock.markAllNotificationsRead).toHaveBeenCalledTimes(1)
      expect(wrapper.find('button.item').classes()).not.toContain('unread')
    })

    it('offers Load more only while there is a next page, and fetches it', async () => {
      apiMock.fetchNotifications.mockResolvedValueOnce({ notifications: [mention(2)], nextCursor: 2 })
      const wrapper = mountWithStore(NotificationList)
      await flushPromises()
      apiMock.fetchNotifications.mockResolvedValueOnce({ notifications: [mention(1)], nextCursor: null })

      await wrapper.find('.more').trigger('click')
      await flushPromises()

      expect(apiMock.fetchNotifications).toHaveBeenLastCalledWith({ before: 2, category: '', unread: false })
      expect(wrapper.findAllComponents(NotificationItem)).toHaveLength(2)
      expect(wrapper.find('.more').exists()).toBe(false)
    })

    it('shows an alert with the error message when loading fails', async () => {
      apiMock.fetchNotifications.mockRejectedValue(new Error('Could not load notifications'))
      const wrapper = mountWithStore(NotificationList)
      await flushPromises()

      expect(wrapper.find('[role="alert"]').text()).toBe('Could not load notifications')
    })
  })
})
