// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent } from 'vue'
import { mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  route: { params: { id: '42' } },
  push: vi.fn(),
  initialize: vi.fn(),
  authStatus: 'authenticated',
  submitSolution: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('vue-router', () => ({
  useRoute: () => mocks.route,
  useRouter: () => ({ push: mocks.push }),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../stores/authStore', () => ({
  useAuthStore: () => ({
    get status() {
      return mocks.authStatus
    },
    initialize: mocks.initialize,
  }),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../submissionApi', () => ({
  submitSolution: mocks.submitSolution,
}))

import { usePuzzleSubmission } from '../usePuzzleSubmission'

function mountComposable({ code = 'print(1)', languageId = 1 } = {}) {
  let state
  const Host = defineComponent({
    setup() {
      state = usePuzzleSubmission({
        getCode: () => code,
        getLanguageId: () => languageId,
      })
      return () => null
    },
  })
  mount(Host)
  return state
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('usePuzzleSubmission', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.route.params.id = '42'
    mocks.authStatus = 'authenticated'
    mocks.initialize.mockResolvedValue()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chấm bài ACCEPTED và định dạng thời gian, bộ nhớ, testRows', async () => {
    mocks.submitSolution.mockResolvedValue({
      passed: true,
      message: 'Accepted',
      testPassed: 2,
      testCount: 2,
      time: 0.025,
      memory: 2048,
      tests: [
        { index: 1, status: 'Accepted', time: '0.005', passed: true },
        { index: 2, status: 'Accepted', time: '0.025', passed: true },
      ],
      failed: [],
    })

    const state = mountComposable({ code: 'def solve(): pass', languageId: 1 })
    await state.submit()

    expect(mocks.submitSolution).toHaveBeenCalledWith({ puzzleId: 42, languageId: 1, code: 'def solve(): pass' })
    expect(state.verdictTone.value).toBe('accepted')
    expect(state.summaryLabel.value).toBe('Accepted · 2/2 tests')
    expect(state.runtimeLabel.value).toBe('25 ms')
    expect(state.memoryLabel.value).toBe('2.0 MB')
    expect(state.testRows.value[0].timeLabel).toBe('5.0 ms')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('hiển thị chi tiết testcase lỗi và compileOutput khi bài không đạt', async () => {
    mocks.submitSolution.mockResolvedValue({
      passed: false,
      message: 'Wrong Answer',
      testPassed: 0,
      testCount: 1,
      time: 0,
      memory: 0,
      tests: [{ index: 1, status: 'Wrong Answer', time: '0', passed: false }],
      failed: [{ index: 1, input: '1 2', expected: '3', got: '2' }],
      compileOutput: 'warning: unused',
    })

    const state = mountComposable()
    await state.submit()

    expect(state.verdictTone.value).toBe('failed')
    expect(state.testRows.value[0].label).toBe('case 1 · 1 2')
    expect(state.resultDetails.value).toContain('Expected:\n3')
    expect(state.resultDetails.value).toContain('Compiler output:\nwarning: unused')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chặn gửi khi thiếu puzzleId hoặc languageId và chuyển /login khi gặp 401', async () => {
    mocks.route.params.id = 'invalid'
    const badPuzzle = mountComposable()
    await badPuzzle.submit()
    expect(badPuzzle.resultDetails.value).toBe('This puzzle could not be identified.')
    expect(mocks.submitSolution).not.toHaveBeenCalled()

    mocks.route.params.id = '42'
    const badLang = mountComposable({ languageId: null })
    await badLang.submit()
    expect(badLang.resultDetails.value).toBe('This language is not supported for submissions yet.')

    mocks.submitSolution.mockRejectedValue({ response: { status: 401, data: { message: 'Sign in.' } } })
    const unauth = mountComposable()
    await unauth.submit()
    expect(unauth.resultDetails.value).toBe('Sign in.')
    expect(mocks.push).toHaveBeenCalledWith('/login')
  })
})
