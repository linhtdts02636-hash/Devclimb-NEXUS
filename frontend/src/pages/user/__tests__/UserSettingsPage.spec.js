// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import RichTextEditor from '../../../components/common/RichTextEditor.vue'

const routerMock = vi.hoisted(() => ({ push: vi.fn() }))
const authStoreMock = vi.hoisted(() => ({
  profile: { id: 7, name: 'Alex Thorne', email: 'alex@example.com', imageUrl: '' },
  logout: vi.fn(),
}))
const userApiMock = vi.hoisted(() => ({
  fetchUserProfile: vi.fn(),
  updateMyProfile: vi.fn(),
  fetchMyWarnings: vi.fn(),
  updateMyEmail: vi.fn(),
  deactivateMyAccount: vi.fn(),
}))
const authServiceMock = vi.hoisted(() => ({
  hasPasswordProvider: vi.fn(),
  changePassword: vi.fn(),
}))
const uploadApiMock = vi.hoisted(() => ({
  uploadImage: vi.fn(),
}))

vi.mock('vue-router', () => ({ useRouter: () => routerMock }))
vi.mock('../../../stores/authStore', () => ({ useAuthStore: () => authStoreMock }))
vi.mock('../../../features/user/userApi', () => userApiMock)
vi.mock('../../../features/auth/authService', () => authServiceMock)
vi.mock('../../../config/uploadApi', () => uploadApiMock)
vi.mock('../../../config/apiClient', () => ({
  describeApiError: (error) => ({ message: error?.response?.data?.message || error?.message || 'Error' }),
}))

import UserSettingsPage from '../UserSettingsPage.vue'

const SAMPLE_WARNINGS = [
  {
    id: 101,
    reason: 'Off-topic spam in puzzle discussion thread',
    source: 'c/algorithms',
    issuedBy: 'mod_linh',
    type: 'Community',
    issuedAt: '2026-11-28T00:00:00Z',
    expiresAt: '2026-12-28T00:00:00Z',
    active: true,
  },
]

// Giả lập các component khung dùng chung để tập trung kiểm tra luồng kết nối của trang cài đặt.
const stubs = {
  UserNavbar: true,
  ImageCropDialog: true,
  Avatar: {
    props: ['name', 'src', 'type'],
    template: '<div data-test="avatar" :data-type="type">{{ name }}</div>',
  },
  BaseModal: {
    props: ['open', 'title'],
    emits: ['update:open'],
    template: '<div v-if="open" data-test="base-modal"><h3>{{ title }}</h3><slot /></div>',
  },
}

async function mountPage() {
  const wrapper = mount(UserSettingsPage, { global: { stubs } })
  await flushPromises()
  return wrapper
}

