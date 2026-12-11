// @vitest-environment jsdom
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const apiMock = vi.hoisted(() => ({
  changeMaxWarns: vi.fn(),
  fetchBannedMembers: vi.fn(),
  fetchOverLimitMembers: vi.fn(),
  unbanMember: vi.fn(),
}))
vi.mock('../../communityApi', () => apiMock)
vi.mock('../../../../config/apiClient', () => ({ describeApiError: (error) => ({ message: error.message }) }))

import ModerationSettings from '../ModerationSettings.vue'

const community = { name: 'algorithms', maxWarns: 3 }
const warning = (id, content) => ({ id, content, startDate: '2026-12-01T00:00:00Z', endDate: '2027-03-01T00:00:00Z' })

const mounted = []

async function mountSettings() {
  const wrapper = mount(ModerationSettings, { props: { community }, attachTo: document.body })
  mounted.push(wrapper)
  await flushPromises()
  return wrapper
}

// BaseModal đưa nội dung ra document.body (Teleport) nên các thao tác trong hộp thoại phải tìm từ body.
const body = () => new DOMWrapper(document.body)

function buttonWithText(wrapper, text) {
  return wrapper.findAll('button').find((button) => button.text().includes(text))
}

describe('ModerationSettings (KH-UI-04)', () => {
  afterEach(() => {
    mounted.splice(0).forEach((wrapper) => wrapper.unmount())
  })

  beforeEach(() => {
    vi.clearAllMocks()
    document.body.innerHTML = ''
    HTMLDialogElement.prototype.showModal = vi.fn()
    HTMLDialogElement.prototype.close = vi.fn()
    apiMock.fetchBannedMembers.mockResolvedValue([])
    apiMock.fetchOverLimitMembers.mockResolvedValue([])
    apiMock.changeMaxWarns.mockImplementation(async (_name, { maxWarns }) => ({ maxWarns, bannedMembers: [] }))
    apiMock.unbanMember.mockResolvedValue()
  })

  it('shows the current limit and when the ban happens', async () => {
    const wrapper = await mountSettings()

    expect(wrapper.find('#max-warns').element.value).toBe('3')
    expect(wrapper.find('.hint').text()).toBe('A member is banned on warning number 4.')
    expect(wrapper.text()).toContain('No one is banned.')
  })

  it('keeps Save disabled until the limit changes and updates the ban hint while typing', async () => {
    const wrapper = await mountSettings()
    const save = wrapper.find('.limit-row button')
    expect(save.attributes('disabled')).toBeDefined()

    await wrapper.find('#max-warns').setValue('5')

    expect(save.attributes('disabled')).toBeUndefined()
    expect(wrapper.find('.hint').text()).toBe('A member is banned on warning number 6.')
  })

  it.each(['0', '21', '2.5'])('rejects the limit %s without calling the server', async (value) => {
    const wrapper = await mountSettings()

    await wrapper.find('#max-warns').setValue(value)
    await wrapper.find('form.limit').trigger('submit')
    await flushPromises()

    expect(wrapper.find('.limit [role="alert"]').text()).toBe('Enter a whole number from 1 to 20.')
    expect(apiMock.changeMaxWarns).not.toHaveBeenCalled()
  })

  it('raising the limit saves right away without checking who is over it', async () => {
    const wrapper = await mountSettings()

    await wrapper.find('#max-warns').setValue('5')
    await wrapper.find('form.limit').trigger('submit')
    await flushPromises()

    expect(apiMock.fetchOverLimitMembers).not.toHaveBeenCalled()
    expect(apiMock.changeMaxWarns).toHaveBeenCalledWith('algorithms', { maxWarns: 5, endedWarnIds: [] })
    expect(wrapper.find('.notice').text()).toBe('Saved.')
    expect(wrapper.find('#max-warns').element.value).toBe('5')
  })

  it('lowering the limit saves right away when nobody is over the new limit', async () => {
    const wrapper = await mountSettings()

    await wrapper.find('#max-warns').setValue('2')
    await wrapper.find('form.limit').trigger('submit')
    await flushPromises()

    expect(apiMock.fetchOverLimitMembers).toHaveBeenCalledWith('algorithms', 2)
    expect(apiMock.changeMaxWarns).toHaveBeenCalledWith('algorithms', { maxWarns: 2, endedWarnIds: [] })
    expect(wrapper.find('.notice').text()).toBe('Saved.')
  })

  describe('when lowering the limit puts members over it', () => {
    const overLimit = [
      { userId: 7, name: 'idk', imageUrl: null, warnings: [warning(1, 'Spam'), warning(2, 'Rude'), warning(3, 'Flood')] },
    ]

    async function lowerLimitToTwo() {
      apiMock.fetchOverLimitMembers.mockResolvedValue(overLimit)
      const wrapper = await mountSettings()
      await wrapper.find('#max-warns').setValue('2')
      await wrapper.find('form.limit').trigger('submit')
      await flushPromises()
      return wrapper
    }

    it('asks for confirmation instead of saving and lists the affected member', async () => {
      await lowerLimitToTwo()

      expect(apiMock.changeMaxWarns).not.toHaveBeenCalled()
      expect(body().find('.over-member .person').text()).toBe('idk')
      expect(body().find('.count').text()).toContain('3 of 2 allowed')
      expect(body().find('.count').text()).toContain('will be banned')
    })

    it('needs the acknowledgement before the confirm button works', async () => {
      await lowerLimitToTwo()
      const confirm = buttonWithText(body(), 'Set limit to 2')
      expect(confirm.attributes('disabled')).toBeDefined()

      await body().find('.acknowledge input').setValue(true)

      expect(confirm.attributes('disabled')).toBeUndefined()
      expect(body().find('.acknowledge').text()).toContain('1 member')
    })

    it('removing a warning keeps the member under the limit and the member then stays', async () => {
      await lowerLimitToTwo()

      await body().findAll('.warn-list input[type="checkbox"]')[0].setValue(true)

      expect(body().find('.count').text()).toContain('2 of 2 allowed')
      expect(body().find('.count').text()).toContain('stays')
      expect(body().find('.acknowledge').text()).toContain('0 members')
    })

    it('Remove all ends every warning of the member and toggles to Keep all', async () => {
      await lowerLimitToTwo()

      await buttonWithText(body(), 'Remove all').trigger('click')

      expect(body().find('.count').text()).toContain('0 of 2 allowed')
      expect(buttonWithText(body(), 'Keep all')).toBeDefined()
    })

    it('confirming sends the limit with the removed warnings and reports who was banned', async () => {
      apiMock.changeMaxWarns.mockResolvedValue({ maxWarns: 2, bannedMembers: [{ userId: 7, name: 'idk' }] })
      apiMock.fetchBannedMembers.mockResolvedValueOnce([]).mockResolvedValueOnce([{ userId: 7, name: 'idk', imageUrl: null }])
      const wrapper = await lowerLimitToTwo()
      await body().findAll('.warn-list input[type="checkbox"]')[2].setValue(true)
      await body().find('.acknowledge input').setValue(true)

      await buttonWithText(body(), 'Set limit to 2').trigger('click')
      await flushPromises()

      expect(apiMock.changeMaxWarns).toHaveBeenCalledWith('algorithms', { maxWarns: 2, endedWarnIds: [3] })
      expect(wrapper.find('.notice').text()).toBe('Saved. 1 member was banned for being over the new limit.')
      expect(wrapper.find('.people .person').text()).toBe('idk')
    })

    it('cancelling puts the old limit back and saves nothing', async () => {
      const wrapper = await lowerLimitToTwo()

      await buttonWithText(body(), 'Cancel').trigger('click')

      expect(apiMock.changeMaxWarns).not.toHaveBeenCalled()
      expect(wrapper.find('#max-warns').element.value).toBe('3')
    })

    it('shows the server error inside the dialog when confirming fails', async () => {
      apiMock.changeMaxWarns.mockRejectedValue(new Error('Only the owner can do that'))
      await lowerLimitToTwo()
      await body().find('.acknowledge input').setValue(true)

      await buttonWithText(body(), 'Set limit to 2').trigger('click')
      await flushPromises()

      expect(body().text()).toContain('Only the owner can do that')
    })
  })

  it('shows an error when the limit cannot be saved', async () => {
    apiMock.changeMaxWarns.mockRejectedValue(new Error('The warning limit must be between 1 and 20.'))
    const wrapper = await mountSettings()

    await wrapper.find('#max-warns').setValue('5')
    await wrapper.find('form.limit').trigger('submit')
    await flushPromises()

    expect(wrapper.find('.limit [role="alert"]').text()).toBe('The warning limit must be between 1 and 20.')
  })

  describe('banned members', () => {
    it('lists them and removes a member from the list after Unban', async () => {
      apiMock.fetchBannedMembers.mockResolvedValue([
        { userId: 7, name: 'idk', imageUrl: null },
        { userId: 8, name: 'other', imageUrl: null },
      ])
      const wrapper = await mountSettings()
      expect(wrapper.findAll('.people .person').map((person) => person.text())).toEqual(['idk', 'other'])

      await wrapper.findAll('.people button')[0].trigger('click')
      await flushPromises()

      expect(apiMock.unbanMember).toHaveBeenCalledWith('algorithms', 7)
      expect(wrapper.findAll('.people .person').map((person) => person.text())).toEqual(['other'])
    })

    it('keeps the member listed and shows the error when Unban fails', async () => {
      apiMock.fetchBannedMembers.mockResolvedValue([{ userId: 7, name: 'idk', imageUrl: null }])
      apiMock.unbanMember.mockRejectedValue(new Error('This member is not banned.'))
      const wrapper = await mountSettings()

      await wrapper.find('.people button').trigger('click')
      await flushPromises()

      expect(wrapper.find('.people .person').text()).toBe('idk')
      expect(wrapper.find('.card [role="alert"]').text()).toBe('This member is not banned.')
    })

    it('shows the error instead of "No one is banned" when the list cannot load', async () => {
      apiMock.fetchBannedMembers.mockRejectedValue(new Error('Could not load bans'))
      const wrapper = await mountSettings()

      expect(wrapper.find('.card [role="alert"]').text()).toBe('Could not load bans')
      expect(wrapper.text()).not.toContain('No one is banned.')
    })
  })
})
