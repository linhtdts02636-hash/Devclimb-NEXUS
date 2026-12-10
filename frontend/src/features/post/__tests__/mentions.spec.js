import { describe, expect, it } from 'vitest'
import {
  buildAutoMentions,
  displayToTokens,
  findMentionAtCaret,
  formatMentionToken,
  mentionDisplayOf,
  tokensToDisplay,
} from '../mentions'

const abv = { kind: 'user', id: 10, name: 'abv' }
const abvLong = { kind: 'user', id: 11, name: 'abv long' }

function pick(candidate) {
  return { display: mentionDisplayOf(candidate), token: formatMentionToken(candidate) }
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('mention display conversion', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows only the name in the composer and restores the full token on send', () => {
    expect(displayToTokens('hello @abv test', [pick(abv)])).toBe('hello @[abv](u:10) test')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('prefers the longest name when one name starts with another', () => {
    const mentions = [pick(abv), pick(abvLong)]
    expect(displayToTokens('hi @abv long and @abv', mentions)).toBe('hi @[abv long](u:11) and @[abv](u:10)')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('leaves text alone when the typed name is only a prefix of a longer word', () => {
    expect(displayToTokens('mail me@abv.com or @abvx', [pick(abv)])).toBe('mail me@abv.com or @abvx')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('does nothing when no mention was picked', () => {
    expect(displayToTokens('plain @abv text', [])).toBe('plain @abv text')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('recognizes a typed name without picking, ignoring case', () => {
    const auto = buildAutoMentions({
      members: [{ userId: 10, name: 'abv' }, { userId: 3, name: 'me' }],
      roles: [],
      canMentionEveryone: false,
      currentUserId: 3,
    })
    expect(displayToTokens('hey @ABV and @me', auto)).toBe('hey @[abv](u:10) and @me')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('skips names shared by two people and everyone without permission', () => {
    const members = [{ userId: 1, name: 'Sam' }, { userId: 2, name: 'sam' }]
    const auto = buildAutoMentions({ members, roles: [], canMentionEveryone: false, currentUserId: 9 })
    expect(displayToTokens('@sam @everyone', auto)).toBe('@sam @everyone')
    const allowed = buildAutoMentions({ members: [], roles: [{ id: 5, name: 'Mods' }], canMentionEveryone: true, currentUserId: 9 })
    expect(displayToTokens('@everyone @Mods', allowed)).toBe('@[everyone](e:0) @[Mods](r:5)')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('finds a whole mention next to the caret for atomic delete', () => {
    const mentions = [pick(abv)]
    expect(findMentionAtCaret('hi @abv', 7, mentions, 'backward')).toEqual({ start: 3, end: 7 })
    expect(findMentionAtCaret('hi @abv more', 3, mentions, 'forward')).toEqual({ start: 3, end: 7 })
    expect(findMentionAtCaret('mail me@abv', 11, mentions, 'backward')).toBeNull()
    expect(findMentionAtCaret('hi @abvx', 7, mentions, 'backward')).toBeNull()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('round trips an existing post when editing', () => {
    const stored = 'ping @[abv](u:10) and @[everyone](e:0)'
    const { text, mentions } = tokensToDisplay(stored)
    expect(text).toBe('ping @abv and @everyone')
    expect(displayToTokens(text, mentions)).toBe(stored)
  })
})
