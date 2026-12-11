import { onBeforeUnmount } from 'vue'

const DRAFT_PREFIX = 'dc-puzzle-draft'
const LANG_PREFIX = 'dc-puzzle-lang'
const SAVE_DELAY_MS = 250

function draftKey(userId, puzzleId, languageId) {
  if (!puzzleId || !languageId) return null
  return `${DRAFT_PREFIX}:${userId ?? 'anon'}:${puzzleId}:${languageId}`
}

function languageKey(userId, puzzleId) {
  if (!puzzleId) return null
  return `${LANG_PREFIX}:${userId ?? 'anon'}:${puzzleId}`
}

export function readCodeDraft(userId, puzzleId, languageId) {
  const key = draftKey(userId, puzzleId, languageId)
  if (!key) return null
  try {
    return window.localStorage.getItem(key)
  } catch {
    return null
  }
}

export function writeCodeDraft(userId, puzzleId, languageId, code) {
  const key = draftKey(userId, puzzleId, languageId)
  if (!key || typeof code !== 'string') return
  try {
    window.localStorage.setItem(key, code)
  } catch {
    // Bỏ qua khi trình duyệt chặn localStorage hoặc hết dung lượng.
  }
}

export function removeCodeDraft(userId, puzzleId, languageId) {
  const key = draftKey(userId, puzzleId, languageId)
  if (!key) return
  try {
    window.localStorage.removeItem(key)
  } catch {
    // Bỏ qua lỗi quyền truy cập storage.
  }
}

export function readPreferredLanguage(userId, puzzleId) {
  const key = languageKey(userId, puzzleId)
  if (!key) return null
  try {
    return window.localStorage.getItem(key)
  } catch {
    return null
  }
}

export function writePreferredLanguage(userId, puzzleId, languageId) {
  const key = languageKey(userId, puzzleId)
  if (!key || !languageId) return
  try {
    window.localStorage.setItem(key, languageId)
  } catch {
    // Bỏ qua lỗi quyền truy cập storage.
  }
}

// Quản lý lưu/khôi phục bản nháp code theo (userId, puzzleId, languageId) trong localStorage.
export function useCodeDraft({ getUserId, getPuzzleId, getLanguageId }) {
  let saveTimer = null
  let restoring = false

  function cancelPendingSave() {
    if (saveTimer !== null) {
      window.clearTimeout(saveTimer)
      saveTimer = null
    }
  }

  // Chặn việc ghi đè bản nháp khi code trong editor được nạp bằng code (loadPuzzle, đổi ngôn ngữ, reset).
  function runWithoutSave(fn) {
    restoring = true
    try {
      return fn()
    } finally {
      restoring = false
    }
  }

  function scheduleSave(code, languageId = getLanguageId()) {
    if (restoring || typeof code !== 'string') return
    const userId = getUserId()
    const puzzleId = getPuzzleId()
    if (!puzzleId || !languageId) return

    cancelPendingSave()
    saveTimer = window.setTimeout(() => {
      saveTimer = null
      writeCodeDraft(userId, puzzleId, languageId, code)
    }, SAVE_DELAY_MS)
  }

  function flushSave(code, languageId = getLanguageId()) {
    cancelPendingSave()
    if (restoring || typeof code !== 'string') return
    writeCodeDraft(getUserId(), getPuzzleId(), languageId, code)
  }

  function clearDraft(languageId = getLanguageId()) {
    cancelPendingSave()
    removeCodeDraft(getUserId(), getPuzzleId(), languageId)
  }

  function restoreDraft(fallback, languageId = getLanguageId()) {
    return readCodeDraft(getUserId(), getPuzzleId(), languageId) ?? fallback
  }

  function getPreferredLanguage(allowedLanguageIds) {
    const saved = readPreferredLanguage(getUserId(), getPuzzleId())
    if (!saved) return null
    return allowedLanguageIds.includes(saved) ? saved : null
  }

  function savePreferredLanguage(languageId = getLanguageId()) {
    writePreferredLanguage(getUserId(), getPuzzleId(), languageId)
  }

  onBeforeUnmount(cancelPendingSave)

  return {
    runWithoutSave,
    scheduleSave,
    flushSave,
    clearDraft,
    restoreDraft,
    getPreferredLanguage,
    savePreferredLanguage,
  }
}
