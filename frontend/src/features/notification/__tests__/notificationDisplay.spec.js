import { describe, expect, it } from 'vitest'

import { destinationOf } from '../notificationDisplay'

describe('destinationOf', () => {
  it('links a puzzle discussion notification to the discussion page even when the puzzle has a community', () => {
    expect(destinationOf({ kind: 'COMMENT_MENTION', postId: 77, puzzleId: 5, communityName: 'algorithms' }))
      .toBe('/puzzles/5/discussions/77')
  })

  it('keeps community post links for notifications without a puzzle', () => {
    expect(destinationOf({ kind: 'COMMENT_REPLY', postId: 9, communityName: 'algorithms' }))
      .toBe('/community/algorithms/posts/9')
  })

  it('keeps the puzzle page link when there is no post', () => {
    expect(destinationOf({ kind: 'NEW_PUZZLE', puzzleId: 5, communityName: 'algorithms' })).toBe('/puzzle/5')
  })
})
