// @vitest-environment jsdom
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { setActivePinia, createPinia } from 'pinia'
import PostComposerModal from '../PostComposerModal.vue'
import RichTextEditor from '../../../../components/common/RichTextEditor.vue'

const mocks = vi.hoisted(() => ({
  createPost: vi.fn(),
  createPuzzlePost: vi.fn(),
  updatePost: vi.fn(),
  uploadPostAttachment: vi.fn(),
  fetchRoles: vi.fn(),
  describeApiError: vi.fn((error) => ({ message: error?.message ?? 'Lỗi không xác định' })),
}))

// Stub BaseModal chỉ render default slot (nội dung form) để tránh phụ thuộc
// vào <dialog> (không có trong jsdom) và các slot phức tạp (footer).
vi.mock('../../../../components/common/BaseModal.vue', () => ({
  default: {
    template: '<div class="stub-base-modal"><slot /><slot name="footer" /></div>',
    props: ['open', 'size', 'close-on-backdrop'],
    emits: ['update:open'],
  },
}))

const mockedCreatePost = mocks.createPost
const mockedCreatePuzzlePost = mocks.createPuzzlePost
const mockedUpdatePost = mocks.updatePost
const mockedUploadPostAttachment = mocks.uploadPostAttachment
const mockedFetchRoles = mocks.fetchRoles

// Mock module postApi: các hàm gọi API tạo/sửa post và upload đính kèm.
vi.mock('../../postApi', () => ({
  createPost: mocks.createPost,
  createPuzzlePost: mocks.createPuzzlePost,
  updatePost: mocks.updatePost,
  uploadPostAttachment: mocks.uploadPostAttachment,
}))
// Mock module communityApi: hàm lấy vai trò cộng đồng.
vi.mock('../../../community/communityApi', () => ({
  fetchRoles: mocks.fetchRoles,
}))
// Mock store auth: người dùng đã đăng nhập có id = 7.
vi.mock('../../../../stores/authStore', () => ({
  useAuthStore: () => ({ profile: { id: 7 } }),
}))
// Mock module apiClient: hàm chuyển đổi lỗi API thành thông báo.
vi.mock('../../../../config/apiClient', () => ({
  describeApiError: mocks.describeApiError,
}))
// Khởi tạo Pinia cho store authStore khi mount component.
setActivePinia(createPinia())

// Mock module mentions: các hàm gợi ý @mention (không dùng trong test này).
vi.mock('../../mentions', () => ({
  suggestMentions: vi.fn(() => []),
  findActiveMention: vi.fn(() => null),
  formatMentionToken: vi.fn((c) => `@${c.name}`),
  tokensToDisplay: vi.fn((text) => ({ text, mentions: [] })),
}))

// Props mặc định cho component PostComposerModal trong các test.
const baseProps = {
  open: true,
  communityId: 10,
  post: null,
  canAttachFiles: false,
  members: [],
  communityName: 'devclimb',
  canMentionEveryone: false,
}

