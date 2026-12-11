// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiMock = vi.hoisted(() => ({
  assignRole: vi.fn(),
  banMember: vi.fn(),
  fetchRoles: vi.fn(),
  removeMember: vi.fn(),
  unassignRole: vi.fn(),
  warnMember: vi.fn(),
}))
vi.mock('../../communityApi', () => apiMock)
vi.mock('../../../../config/apiClient', () => ({ describeApiError: (error) => ({ message: error.message }) }))

import RoleList from '../RoleList.vue'

const ROLES = [
  { id: 1, name: 'Owner', type: 'OWNER', color: '#e0a030', permissions: [], memberCount: 1 },
  { id: 2, name: 'Member', type: 'DEFAULT', color: '#888888', permissions: [], memberCount: 2 },
  { id: 3, name: 'Mods', type: 'CUSTOM', color: '#4ad08a', permissions: ['WARN_MEMBERS'], memberCount: 1 },
]
const member = (userId, name, overrides = {}) => ({
  userId,
  name,
  imageUrl: null,
  joinedAt: '2026-01-15T00:00:00Z',
  isOwner: false,
  roles: [],
  ...overrides,
})
const MEMBERS = [
  member(1, 'owner', { isOwner: true }),
  member(2, 'idk', { roles: [{ id: 2 }] }),
  member(3, 'modder', { roles: [{ id: 2 }, { id: 3 }] }),
]
const ALL_PERMISSIONS = { canManageMembers: true, canWarnMembers: true, canBanMembers: true }

async function mountList(props = {}) {
  const wrapper = mount(RoleList, { props: { communityName: 'algorithms', members: MEMBERS, ...ALL_PERMISSIONS, ...props } })
  await flushPromises()
  return wrapper
}

async function openRole(wrapper, roleName) {
  const button = wrapper.findAll('button.role').find((candidate) => candidate.find('.name').text() === roleName)
  await button.trigger('click')
  await flushPromises()
}

const people = (wrapper) => wrapper.findAll('.people li:not(.empty)')
const buttonIn = (row, text) => row.findAll('button').find((button) => button.text() === text)

