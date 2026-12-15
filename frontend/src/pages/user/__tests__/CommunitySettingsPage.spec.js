// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const routerMock = vi.hoisted(() => ({ push: vi.fn(), replace: vi.fn() }))
const apiMock = vi.hoisted(() => ({
  deleteCommunity: vi.fn(),
  fetchCommunity: vi.fn(),
  updateCommunity: vi.fn(),
}))
const tagApiMock = vi.hoisted(() => ({ fetchCommunityTagList: vi.fn() }))
vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { name: 'algorithms' } }),
  useRouter: () => routerMock,
}))
vi.mock('../../../features/community/communityApi', () => apiMock)
vi.mock('../../../features/community/communityTagApi', () => tagApiMock)
vi.mock('../../../config/apiClient', () => ({ describeApiError: (error) => ({ message: error.message }) }))

import CommunitySettingsPage from '../CommunitySettingsPage.vue'

const OWNER_COMMUNITY = {
  id: 10,
  name: 'algorithms',
  shoutout: 'Hello',
  isPublic: true,
  imageUrl: null,
  bannerUrl: null,
  maxWarns: 3,
  membership: { isOwner: true },
}

// Chỉ dựng phần khung của trang; các panel con có test riêng nên được thay bằng thẻ đánh dấu để kiểm tra trang đưa đúng dữ liệu cho chúng.
const stubs = {
  UserNavbar: true,
  RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' },
  CommunityForm: {
    emits: ['update:preview'],
    template: '<form id="community-settings-form"><slot name="after-banner" /></form>',
  },
  CommunityTagsField: true,
  RoleManager: { props: ['communityName'], template: '<section data-test="role-manager">{{ communityName }}</section>' },
  ModerationSettings: {
    props: ['community'],
    template: '<section data-test="moderation-settings">limit {{ community.maxWarns }}</section>',
  },
  DeleteCommunityDialog: {
    props: ['communityName', 'busy', 'errorMessage'],
    emits: ['confirm', 'cancel'],
    template:
      '<div data-test="delete-dialog"><p class="dialog-error">{{ errorMessage }}</p>' +
      '<button class="confirm" @click="$emit(\'confirm\', \'typed-by-the-user\')">confirm</button>' +
      '<button class="cancel" @click="$emit(\'cancel\')">cancel</button></div>',
  },
}

async function mountPage() {
  const wrapper = mount(CommunitySettingsPage, { global: { stubs } })
  await flushPromises()
  return wrapper
}

const menuButton = (wrapper, label) => wrapper.findAll('.menu button').find((button) => button.text() === label)

