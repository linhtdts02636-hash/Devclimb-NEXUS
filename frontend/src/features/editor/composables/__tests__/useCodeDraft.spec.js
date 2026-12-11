// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent } from 'vue'
import { mount } from '@vue/test-utils'
import {
  readCodeDraft,
  removeCodeDraft,
  useCodeDraft,
  writeCodeDraft,
  writePreferredLanguage,
} from '../useCodeDraft'

describe('useCodeDraft', () => {
  beforeEach(() => {
    window.localStorage.clear()
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('isolates drafts by userId, puzzleId, and languageId', () => {
    writeCodeDraft(1, 10, 'python', 'print(1)')
    writeCodeDraft(2, 10, 'python', 'print(2)')
    writeCodeDraft(1, 10, 'java', 'class Solution {}')

    expect(readCodeDraft(1, 10, 'python')).toBe('print(1)')
    expect(readCodeDraft(2, 10, 'python')).toBe('print(2)')
    expect(readCodeDraft(1, 10, 'java')).toBe('class Solution {}')

    removeCodeDraft(1, 10, 'python')
    expect(readCodeDraft(1, 10, 'python')).toBeNull()
    expect(readCodeDraft(2, 10, 'python')).toBe('print(2)')
  })

  it('debounces saves, skips saves inside runWithoutSave, and restores preferred language', () => {
    let api
    const Host = defineComponent({
      setup() {
        api = useCodeDraft({
          getUserId: () => 7,
          getPuzzleId: () => 55,
          getLanguageId: () => 'python',
        })
        return () => null
      },
    })
    mount(Host)

    api.runWithoutSave(() => {
      api.scheduleSave('starter')
    })
    vi.advanceTimersByTime(300)
    expect(readCodeDraft(7, 55, 'python')).toBeNull()

    api.scheduleSave('user-code')
    expect(readCodeDraft(7, 55, 'python')).toBeNull()
    vi.advanceTimersByTime(250)
    expect(readCodeDraft(7, 55, 'python')).toBe('user-code')
    expect(api.restoreDraft('fallback')).toBe('user-code')

    api.clearDraft()
    expect(api.restoreDraft('fallback')).toBe('fallback')

    writePreferredLanguage(7, 55, 'java')
    expect(api.getPreferredLanguage(['python', 'java'])).toBe('java')
    expect(api.getPreferredLanguage(['python'])).toBeNull()
  })
})