describe('RoleList (KH-UI-04: roles, warn and ban)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    HTMLDialogElement.prototype.showModal = vi.fn()
    HTMLDialogElement.prototype.close = vi.fn()
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    apiMock.fetchRoles.mockResolvedValue(ROLES)
    for (const action of ['assignRole', 'banMember', 'removeMember', 'unassignRole']) apiMock[action].mockResolvedValue()
    apiMock.warnMember.mockResolvedValue({ activeWarns: 1, maxWarns: 3, banned: false })
  })

  it('lists every role with its member count and shows the load error when roles cannot load', async () => {
    const wrapper = await mountList()
    expect(wrapper.findAll('button.role').map((button) => button.text())).toEqual(['Owner1', 'Member2', 'Mods1'])

    apiMock.fetchRoles.mockRejectedValue(new Error('Could not load roles'))
    const failing = await mountList()
    expect(failing.find('.list-error').text()).toBe('Could not load roles')
  })

  it('opens a role and shows only the members who hold it', async () => {
    const wrapper = await mountList()

    await openRole(wrapper, 'Mods')

    expect(HTMLDialogElement.prototype.showModal).toHaveBeenCalled()
    expect(people(wrapper).map((row) => row.find('.person').text())).toEqual(['modder'])
  })

  it('the Owner role shows the owner without Warn, Ban or Kick buttons', async () => {
    const wrapper = await mountList()

    await openRole(wrapper, 'Owner')

    const [ownerRow] = people(wrapper)
    expect(ownerRow.find('.person').text()).toBe('owner')
    expect(ownerRow.findAll('button')).toHaveLength(0)
  })

  it('hides Warn, Ban and Kick from people without those permissions', async () => {
    const wrapper = await mountList({ canManageMembers: false, canWarnMembers: false, canBanMembers: false })

    await openRole(wrapper, 'Member')

    expect(people(wrapper).every((row) => row.findAll('button').length === 0)).toBe(true)
    expect(wrapper.find('.add').exists()).toBe(false)
  })

  describe('assigning roles', () => {
    it('lists only the members who do not have the custom role yet and assigns the chosen one', async () => {
      const wrapper = await mountList()
      await openRole(wrapper, 'Mods')
      const options = wrapper.findAll('.add select option').map((option) => option.text())
      expect(options).toEqual(['Add a member…', 'idk'])

      await wrapper.find('.add select').setValue('2')
      await wrapper.find('.add button').trigger('click')
      await flushPromises()

      expect(apiMock.assignRole).toHaveBeenCalledWith('algorithms', 2, 3)
      expect(wrapper.emitted('members-changed')).toHaveLength(1)
    })

    it('keeps Add disabled until a member is chosen and offers no adding on built-in roles', async () => {
      const wrapper = await mountList()
      await openRole(wrapper, 'Mods')
      expect(wrapper.find('.add button').attributes('disabled')).toBeDefined()

      await openRole(wrapper, 'Member')
      expect(wrapper.find('.add').exists()).toBe(false)
    })

    it('removes a member from a custom role', async () => {
      const wrapper = await mountList()
      await openRole(wrapper, 'Mods')

      await buttonIn(people(wrapper)[0], 'Remove role').trigger('click')
      await flushPromises()

      expect(apiMock.unassignRole).toHaveBeenCalledWith('algorithms', 3, 3)
      expect(wrapper.emitted('members-changed')).toHaveLength(1)
    })

    it('shows the server error and does not announce a change when assigning fails', async () => {
      apiMock.assignRole.mockRejectedValue(new Error('You do not have permission to do that in this community.'))
      const wrapper = await mountList()
      await openRole(wrapper, 'Mods')
      await wrapper.find('.add select').setValue('2')

      await wrapper.find('.add button').trigger('click')
      await flushPromises()

      expect(wrapper.find('.dialog-error').text()).toBe('You do not have permission to do that in this community.')
      expect(wrapper.emitted('members-changed')).toBeUndefined()
    })
  })

  describe('warning a member', () => {
    async function openWarnFormForIdk() {
      const wrapper = await mountList()
      await openRole(wrapper, 'Member')
      await buttonIn(people(wrapper).find((row) => row.find('.person').text() === 'idk'), 'Warn').trigger('click')
      return wrapper
    }

    it('opens a form for the chosen member with the default 90 day expiry', async () => {
      const wrapper = await openWarnFormForIdk()

      expect(wrapper.find('.warn-form label').text()).toBe('Warn idk')
      expect(wrapper.find('#warn-days').element.value).toBe('90')
    })

    it('refuses an empty reason without calling the server', async () => {
      const wrapper = await openWarnFormForIdk()

      await wrapper.find('#warn-content').setValue('   ')
      await wrapper.find('form.warn-form').trigger('submit')
      await flushPromises()

      expect(wrapper.find('.dialog-error').text()).toBe('Write the reason for the warning.')
      expect(apiMock.warnMember).not.toHaveBeenCalled()
    })

    it('sends the trimmed reason and the expiry, then shows how many warnings the member has', async () => {
      apiMock.warnMember.mockResolvedValue({ activeWarns: 2, maxWarns: 3, banned: false })
      const wrapper = await openWarnFormForIdk()

      await wrapper.find('#warn-content').setValue('  Spam  ')
      await wrapper.find('#warn-days').setValue('30')
      await wrapper.find('form.warn-form').trigger('submit')
      await flushPromises()

      expect(apiMock.warnMember).toHaveBeenCalledWith('algorithms', 2, { content: 'Spam', durationDays: 30 })
      expect(wrapper.find('.dialog-notice').text()).toBe('idk warned (2 of 3 allowed).')
      expect(wrapper.find('form.warn-form').exists()).toBe(false)
      expect(wrapper.emitted('members-changed')).toHaveLength(1)
    })

    it('says the member was banned when the warning crossed the limit', async () => {
      apiMock.warnMember.mockResolvedValue({ activeWarns: 4, maxWarns: 3, banned: true })
      const wrapper = await openWarnFormForIdk()

      await wrapper.find('#warn-content').setValue('Last straw')
      await wrapper.find('form.warn-form').trigger('submit')
      await flushPromises()

      expect(wrapper.find('.dialog-notice').text()).toBe('idk was banned: 4 warnings, limit 3.')
    })

    it('keeps the form open and shows the server error when the warning is rejected', async () => {
      apiMock.warnMember.mockRejectedValue(new Error('A warning lasts between 1 and 365 days.'))
      const wrapper = await openWarnFormForIdk()

      await wrapper.find('#warn-content').setValue('Spam')
      await wrapper.find('#warn-days').setValue('999')
      await wrapper.find('form.warn-form').trigger('submit')
      await flushPromises()

      expect(wrapper.find('.dialog-error').text()).toBe('A warning lasts between 1 and 365 days.')
      expect(wrapper.find('form.warn-form').exists()).toBe(true)
    })

    it('Cancel closes the form without sending anything', async () => {
      const wrapper = await openWarnFormForIdk()

      await buttonIn(wrapper.find('.warn-buttons'), 'Cancel').trigger('click')

      expect(wrapper.find('form.warn-form').exists()).toBe(false)
      expect(apiMock.warnMember).not.toHaveBeenCalled()
    })
  })

  describe('banning and removing a member', () => {
    it('bans after the moderator confirms and tells the page to refresh the members', async () => {
      const wrapper = await mountList()
      await openRole(wrapper, 'Member')

      await buttonIn(people(wrapper).find((row) => row.find('.person').text() === 'idk'), 'Ban').trigger('click')
      await flushPromises()

      expect(window.confirm).toHaveBeenCalledWith('Ban idk from this community? They cannot rejoin until unbanned.')
      expect(apiMock.banMember).toHaveBeenCalledWith('algorithms', 2)
      expect(wrapper.emitted('members-changed')).toHaveLength(1)
    })

    it('does nothing when the moderator backs out of the confirmation', async () => {
      window.confirm.mockReturnValue(false)
      const wrapper = await mountList()
      await openRole(wrapper, 'Member')

      await buttonIn(people(wrapper).find((row) => row.find('.person').text() === 'idk'), 'Ban').trigger('click')
      await buttonIn(people(wrapper).find((row) => row.find('.person').text() === 'idk'), 'Kick').trigger('click')

      expect(apiMock.banMember).not.toHaveBeenCalled()
      expect(apiMock.removeMember).not.toHaveBeenCalled()
    })

    it('kicks a member out of the community', async () => {
      const wrapper = await mountList()
      await openRole(wrapper, 'Member')

      await buttonIn(people(wrapper).find((row) => row.find('.person').text() === 'idk'), 'Kick').trigger('click')
      await flushPromises()

      expect(apiMock.removeMember).toHaveBeenCalledWith('algorithms', 2)
    })

    it('shows the error and does not refresh when banning fails', async () => {
      apiMock.banMember.mockRejectedValue(new Error('The owner and yourself cannot be changed or removed here.'))
      const wrapper = await mountList()
      await openRole(wrapper, 'Member')

      await buttonIn(people(wrapper).find((row) => row.find('.person').text() === 'idk'), 'Ban').trigger('click')
      await flushPromises()

      expect(wrapper.find('.dialog-error').text()).toBe('The owner and yourself cannot be changed or removed here.')
      expect(wrapper.emitted('members-changed')).toBeUndefined()
    })
  })

  it('filters the members of a role by the search text', async () => {
    const wrapper = await mountList()
    await openRole(wrapper, 'Member')
    expect(people(wrapper)).toHaveLength(2)

    await wrapper.find('input[type="search"]').setValue('ID')

    expect(people(wrapper).map((row) => row.find('.person').text())).toEqual(['idk'])

    await wrapper.find('input[type="search"]').setValue('zzz')
    expect(wrapper.find('.empty').text()).toBe('No one with this role matches that name.')
  })

  it('reloads the roles when the member list changes so the counts stay current', async () => {
    const wrapper = await mountList()
    expect(apiMock.fetchRoles).toHaveBeenCalledTimes(1)

    await wrapper.setProps({ members: [...MEMBERS, member(4, 'newbie', { roles: [{ id: 2 }] })] })
    await flushPromises()

    expect(apiMock.fetchRoles).toHaveBeenCalledTimes(2)
  })
})
