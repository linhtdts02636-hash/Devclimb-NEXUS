// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const authStoreMock = vi.hoisted(() => ({
  status: 'authenticated',
  profile: { id: 7, name: 'Alex Thorne', imageUrl: '' },
  initialize: vi.fn().mockResolvedValue(),
}))
const communityApiMock = vi.hoisted(() => ({
  fetchCommunity: vi.fn(),
  fetchCommunityPuzzles: vi.fn(),
  fetchMembers: vi.fn(),
  joinCommunity: vi.fn(),
  leaveCommunity: vi.fn(),
}))
const communityTagApiMock = vi.hoisted(() => ({
  fetchCommunityTagList: vi.fn(),
}))
const postApiMock = vi.hoisted(() => ({
  createPost: vi.fn(),
  deletePost: vi.fn(),
  getPinnedPosts: vi.fn(),
  getPosts: vi.fn(),
  setPostPinned: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { name: 'algorithms' } }),
  useRouter: () => ({ push: vi.fn() }),
}))
vi.mock('../../../stores/authStore', () => ({ useAuthStore: () => authStoreMock }))
vi.mock('../../../features/community/communityApi', () => communityApiMock)
vi.mock('../../../features/community/communityTagApi', () => communityTagApiMock)
vi.mock('../../../features/post/postApi', () => postApiMock)
vi.mock('../../../features/notification/notificationApi', () => ({
  fetchCommunitySubscription: vi.fn().mockResolvedValue(false),
  setCommunitySubscription: vi.fn().mockResolvedValue(true),
}))
vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({ message: error?.response?.data?.message || error?.message || 'Error' }),
}))

import CommunityPage from '../CommunityPage.vue'

const MEMBER_COMMUNITY = {
  id: 10,
  name: 'algorithms',
  isPublic: true,
  memberCount: 25,
  shoutout: 'Graph and DP discussions.',
  createdAt: '2026-01-01T00:00:00Z',
  membership: {
    isMember: true,
    isOwner: false,
    isBanned: false,
    permissions: [],
  },
}

const stubs = {
  UserNavbar: true,
  CommunitySidebar: true,
  MyWarnings: true,
  PinnedPosts: { props: ['posts'], template: '<div data-test="pinned-posts">{{ posts.length }}</div>' },
  PostList: {
    props: ['posts'],
    template: '<div data-test="post-list"><article v-for="p in posts" :key="p.id">{{ p.title }}</article></div>',
  },
  PostComposerModal: true,
  PostWarnDialog: true,
  PuzzleCatalog: true,
  CommunityContests: true,
  RoleList: true,
  CommunitySideCards: true,
  SubscribeBellButton: true,
  Avatar: true,
  BaseModal: true,
  RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' },
  RichTextEditor: {
    props: {
      modelValue: { type: String, default: '' },
      title: { type: String, default: '' },
      showTitle: { type: Boolean, default: false },
      collapsible: { type: Boolean, default: false },
      active: { type: Boolean, default: true },
      disabled: { type: Boolean, default: false },
    },
    emits: ['update:modelValue', 'update:title', 'update:active'],
    template:
      '<div data-test="rich-editor" :data-show-title="String(showTitle)" :data-active="String(active)" @click="$emit(\'update:active\', true)">' +
      '<input data-test="stub-title" :value="title" @input="$emit(\'update:title\', $event.target.value)" />' +
      '<textarea data-test="stub-content" :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)" />' +
      '<slot name="footer" />' +
      '</div>',
  },
}

async function mountPage() {
  const wrapper = mount(CommunityPage, { global: { stubs } })
  await flushPromises()
  return wrapper
}

