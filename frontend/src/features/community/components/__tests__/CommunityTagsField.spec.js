// @vitest-environment jsdom
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import CommunityTagsField from '../CommunityTagsField.vue'
import * as communityTagApi from '../../communityTagApi'

// Stub BaseModal chỉ render default slot (nội dung picker) để tránh phụ thuộc
// vào <dialog> (không có trong jsdom) và các slot phức tạp (footer).
vi.mock('../../../../components/common/BaseModal.vue', () => ({
  default: {
    template: '<div class="stub-base-modal"><slot /></div>',
    props: ['open', 'size', 'close-on-backdrop'],
    emits: ['update:open'],
  },
}))

// Mock module communityTagApi: hàm lấy danh sách tag cộng đồng.
vi.mock('../../communityTagApi', () => ({
  fetchCommunityTags: vi.fn(),
}))

// Lấy reference đến mock function để thiết lập giá trị trả về / lỗi trong từng test.
// Lưu ý: import qua namespace rồi gán, tránh vấn đề vi.mock hoisting biến module-scope.
const fetchCommunityTags = communityTagApi.fetchCommunityTags

// Danh sách tag mẫu dùng cho các test.
const tags = [
  { name: 'java', communityCount: 4 },
  { name: 'spring', communityCount: 2 },
  { name: 'backend', communityCount: 0 },
]

// Helper mount component CommunityTagsField với props tùy chọn.
function mountField(overrides = {}) {
  return mount(CommunityTagsField, {
    props: {
      modelValue: ['java'],
      disabled: false,
      ...overrides,
    },
    attachTo: document.body,
  })
}

// Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(fetchCommunityTags).mockResolvedValue(tags)
})

afterEach(() => {
  vi.restoreAllMocks()
})

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('CommunityTagsField', () => {
  // Hiển thị chip từ modelValue và số liệu "N / MAX_TAGS".
  it('hiển thị chip và số lượng modelValue / MAX_TAGS', () => {
    const wrapper = mountField({ modelValue: ['java', 'spring'] })
    expect(wrapper.findAll('.chip')).toHaveLength(2)
    expect(wrapper.text()).toContain('2 / 5')
  })

  // Bấm nút "Add tags" mở khung picker chọn tag.
  it('nút Add tags mở picker', async () => {
    const wrapper = mountField()
    wrapper.find('button.add-btn').trigger('click')
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.picker').exists()).toBe(true)
    expect(wrapper.find('.search').exists()).toBe(true)
  })

  // Mở picker thì gọi fetchCommunityTags và hiển thị danh sách tag.
  it('tải danh sách tag khi mở picker', async () => {
    const wrapper = mountField()
    wrapper.find('button.add-btn').trigger('click')
    await wrapper.vm.$nextTick()
    await flushPromises()

    expect(fetchCommunityTags).toHaveBeenCalled()
    expect(wrapper.findAll('.tag-row')).toHaveLength(3)
    expect(wrapper.text()).toContain('java')
    expect(wrapper.text()).toContain('4 communities')
  })

  // Bấm chọn tag trong picker (draft chips thay đổi).
  it('toggle tag chọn và bỏ chọn trong draft', async () => {
    const wrapper = mountField()
    wrapper.find('button.add-btn').trigger('click')
    await wrapper.vm.$nextTick()
    await flushPromises()

    // tag-row[0] là 'java' (đã có trong modelValue → bấm sẽ xóa khỏi draft),
    // tag-row[1] là 'spring' (thêm vào draft).
    wrapper.findAll('.tag-row')[1].trigger('click')
    await wrapper.vm.$nextTick()
    expect(wrapper.findAll('.picker-selected .chip')).toHaveLength(2)

    // Bấm lại 'spring' thì xóa đi, draft lại còn rỗng (chip chỉ còn modelValue).
    wrapper.findAll('.tag-row')[1].trigger('click')
    await wrapper.vm.$nextTick()
    expect(wrapper.findAll('.picker-selected .chip')).toHaveLength(1)
  })

  // Nhập từ khóa tìm kiếm lọc danh sách tag hiển thị.
  it('tìm kiếm lọc danh sách tag', async () => {
    const wrapper = mountField()
    wrapper.find('button.add-btn').trigger('click')
    await wrapper.vm.$nextTick()

    const search = wrapper.find('.search')
    await search.setValue('spring')
    expect(wrapper.findAll('.tag-row')).toHaveLength(1)
    expect(wrapper.find('.tag-name').text()).toBe('spring')
  })

  // Nhập tên tag mới rồi Enter -> tạo tag mới và hiển thị trong danh sách.
  it('enter tạo tag mới và thêm vào danh sách hiển thị', async () => {
    const wrapper = mountField()
    wrapper.find('button.add-btn').trigger('click')
    await wrapper.vm.$nextTick()

    const search = wrapper.find('.search')
    await search.setValue('newtag')
    search.trigger('keydown.enter')
    await flushPromises()
    expect(wrapper.text()).toContain('newtag')
  })

  // Bấm nút Remove trên chip -> xóa khỏi modelValue và phát sự kiện edit.
  it('nút Remove trên chip xóa tag khỏi modelValue và phát sinh edit', async () => {
    const wrapper = mountField({ modelValue: ['java'] })
    wrapper.find('.chip button').trigger('click')
    expect(wrapper.emitted('update:modelValue')).toEqual([ [[]] ])
    expect(wrapper.emitted('edit')).toBeTruthy()
  })

  // Nút Add và nút Remove bị disabled khi component ở trạng thái disabled.
  it('disabled ẩn nút Add và nút Remove bị disabled', () => {
    const wrapper = mountField({ disabled: true })
    expect(wrapper.find('button.add-btn').attributes('disabled')).toBeDefined()
    expect(wrapper.find('.chip button').attributes('disabled')).toBeDefined()
  })

  // Lỗi tải tag: hiển thị thông báo lỗi và nút "Try again" gọi lại fetchCommunityTags.
  it('lỗi tải tag hiện trạng thái lỗi và nút Try again', async () => {
    vi.mocked(fetchCommunityTags).mockRejectedValue(new Error('down'))
    const wrapper = mountField()
    wrapper.find('button.add-btn').trigger('click')
    await wrapper.vm.$nextTick()
    await flushPromises()

    expect(wrapper.find('.list-state').exists()).toBe(true)
    expect(wrapper.find('button.retry').exists()).toBe(true)
    wrapper.find('button.retry').trigger('click')
    await flushPromises()
    expect(fetchCommunityTags).toHaveBeenCalledTimes(2)
  })
})
