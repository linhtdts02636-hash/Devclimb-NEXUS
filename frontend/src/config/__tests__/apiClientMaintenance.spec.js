// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('../firebase', () => ({ auth: { currentUser: null } }))

const { apiClient } = await import('../apiClient')

function rejectWith(status, code) {
  const handler = apiClient.interceptors.response.handlers.find((entry) => entry?.rejected).rejected
  return handler({ response: { status, data: { code } } })
}

describe('apiClient maintenance interceptor', () => {
  const assignMock = vi.fn()

  beforeEach(() => {
    assignMock.mockClear()
    window.history.pushState({}, '', '/puzzles')
    vi.stubGlobal('location', { pathname: window.location.pathname, assign: assignMock })
  })

  it('sends blocked users to the maintenance page and still rejects', async () => {
    await expect(rejectWith(503, 'MAINTENANCE_MODE')).rejects.toBeDefined()

    expect(assignMock).toHaveBeenCalledWith('/maintenance')
  })

  it('does not redirect again when already on the maintenance page', async () => {
    vi.stubGlobal('location', { pathname: '/maintenance', assign: assignMock })

    await expect(rejectWith(503, 'MAINTENANCE_MODE')).rejects.toBeDefined()

    expect(assignMock).not.toHaveBeenCalled()
  })

  it('ignores other errors including other 503 responses', async () => {
    await expect(rejectWith(503, 'SOMETHING_ELSE')).rejects.toBeDefined()
    await expect(rejectWith(500, 'MAINTENANCE_MODE')).rejects.toBeDefined()

    expect(assignMock).not.toHaveBeenCalled()
  })
})