describe('CommunityPage inline RichTextEditor', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    globalThis.IntersectionObserver = class {
      observe() {}
      disconnect() {}
    }
    authStoreMock.status = 'authenticated'
    authStoreMock.profile = { id: 7, name: 'Alex Thorne', imageUrl: '' }
    communityApiMock.fetchCommunity.mockResolvedValue(MEMBER_COMMUNITY)
    communityApiMock.fetchMembers.mockResolvedValue([])
    communityTagApiMock.fetchCommunityTagList.mockResolvedValue([])
    postApiMock.getPinnedPosts.mockResolvedValue([])
    postApiMock.getPosts.mockResolvedValue({
      posts: [{ id: 1, title: 'Existing post', content: '<p>Hello</p>' }],
      nextCursor: null,
    })
    postApiMock.createPost.mockResolvedValue({
      id: 2,
      title: 'New rich post',
      content: '<p><strong>Body</strong></p>',
    })
  })

  it('bỏ nút Create post ở header và hiển thị RichTextEditor ở đầu tab Posts cho thành viên', async () => {
    const wrapper = await mountPage()

    expect(wrapper.text()).not.toContain('Create post')
    const composer = wrapper.find('[data-test="inline-post-composer"]')
    expect(composer.exists()).toBe(true)
    const editor = wrapper.find('[data-test="rich-editor"]')
    expect(editor.attributes('data-show-title')).toBe('true')
    expect(editor.attributes('data-active')).toBe('false')
    expect(editor.find('[data-test="inline-post-submit"]').exists()).toBe(true)

    await editor.trigger('click')
    expect(editor.attributes('data-active')).toBe('true')

    const postsContainer = wrapper.find('.posts')
    const html = postsContainer.html()
    expect(html.indexOf('inline-post-composer')).toBeLessThan(html.indexOf('pinned-posts'))
    expect(html.indexOf('pinned-posts')).toBeLessThan(html.indexOf('post-list'))
  })

  it('ẩn trình soạn thảo nội tuyến với người chưa tham gia cộng đồng', async () => {
    communityApiMock.fetchCommunity.mockResolvedValue({
      ...MEMBER_COMMUNITY,
      membership: { isMember: false, isOwner: false, isBanned: false, permissions: [] },
    })

    const wrapper = await mountPage()

    expect(wrapper.find('[data-test="inline-post-composer"]').exists()).toBe(false)
  })

  it('từ chối nội dung rỗng và đăng bài thành công từ RichTextEditor nội tuyến', async () => {
    const wrapper = await mountPage()

    await wrapper.find('[data-test="rich-editor"]').trigger('click')
    await wrapper.find('[data-test="stub-content"]').setValue('<p>   </p>')
    await wrapper.find('[data-test="inline-post-composer"]').trigger('submit')
    expect(wrapper.find('.inline-composer__error').text()).toBe('Write something before posting.')
    expect(postApiMock.createPost).not.toHaveBeenCalled()

    await wrapper.find('[data-test="stub-title"]').setValue('New rich post')
    await wrapper.find('[data-test="stub-content"]').setValue('<p><strong>Body</strong></p>')
    await wrapper.find('[data-test="inline-post-composer"]').trigger('submit')
    await flushPromises()

    expect(postApiMock.createPost).toHaveBeenCalledWith(10, {
      title: 'New rich post',
      content: '<p><strong>Body</strong></p>',
      attachments: [],
    })
    expect(wrapper.find('[data-test="post-list"]').text()).toContain('New rich post')
    expect(wrapper.find('[data-test="stub-title"]').element.value).toBe('')
    expect(wrapper.find('[data-test="stub-content"]').element.value).toBe('')
    expect(wrapper.find('[data-test="rich-editor"]').attributes('data-active')).toBe('false')
  })

  it('bấm ra ngoài khi chưa nhập gì thì thu gọn về idle, có nội dung thì giữ nguyên active', async () => {
    const wrapper = await mountPage()
    const editor = wrapper.find('[data-test="rich-editor"]')

    await editor.trigger('click')
    expect(editor.attributes('data-active')).toBe('true')

    document.body.click()
    await flushPromises()
    expect(editor.attributes('data-active')).toBe('false')

    await editor.trigger('click')
    await wrapper.find('[data-test="stub-title"]').setValue('Draft title')
    document.body.click()
    await flushPromises()
    expect(editor.attributes('data-active')).toBe('true')
  })

  it('từ chối bài viết vượt quá 2000 ký tự mà không gọi API', async () => {
    const wrapper = await mountPage()

    await wrapper.find('[data-test="rich-editor"]').trigger('click')
    await wrapper.find('[data-test="stub-content"]').setValue(`<p>${'a'.repeat(2000)}</p>`)
    await wrapper.find('[data-test="inline-post-composer"]').trigger('submit')

    expect(wrapper.find('.inline-composer__error').text()).toBe('Post content can be at most 2000 characters long.')
    expect(postApiMock.createPost).not.toHaveBeenCalled()
  })
})
