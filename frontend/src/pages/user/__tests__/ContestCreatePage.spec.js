// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import ContestCreatePage from '../ContestCreatePage.vue'
import RichTextEditor from '../../../components/common/RichTextEditor.vue'

vi.mock('vue-router', () => ({
  RouterLink: { template: '<a><slot /></a>' },
  useRoute: () => ({ params: { name: 'devclimb' }, query: {} }),
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}))

vi.mock('../../../features/community/communityApi', () => ({
  fetchCommunity: vi.fn().mockResolvedValue({
    id: 1,
    name: 'devclimb',
    membership: { permissions: ['RUN_CONTESTS'] },
  }),
}))

vi.mock('../../../features/contest/contestApi', () => ({
  createContest: vi.fn().mockResolvedValue({ id: 77 }),
  deleteContest: vi.fn(),
  fetchContest: vi.fn(),
  fetchContestPuzzles: vi.fn().mockResolvedValue([]),
  updateContest: vi.fn(),
}))

vi.mock('../../../stores/authStore', () => ({
  useAuthStore: () => ({
    profile: { id: 1, name: 'Linh' },
    initialize: vi.fn(),
  }),
}))

// Kiểm thử ContestCreatePage dùng RichTextEditor (type="puzzle", không tiêu đề) và chặn mô tả HTML rỗng.
describe('ContestCreatePage', () => {
  it('hiển thị RichTextEditor cho mô tả cuộc thi và chặn HTML rỗng khi tạo', async () => {
    const wrapper = mount(ContestCreatePage, {
      global: {
        stubs: {
          UserNavbar: true,
          SiteFooter: true,
          Avatar: true,
          PuzzleCatalog: true,
          ImageUploadField: true,
        },
      },
    })
    await flushPromises()

    const rte = wrapper.findComponent(RichTextEditor)
    expect(rte.exists()).toBe(true)
    expect(rte.props('type')).toBe('puzzle')
    expect(rte.props('showTitle')).toBe(false)

    await wrapper.find('.hero-title-input').setValue('Weekly Contest')
    rte.vm.$emit('update:modelValue', '<p></p>')
    await wrapper.vm.$nextTick()

    await wrapper.find('.hero-actions .btn.p').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('Please enter a contest description.')
    wrapper.unmount()
  })
})
