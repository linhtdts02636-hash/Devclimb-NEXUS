import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getPuzzleSubmissions } from '../submissionApi'
import { apiClient } from '../../../config/apiClient'

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
  },
}))

describe('submissionApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('getPuzzleSubmissions requests user submissions for puzzle', async () => {
    const payload = [{ status: 'ACCEPTED', time: 14, submittedAt: '2026-11-23T08:00:00Z', code: 'pass' }]
    apiClient.get.mockResolvedValue({ data: payload })

    const result = await getPuzzleSubmissions(15)

    expect(apiClient.get).toHaveBeenCalledWith('/puzzles/15/submissions')
    expect(result).toEqual(payload)
  })
})