describe('UserSettingsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    authStoreMock.profile = { id: 7, name: 'Alex Thorne', email: 'alex@example.com', imageUrl: '' }
    authStoreMock.logout.mockResolvedValue()
    authServiceMock.hasPasswordProvider.mockReturnValue(true)
    authServiceMock.changePassword.mockResolvedValue()
    userApiMock.fetchUserProfile.mockResolvedValue({
      id: 7,
      name: 'Alex Thorne',
      bio: 'Original bio',
      imageUrl: '',
      bannerUrl: '',
    })
    userApiMock.fetchMyWarnings.mockResolvedValue(SAMPLE_WARNINGS)
    userApiMock.updateMyProfile.mockResolvedValue({
      id: 7,
      name: 'Linh Tran',
      bio: 'Updated bio',
      imageUrl: '',
      bannerUrl: '',
    })
    userApiMock.updateMyEmail.mockResolvedValue({
      id: 7,
      email: 'new@example.com',
      name: 'Alex Thorne',
      imageUrl: '',
      admin: false,
    })
    userApiMock.deactivateMyAccount.mockResolvedValue()
  })

  it('tải hồ sơ và hiển thị danh sách cảnh cáo dưới dạng hàng trong bảng', async () => {
    const wrapper = await mountPage()

    expect(userApiMock.fetchUserProfile).toHaveBeenCalledWith(7)
    expect(userApiMock.fetchMyWarnings).toHaveBeenCalled()
    expect(wrapper.find('[data-test="avatar"]').attributes('data-type')).toBe('user')
    expect(wrapper.find('[data-test="current-display-name"]').text()).toBe('Alex Thorne')
    expect(wrapper.find('[data-test="current-bio"]').text()).toBe('Original bio')

    const rows = wrapper.findAll('table[aria-label="Account warns"] tbody tr')
    expect(rows).toHaveLength(1)
    expect(rows[0].findAll('td')[0].text()).toBe('Off-topic spam in puzzle discussion thread')
    expect(rows[0].findAll('td')[5].text()).toBe('ACTIVE')
    expect(wrapper.find('[data-test="standing-badge"]').text()).toBe('WARNING ACTIVE')
  })

  it('mở modal Edit Profile, gọi updateMyProfile và cập nhật giao diện', async () => {
    const wrapper = await mountPage()

    await wrapper.find('[data-test="open-profile-modal-btn"]').trigger('click')
    await wrapper.find('#display-name').setValue('Linh Tran')
    const rte = wrapper.findComponent(RichTextEditor)
    expect(rte.exists()).toBe(true)
    expect(rte.props('type')).toBe('profile')
    expect(rte.props('showTitle')).toBe(false)
    rte.vm.$emit('update:modelValue', '<p>Updated bio</p>')
    await wrapper.vm.$nextTick()
    await wrapper.find('[data-test="profile-form"]').trigger('submit')
    await flushPromises()

    expect(userApiMock.updateMyProfile).toHaveBeenCalledWith({
      name: 'Linh Tran',
      bio: '<p>Updated bio</p>',
      imageUrl: null,
      bannerUrl: null,
    })
    expect(wrapper.find('[data-test="current-display-name"]').text()).toBe('Linh Tran')
    expect(wrapper.find('[data-test="current-bio"]').text()).toBe('Updated bio')
    expect(authStoreMock.profile.name).toBe('Linh Tran')
  })

  it('mở modal Change Email và gọi updateMyEmail', async () => {
    const wrapper = await mountPage()

    await wrapper.find('[data-test="open-email-modal-btn"]').trigger('click')
    await wrapper.find('#new-email').setValue('new@example.com')
    await wrapper.find('[data-test="email-form"]').trigger('submit')
    await flushPromises()

    expect(userApiMock.updateMyEmail).toHaveBeenCalledWith('new@example.com')
    expect(wrapper.find('[data-test="current-email"]').text()).toBe('new@example.com')
    expect(authStoreMock.profile.email).toBe('new@example.com')
  })

  it('mở modal Change Password, gọi Firebase changePassword và hiển thị lỗi nếu sai mật khẩu', async () => {
    const wrapper = await mountPage()

    await wrapper.find('[data-test="open-password-modal-btn"]').trigger('click')
    await wrapper.find('#current-password').setValue('wrong-pass')
    await wrapper.find('#new-password').setValue('new-password-123')
    await wrapper.find('#confirm-password').setValue('new-password-123')

    authServiceMock.changePassword.mockRejectedValueOnce({ code: 'auth/wrong-password' })
    await wrapper.find('[data-test="password-form"]').trigger('submit')
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toContain('Email or password is incorrect')

    await wrapper.find('[data-test="password-form"]').trigger('submit')
    await flushPromises()

    expect(authServiceMock.changePassword).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-test="password-form"]').exists()).toBe(false)
    expect(wrapper.find('[role="status"]').text()).toBe('Password updated.')
  })

  it('vô hiệu hoá tài khoản, đăng xuất và chuyển về trang đăng nhập', async () => {
    const wrapper = await mountPage()

    await wrapper.find('[data-test="delete-account-btn"]').trigger('click')
    await wrapper.find('[data-test="confirm-delete-btn"]').trigger('click')
    await flushPromises()

    expect(userApiMock.deactivateMyAccount).toHaveBeenCalled()
    expect(authStoreMock.logout).toHaveBeenCalled()
    expect(routerMock.push).toHaveBeenCalledWith('/login')
  })

  it('chuyển đổi giao diện sáng/tối và đồng bộ dataset.theme + localStorage', async () => {
    document.documentElement.dataset.theme = 'light'
    const wrapper = await mountPage()

    expect(wrapper.find('[data-test="theme-light-btn"]').attributes('aria-pressed')).toBe('true')
    await wrapper.find('[data-test="theme-dark-btn"]').trigger('click')
    expect(document.documentElement.dataset.theme).toBe('dark')
    expect(localStorage.getItem('dc-theme')).toBe('dark')
    expect(wrapper.find('[data-test="theme-dark-btn"]').attributes('aria-pressed')).toBe('true')

    await wrapper.find('[data-test="theme-light-btn"]').trigger('click')
    expect(document.documentElement.dataset.theme).toBe('light')
    expect(localStorage.getItem('dc-theme')).toBe('light')
    wrapper.unmount()
  })

  it('xóa ảnh bìa gửi bannerUrl rỗng và cập nhật giao diện', async () => {
    userApiMock.fetchUserProfile.mockResolvedValueOnce({
      id: 7,
      name: 'Duy Linh',
      email: 'linh@example.com',
      bio: 'Hello',
      imageUrl: 'https://cdn.example.com/a.png',
      bannerUrl: 'https://cdn.example.com/b.png',
    })
    userApiMock.updateMyProfile.mockResolvedValueOnce({
      id: 7,
      name: 'Duy Linh',
      email: 'linh@example.com',
      bio: 'Hello',
      imageUrl: 'https://cdn.example.com/a.png',
      bannerUrl: null,
    })

    const wrapper = await mountPage()
    await wrapper.find('.banner-actions .btn.sm.ghost').trigger('click')
    await flushPromises()

    expect(userApiMock.updateMyProfile).toHaveBeenCalledWith(
      expect.objectContaining({ bannerUrl: '' }),
    )
    expect(wrapper.find('.banner-actions .btn.sm.ghost').exists()).toBe(false)
    expect(wrapper.text()).toContain('Banner removed.')
    wrapper.unmount()
  })
})