// Helper mount component PostComposerModal với props tùy chọn.
function mountModal(overrides = {}) {
  return mount(PostComposerModal, {
    props: { ...baseProps, ...overrides },
    attachTo: document.body,
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.describeApiError.mockImplementation((error) => ({
    message: error?.message ?? 'Lỗi không xác định',
  }))
  mockedCreatePost.mockResolvedValue({ id: 100, title: 'T', content: 'C' })
  mockedCreatePuzzlePost.mockResolvedValue({ id: 200, title: 'T', content: 'C' })
  mockedUpdatePost.mockResolvedValue({ id: 1, title: 'T', content: 'C' })
  mockedUploadPostAttachment.mockResolvedValue({ id: 1, url: 'u.png' })
  mockedFetchRoles.mockResolvedValue([])
})

afterEach(() => {
  vi.restoreAllMocks()
})

describe('PostComposerModal', () => {
  // Tạo bài trong cộng đồng: gọi createPost với communityId, tiêu đề, nội dung, attachments.
  it('tạo bài trong cộng đồng: gọi createPost và phát sinh created', async () => {
    const wrapper = mountModal()
    await flushPromises()
    const rte = wrapper.findComponent(RichTextEditor)
    await wrapper.find('[data-test="rte-title-input"]').setValue('Tiêu đề')
    rte.vm.$emit('update:modelValue', '<p>Nội dung bài</p>')
    await wrapper.vm.$nextTick()

    wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mockedCreatePost).toHaveBeenCalledWith(10, {
      title: 'Tiêu đề',
      content: '<p>Nội dung bài</p>',
      attachments: [],
    })
    expect(wrapper.emitted('created')).toBeTruthy()
  })

  // Tạo bài puzzle: gọi createPuzzlePost, không gọi uploadPostAttachment (puzzle không upload file qua composer này).
  it('tạo bài puzzle: gọi createPuzzlePost, không gọi uploadPostAttachment', async () => {
    const wrapper = mountModal({ communityId: null, puzzleId: 5 })
    await flushPromises()
    const rte = wrapper.findComponent(RichTextEditor)
    await wrapper.find('[data-test="rte-title-input"]').setValue('Puzzle')
    rte.vm.$emit('update:modelValue', '<p>Giải</p>')
    await wrapper.vm.$nextTick()

    wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mockedCreatePuzzlePost).toHaveBeenCalledWith(5, {
      title: 'Puzzle',
      content: '<p>Giải</p>',
    })
    expect(mockedUploadPostAttachment).not.toHaveBeenCalled()
    expect(wrapper.emitted('created')).toBeTruthy()
  })

  // Chỉnh sửa bài: gọi updatePost với postId và dữ liệu mới, phát sinh updated.
  it('chỉnh sửa bài: gọi updatePost và phát sinh updated', async () => {
    const wrapper = mountModal({
      post: { id: 3, title: 'Cũ', content: '<p>Cũ content</p>' },
    })
    await flushPromises()
    const rte = wrapper.findComponent(RichTextEditor)
    await wrapper.find('[data-test="rte-title-input"]').setValue('Mới')
    rte.vm.$emit('update:modelValue', '<p>Mới content</p>')
    await wrapper.vm.$nextTick()

    wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mockedUpdatePost).toHaveBeenCalledWith(3, {
      title: 'Mới',
      content: '<p>Mới content</p>',
    })
    expect(wrapper.emitted('updated')).toBeTruthy()
  })

  // Nội dung trống: hiện thông báo lỗi và không gọi API.
  it('nội dung trống hiện lỗi và không gọi API', async () => {
    const wrapper = mountModal()
    await flushPromises()
    const rte = wrapper.findComponent(RichTextEditor)
    rte.vm.$emit('update:modelValue', '<p></p>')
    await wrapper.vm.$nextTick()
    wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mockedCreatePost).not.toHaveBeenCalled()
    expect(wrapper.find('.composer__error').exists()).toBe(true)
    expect(wrapper.text()).toContain('Post content cannot be empty.')
  })

  // Lỗi API: hiện thông báo lỗi trong composer__error.
  it('lỗi API hiển thị composer__error', async () => {
    mockedCreatePost.mockRejectedValue(new Error('boom'))
    const wrapper = mountModal()
    await flushPromises()
    const rte = wrapper.findComponent(RichTextEditor)
    await wrapper.find('[data-test="rte-title-input"]').setValue('T')
    rte.vm.$emit('update:modelValue', '<p>C</p>')
    await wrapper.vm.$nextTick()
    wrapper.find('form').trigger('submit')
    await flushPromises()
    await wrapper.vm.$nextTick()

    expect(wrapper.find('.composer__error').exists()).toBe(true)
    expect(wrapper.text()).toContain('boom')
  })

  // Đính kèm file quá kích thước: hiện attachmentProblems và không gọi upload.
  it('đính kèm file quá kích thước hiện attachmentProblems và không upload', async () => {
    const wrapper = mountModal()
    const big = new ArrayBuffer(6 * 1024 * 1024)
    const file = new File([big], 'big.png', { type: 'image/png' })
    const input = wrapper.find('input[type="file"]').element
    Object.defineProperty(input, 'files', { value: [file], configurable: true })
    wrapper.find('input[type="file"]').trigger('change')
    await flushPromises()

    expect(wrapper.find('.composer__problems').exists()).toBe(true)
    expect(mockedUploadPostAttachment).not.toHaveBeenCalled()
  })

  // Mở modal ở chế độ edit: điền form từ dữ liệu post cũ.
  it('mở modal ở chế độ edit điền form từ post', async () => {
    const wrapper = mountModal({
      post: { id: 9, title: 'Old title', content: '<p>Old content</p>' },
    })
    await flushPromises()
    await wrapper.vm.$nextTick()
    const rte = wrapper.findComponent(RichTextEditor)
    expect(wrapper.find('[data-test="rte-title-input"]').element.value).toBe('Old title')
    expect(rte.props('modelValue')).toBe('<p>Old content</p>')
    expect(wrapper.find('.composer__context').text()).toContain('Edit')
  })

  // Nút Post bị disable khi chưa có nội dung (canSubmit = false).
  it('nút Post bị disable khi chưa có nội dung', () => {
    const wrapper = mountModal()
    expect(wrapper.find('button[type="submit"].p').attributes('disabled')).toBeDefined()
  })
})
