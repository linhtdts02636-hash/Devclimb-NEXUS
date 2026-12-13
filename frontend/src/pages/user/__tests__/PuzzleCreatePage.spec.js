// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import PuzzleCreatePage from '../PuzzleCreatePage.vue'
import RichTextEditor from '../../../components/common/RichTextEditor.vue'

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { name: 'devclimb' }, query: {} }),
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}))

vi.mock('../../../features/community/communityApi', () => ({
  fetchCommunity: vi.fn().mockResolvedValue({
    id: 1,
    name: 'devclimb',
    membership: { permissions: ['CREATE_PUZZLES'] },
  }),
}))

vi.mock('../../../features/puzzle/puzzleApi', () => ({
  createPuzzle: vi.fn().mockResolvedValue({ id: 42 }),
  fetchTags: vi.fn().mockResolvedValue([]),
  invalidateTags: vi.fn(),
}))

vi.mock('../../../features/editor/codeEditor', () => ({
  EDITOR_LANGUAGES: [{ id: 'python', label: 'Python' }],
  createCodeEditor: vi.fn(() => ({
    state: { doc: { toString: () => '' } },
    getValue: vi.fn(() => ''),
    destroy: vi.fn(),
  })),
  getEditorLanguage: vi.fn(() => ({ id: 'python', label: 'Python' })),
}))

vi.mock('../../../features/editor/defaultHeaders', () => ({
  DEFAULT_FUNCTION_HEADERS: { python: 'def solve():\n    pass' },
}))

vi.mock('../../../features/submission/submissionApi', () => ({
  getBackendLanguageId: vi.fn(() => 71),
}))

// Kiểm thử PuzzleCreatePage dùng RichTextEditor (không tiêu đề, type="puzzle") và kiểm tra rỗng cho HTML.
describe('PuzzleCreatePage', () => {
  it('hiển thị RichTextEditor cho nội dung puzzle và chặn HTML rỗng khi tạo', async () => {
    const wrapper = mount(PuzzleCreatePage, {
      global: {
        stubs: {
          UserNavbar: true,
          Avatar: true,
          RouterLink: true,
        },
      },
    })
    await flushPromises()

    const rte = wrapper.findComponent(RichTextEditor)
    expect(rte.exists()).toBe(true)
    expect(rte.props('type')).toBe('puzzle')
    expect(rte.props('showTitle')).toBe(false)

    rte.vm.$emit('update:modelValue', '<p></p>')
    await wrapper.vm.$nextTick()

    await wrapper.find('.primary-btn').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('Puzzle statement is required.')
    wrapper.unmount()
  })
})
