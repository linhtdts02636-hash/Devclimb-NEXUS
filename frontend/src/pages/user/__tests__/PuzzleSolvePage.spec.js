// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  routeParams: { id: '10' },
  fetchPuzzle: vi.fn(),
  createCodeEditor: vi.fn(() => ({
    getValue: () => 'print(1)',
    setValue: vi.fn(),
    setLanguage: vi.fn(),
    destroy: vi.fn(),
  })),
  submit: vi.fn(),
}))

vi.mock('vue-router', () => ({
  RouterLink: { props: ['to'], template: '<a><slot /></a>' },
  useRoute: () => ({ params: mocks.routeParams }),
}))

vi.mock('../../../features/puzzle/puzzleApi', () => ({
  fetchPuzzle: mocks.fetchPuzzle,
}))

vi.mock('../../../features/editor/codeEditor', () => ({
  EDITOR_LANGUAGES: [{ id: 'python', label: 'Python', fileName: 'solution.py' }],
  buildStarter: () => 'def solve():\n  pass',
  createCodeEditor: mocks.createCodeEditor,
  getEditorLanguage: () => ({ id: 'python', label: 'Python', fileName: 'solution.py' }),
}))

vi.mock('../../../features/submission/submissionApi', () => ({
  getBackendLanguageId: () => 1,
  getEditorLanguageId: () => 'python',
}))

vi.mock('../../../features/submission/usePuzzleSubmission', async () => {
  const { computed, ref } = await import('vue')
  return {
    usePuzzleSubmission: () => ({
      authReady: Promise.resolve(true),
      puzzleId: computed(() => Number(mocks.routeParams.id)),
      submission: ref(null),
      isSubmitting: ref(false),
      testRows: ref([]),
      verdictTone: ref(''),
      verdictLabel: ref(''),
      summaryLabel: ref(''),
      runtimeLabel: ref(''),
      memoryLabel: ref(''),
      progressStyle: ref({}),
      resultDetails: ref([]),
      submit: mocks.submit,
    }),
  }
})

import PuzzleSolvePage from '../PuzzleSolvePage.vue'
import { useAuthStore } from '../../../stores/authStore'

// Kiểm thử trang giải puzzle PuzzleSolvePage: tải đề bài, chuyển tab và báo lỗi khi tải thất bại.
describe('PuzzleSolvePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    const auth = useAuthStore()
    auth.status = 'authenticated'
    auth.profile = { id: 2, name: 'Linh' }
    auth.initialize = vi.fn().mockResolvedValue(true)
  })

  const globalStubs = {
    stubs: {
      UserNavbar: { template: '<nav />' },
      PuzzleDiscussion: { template: '<div class="discussion-stub" />' },
      PuzzleSubmissions: { template: '<div class="submissions-stub" />' },
      RouterLink: { props: ['to'], template: '<a><slot /></a>' },
    },
  }

  it('tải đề bài puzzle, khởi tạo editor và chuyển giữa các tab', async () => {
    mocks.routeParams = { id: '10' }
    mocks.fetchPuzzle.mockResolvedValue({
      id: 10,
      title: 'Two Sum',
      content: 'Find two numbers.',
      difficulty: 'EASY',
      communityName: 'algo',
      languages: [{ languageId: 1, functionHeader: 'def two_sum(nums, target):' }],
      tags: ['arrays'],
    })

    const wrapper = mount(PuzzleSolvePage, {
      global: globalStubs,
    })
    await flushPromises()

    expect(wrapper.text()).toContain('Two Sum')
    expect(mocks.createCodeEditor).toHaveBeenCalled()

    const discTab = wrapper.findAll('button').find((b) => b.text().includes('Discussions'))
    await discTab.trigger('click')
    expect(wrapper.find('.discussion-stub').exists()).toBe(true)
  })

  it('hiển thị thông báo lỗi khi fetchPuzzle thất bại', async () => {
    mocks.routeParams = { id: '99' }
    mocks.fetchPuzzle.mockRejectedValueOnce(new Error('failed'))

    const wrapper = mount(PuzzleSolvePage, {
      global: globalStubs,
    })
    await flushPromises()

    expect(wrapper.text().toLowerCase()).toContain('could not')
  })
})
