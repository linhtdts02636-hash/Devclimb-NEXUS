// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import NotFoundPage from '../NotFoundPage.vue'

const pushMock = vi.fn()
const backMock = vi.fn()
const initializeMock = vi.fn()

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('vue-router', () => ({
  useRoute: () => ({ fullPath: '/missing/route?tab=1' }),
  useRouter: () => ({ push: pushMock, back: backMock }),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../stores/authStore', () => ({
  useAuthStore: () => ({
    status: 'guest',
    initialize: initializeMock,
  }),
}))

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('NotFoundPage', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('renders 404 details with requested path and copies trace', async () => {
    const writeText = vi.fn().mockResolvedValue()
    Object.assign(navigator, { clipboard: { writeText } })

    const wrapper = mount(NotFoundPage, {
      global: {
        stubs: {
          UserNavbar: true,
          GuestNavbar: true,
          SiteFooter: true,
          RouterLink: {
            template: '<a><slot /></a>',
          },
        },
      },
    })

    expect(initializeMock).toHaveBeenCalled()
    expect(wrapper.text()).toContain('404')
    expect(wrapper.text()).toContain('Page Not Found')
    expect(wrapper.text()).toContain('/missing/route?tab=1')

    await wrapper.find('.trace-copy').trigger('click')
    expect(writeText).toHaveBeenCalledWith('path: "/missing/route?tab=1"\nstatus: 404 NOT_FOUND')
  })
})
