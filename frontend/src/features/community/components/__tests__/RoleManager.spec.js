// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiMock = vi.hoisted(() => ({
  createRole: vi.fn(),
  deleteRole: vi.fn(),
  fetchRoles: vi.fn(),
  updateRole: vi.fn(),
}))
vi.mock('../../communityApi', () => apiMock)
vi.mock('../../../../config/apiClient', () => ({ describeApiError: (error) => ({ message: error.message }) }))

import RoleManager from '../RoleManager.vue'

const ROLES = [
  { id: 1, name: 'Owner', type: 'OWNER', color: '#e0a030', permissions: ['PIN_POSTS', 'BAN_MEMBERS'], memberCount: 1 },
  { id: 3, name: 'Mods', type: 'CUSTOM', color: '#4ad08a', permissions: ['PIN_POSTS'], memberCount: 1 },
  { id: 2, name: 'Student', type: 'DEFAULT', color: '#888888', permissions: ['COMMENT'], memberCount: 20 },
]

async function mountManager() {
  const wrapper = mount(RoleManager, { props: { communityName: 'algorithms' } })
  await flushPromises()
  return wrapper
}

const rowOf = (wrapper, roleName) => wrapper.findAll('li.role').find((row) => row.find('.name').text().startsWith(roleName))

describe('RoleManager', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    HTMLDialogElement.prototype.showModal = vi.fn()
    HTMLDialogElement.prototype.close = vi.fn()
    apiMock.fetchRoles.mockResolvedValue(ROLES)
    apiMock.updateRole.mockResolvedValue({})
  })

  it('lets the owner edit every role but only delete custom ones', async () => {
    const wrapper = await mountManager()

    for (const roleName of ['Owner', 'Mods', 'Student']) {
      expect(rowOf(wrapper, roleName).find('button[aria-label^="Edit"]').attributes('disabled')).toBeUndefined()
    }
    expect(rowOf(wrapper, 'Owner').find('button[aria-label^="Delete"]').attributes('disabled')).toBeDefined()
    expect(rowOf(wrapper, 'Student').find('button[aria-label^="Delete"]').attributes('disabled')).toBeDefined()
    expect(rowOf(wrapper, 'Mods').find('button[aria-label^="Delete"]').attributes('disabled')).toBeUndefined()
  })

  it('shows no permission list for the Owner role and sends no permissions', async () => {
    const wrapper = await mountManager()

    await rowOf(wrapper, 'Owner').find('button[aria-label^="Edit"]').trigger('click')
    expect(wrapper.find('.permission-list').exists()).toBe(false)

    await wrapper.find('#role-name').setValue('Chief')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(apiMock.updateRole).toHaveBeenCalledWith('algorithms', 1, { name: 'Chief', color: '#e0a030', permissions: [] })
  })

  it('offers only the light permissions for the default role and keeps the ones already granted', async () => {
    const wrapper = await mountManager()

    await rowOf(wrapper, 'Student').find('button[aria-label^="Edit"]').trigger('click')
    const offered = wrapper.findAll('.permission input').map((input) => input.element.value)
    expect(offered).toEqual(['CREATE_PUZZLES', 'RUN_CONTESTS', 'ATTACH_FILES', 'COMMENT'])
    expect(wrapper.find('.permission input[value="COMMENT"]').element.checked).toBe(true)

    await wrapper.find('.permission input[value="CREATE_PUZZLES"]').setValue(true)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(apiMock.updateRole).toHaveBeenCalledWith('algorithms', 2, {
      name: 'Student',
      color: '#888888',
      permissions: ['COMMENT', 'CREATE_PUZZLES'],
    })
  })

  it('still offers every permission for a custom role', async () => {
    const wrapper = await mountManager()

    await rowOf(wrapper, 'Mods').find('button[aria-label^="Edit"]').trigger('click')

    expect(wrapper.findAll('.permission input').length).toBeGreaterThan(4)
  })
})