describe('CommunitySettingsPage (KH-UI-04)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.fetchCommunity.mockResolvedValue(OWNER_COMMUNITY)
    apiMock.deleteCommunity.mockResolvedValue()
    tagApiMock.fetchCommunityTagList.mockResolvedValue([{ name: 'java' }])
  })

  it('sends anyone who is not the owner back to the community page', async () => {
    apiMock.fetchCommunity.mockResolvedValue({ ...OWNER_COMMUNITY, membership: { isOwner: false } })

    const wrapper = await mountPage()

    expect(routerMock.replace).toHaveBeenCalledWith('/community/algorithms')
    expect(wrapper.find('.menu').exists()).toBe(false)
  })

  it('shows the error and no menu when the community cannot be loaded', async () => {
    apiMock.fetchCommunity.mockRejectedValue(new Error('That community does not exist.'))

    const wrapper = await mountPage()

    expect(wrapper.find('.load-error').text()).toBe('That community does not exist.')
    expect(wrapper.find('.menu').exists()).toBe(false)
  })

  it('shows the grouped sections to the owner and starts on General', async () => {
    const wrapper = await mountPage()

    expect(wrapper.findAll('.menu button').map((button) => button.text())).toEqual([
      'General',
      'Roles',
      'Moderation',
      'Delete community',
    ])
    expect(menuButton(wrapper, 'General').attributes('aria-current')).toBe('true')
    expect(wrapper.find('[data-test="role-manager"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="moderation-settings"]').exists()).toBe(false)
  })

  it('opens the role manager for this community when Roles is clicked', async () => {
    const wrapper = await mountPage()

    await menuButton(wrapper, 'Roles').trigger('click')

    expect(wrapper.find('[data-test="role-manager"]').text()).toBe('algorithms')
    expect(menuButton(wrapper, 'Roles').attributes('aria-current')).toBe('true')
    expect(menuButton(wrapper, 'General').attributes('aria-current')).toBe('false')
  })

  it('opens moderation with the community and its current warning limit when Moderation is clicked', async () => {
    const wrapper = await mountPage()

    await menuButton(wrapper, 'Moderation').trigger('click')

    expect(wrapper.find('[data-test="moderation-settings"]').text()).toBe('limit 3')
  })

  it('đưa giá trị đang nhập ở form và tag đang chọn vào thẻ xem trước', async () => {
    const wrapper = await mountPage()
    await wrapper.findComponent(stubs.CommunityForm).vm.$emit('update:preview', {
      name: 'moi-ten',
      description: 'Mô tả mới',
      isPublic: false,
      imagePreviewUrl: 'http://x/i.png',
      bannerPreviewUrl: '',
    })

    const preview = wrapper.findComponent({ name: 'CommunityPreviewCard' })
    expect(preview.props()).toMatchObject({ name: 'moi-ten', description: 'Mô tả mới', isPublic: false, imageUrl: 'http://x/i.png' })
  })

  it('leaves a section out of the page again after switching away from it', async () => {
    const wrapper = await mountPage()
    await menuButton(wrapper, 'Roles').trigger('click')

    await menuButton(wrapper, 'Moderation').trigger('click')

    expect(wrapper.find('[data-test="role-manager"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="moderation-settings"]').exists()).toBe(true)
  })

  it('shows the save bar only on General and only after something was edited', async () => {
    const wrapper = await mountPage()
    expect(wrapper.find('.save-bar').classes()).not.toContain('visible')

    wrapper.findComponent(stubs.CommunityForm).vm.$emit('edit')
    await flushPromises()
    expect(wrapper.find('.save-bar').classes()).toContain('visible')

    await menuButton(wrapper, 'Moderation').trigger('click')
    expect(wrapper.find('.save-bar').classes()).not.toContain('visible')
  })

  describe('closing the settings', () => {
    it('goes back to the community from the close button', async () => {
      const wrapper = await mountPage()

      await wrapper.find('button.close').trigger('click')

      expect(routerMock.push).toHaveBeenCalledWith('/community/algorithms')
    })

    it('closes on Escape', async () => {
      await mountPage()

      window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))

      expect(routerMock.push).toHaveBeenCalledWith('/community/algorithms')
    })

    it('stays and shakes the save bar while there are unsaved changes', async () => {
      const wrapper = await mountPage()
      wrapper.findComponent(stubs.CommunityForm).vm.$emit('edit')
      await flushPromises()

      await wrapper.find('button.close').trigger('click')

      expect(routerMock.push).not.toHaveBeenCalled()
      expect(wrapper.find('.save-bar').classes()).toContain('shake')
    })
  })

  describe('deleting the community from the menu', () => {
    async function openDeleteDialog() {
      const wrapper = await mountPage()
      await menuButton(wrapper, 'Delete community').trigger('click')
      return wrapper
    }

    it('asks for confirmation first and leaves the community alone when cancelled', async () => {
      const wrapper = await openDeleteDialog()
      expect(wrapper.find('[data-test="delete-dialog"]').exists()).toBe(true)

      await wrapper.find('.cancel').trigger('click')

      expect(wrapper.find('[data-test="delete-dialog"]').exists()).toBe(false)
      expect(apiMock.deleteCommunity).not.toHaveBeenCalled()
    })

    it('forwards the name the dialog confirmed to the API and goes back to the communities list', async () => {
      const wrapper = await openDeleteDialog()

      await wrapper.find('.confirm').trigger('click')
      await flushPromises()

      expect(apiMock.deleteCommunity).toHaveBeenCalledWith('algorithms', 'typed-by-the-user')
      expect(routerMock.push).toHaveBeenCalledWith('/explore/communities')
    })

    it('keeps the dialog open with the error when the server refuses', async () => {
      apiMock.deleteCommunity.mockRejectedValue(new Error('Type the community name exactly to confirm.'))
      const wrapper = await openDeleteDialog()

      await wrapper.find('.confirm').trigger('click')
      await flushPromises()

      expect(wrapper.find('.dialog-error').text()).toBe('Type the community name exactly to confirm.')
      expect(routerMock.push).not.toHaveBeenCalled()
    })
  })
})
