<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchContests } from '../../features/contest/contestApi'
import { exploreCommunities } from '../../features/community/communityApi'
import { fetchCommunityTags } from '../../features/community/communityTagApi'
import { fetchLanguages, fetchPuzzles, fetchTags } from '../../features/puzzle/puzzleApi'
import { searchUsers } from '../../features/user/userApi'
import { useAuthStore } from '../../stores/authStore'

const ICON_PATHS = {
  puzzle: '<path d="m8 8-4 4 4 4M16 8l4 4-4 4"/>',
  community: '<circle cx="9" cy="8" r="3"/><path d="M3 20a6 6 0 0 1 12 0M16 4.5a3 3 0 0 1 0 6M21 20a6 6 0 0 0-4-5.6"/>',
  contest: '<path d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0zM7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3"/>',
  person: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
  recent: '<path d="M3 12a9 9 0 1 0 2.6-6.4L3 8M3 3v5h5M12 7v5l3 2"/>',
  tag: '<path d="M4 4h7l9 9-7 7-9-9zM8.5 8.5h.01"/>',
}

// Mỗi catalog có trang kết quả riêng. Lệnh lọc chỉ có ở puzzle và community: contest và người dùng không có bảng tag.
const CATALOGS = {
  puzzle: { label: 'Puzzles', noun: 'puzzle' },
  community: { label: 'Communities', noun: 'community' },
  contest: { label: 'Contests', noun: 'contest' },
  person: { label: 'People', noun: 'person' },
}
// Lệnh puzzle dịch sang cú pháp q của trang /puzzles (#tag, -#tag, :lang, -:lang) mà backend PuzzleService đã hiểu.
const COMMANDS = {
  ptag: { catalog: 'puzzle', source: 'puzzleTag', puzzlePrefix: '#', description: 'Include puzzle tag' },
  '-ptag': { catalog: 'puzzle', source: 'puzzleTag', puzzlePrefix: '-#', description: 'Exclude puzzle tag' },
  lang: { catalog: 'puzzle', source: 'language', puzzlePrefix: ':', description: 'Include language' },
  '-lang': { catalog: 'puzzle', source: 'language', puzzlePrefix: '-:', description: 'Exclude language' },
  ctag: { catalog: 'community', source: 'communityTag', description: 'Filter communities by tag' },
}
// Mẫu cú pháp hiện trong bảng "?": chữ thường và tiền tố "-" không phải lệnh nên đứng riêng.
const PLAIN_SYNTAX = [
  { before: 'word', meta: 'Match name in any catalog', insertText: 'two', icon: 'recent' },
  { before: '-word', meta: 'Exclude a word (puzzles)', insertText: '-two', icon: 'puzzle' },
]
// "a||b" nghĩa là có a hoặc b; chỉ puzzle hỗ trợ (cộng đồng chỉ lọc theo AND).
const OR_SYNTAX = [
  { before: 'ptag:a||b', meta: 'Any of these tags (puzzles)', insertText: 'ptag:array||dp ' },
  { before: 'lang:a||b', meta: 'Any of these languages (puzzles)', insertText: 'lang:java||python ' },
]
const COMMAND_PATTERN = /^(ptag|-ptag|lang|-lang|ctag):(.*)$/i
const MATCH_LIMIT = 3
const TAG_SUGGESTION_LIMIT = 8
const SEARCH_DELAY = 250
const RECENT_STORAGE_KEY = 'devclimb.recentSearches'
const RECENT_LIMIT = 4

const router = useRouter()
const authStore = useAuthStore()
const query = ref('')
const isOpen = ref(false)
const activeIndex = ref(-1)
const inputElement = ref(null)
const listElement = ref(null)
const isHelpOpen = ref(false)
const matches = ref([])
const tagSuggestions = ref([])
const recentSearches = ref(loadRecentSearches())

let matchTimer = null
let matchNumber = 0
let tagNumber = 0

function loadRecentSearches() {
  try {
    const stored = JSON.parse(window.localStorage.getItem(RECENT_STORAGE_KEY) ?? '[]')
    return Array.isArray(stored) ? stored.filter((text) => typeof text === 'string').slice(0, RECENT_LIMIT) : []
  } catch {
    return []
  }
}

function rememberSearch(text) {
  recentSearches.value = [text, ...recentSearches.value.filter((previous) => previous !== text)].slice(0, RECENT_LIMIT)
  try {
    window.localStorage.setItem(RECENT_STORAGE_KEY, JSON.stringify(recentSearches.value))
  } catch {
    // Không lưu được (chế độ riêng tư, bị chặn): bỏ qua, chỉ mất lịch sử.
  }
}

// Vị trí con trỏ trong ô nhập; null nghĩa là ở cuối chuỗi. Cập nhật mỗi lần gõ, bấm hay di chuyển con trỏ.
const caret = ref(null)

function syncCaret() {
  caret.value = inputElement.value?.selectionStart ?? null
}

// Lựa chọn sau "||" có thể lặp lại tên lệnh ("ptag:a||ptag:b"); bỏ tên lệnh để còn lại giá trị.
function stripCommandPrefix(alternative) {
  return alternative.replace(/^(?:ptag|-ptag|lang|-lang|ctag):/i, '')
}

function splitAlternatives(value) {
  return value.replace(/\s*\|\|\s*/g, '||').split('||').map((alternative) => stripCommandPrefix(alternative).trim().toLowerCase()).filter(Boolean)
}

// Tách ô nhập thành: các tag đã chốt, chữ thường, và token đang gõ dở (token chứa con trỏ, nên sửa giữa chuỗi vẫn đúng).
const parsed = computed(() => {
  const raw = query.value
  const caretPosition = Math.min(caret.value ?? raw.length, raw.length)
  // Một token có thể nối nhiều lựa chọn bằng "||", kể cả khi có dấu cách quanh nó: "ptag:array || dp".
  // Đuôi "||" (và dấu cách sau nó) cũng thuộc token để gõ dở "ptag:array || " vẫn gợi ý tag tiếp theo.
  const tokens = [...raw.matchAll(/\S+(?:\s*\|\|\s*\S+)*(?:\s*\|\|\s*)?/g)].map((found) => ({ text: found[0], start: found.index, end: found.index + found[0].length }))
  const draftToken = tokens.find((token) => token.start < caretPosition && caretPosition <= token.end) ?? null
  const draft = draftToken?.text ?? ''
  const filters = []
  const words = []
  for (const token of tokens) {
    if (token === draftToken) continue
    const command = token.text.match(COMMAND_PATTERN)
    const alternatives = command ? splitAlternatives(command[2]) : []
    if (command && alternatives.length) filters.push({ command: command[1].toLowerCase(), value: alternatives.join('||') })
    else words.push(token.text)
  }
  const draftCommand = draft.match(COMMAND_PATTERN)
  const draftAlternatives = draftCommand ? draftCommand[2].replace(/\s*\|\|\s*/g, '||').split('||') : []
  return {
    filters,
    words,
    draft,
    // Khoảng ký tự của token đang gõ dở; không có token thì là điểm chèn tại con trỏ.
    draftRange: draftToken ? { start: draftToken.start, end: draftToken.end } : { start: caretPosition, end: caretPosition },
    // Đang gõ giá trị tag, ví dụ "ptag:arr".
    // "text" là lựa chọn cuối đang gõ; "base" là các lựa chọn đã có phía trước ("array||") để chèn lại nguyên vẹn.
    draftTag: draftCommand
      ? {
          command: draftCommand[1].toLowerCase(),
          text: stripCommandPrefix(draftAlternatives[draftAlternatives.length - 1]).toLowerCase(),
          base: draftAlternatives.slice(0, -1).map((alternative) => `${stripCommandPrefix(alternative)}||`).join(''),
        }
      : null,
    // Đang gõ dở tên lệnh, ví dụ "pt" hoặc "c": gợi ý lệnh nhưng vẫn là chữ thường nếu người dùng không chọn.
    draftPrefix: !draftCommand && draft ? draft.toLowerCase() : '',
  }
})

// Đã dùng lệnh của catalog nào thì chỉ còn gợi ý lệnh và dòng "in ..." của catalog đó.
const lockedCatalog = computed(() => {
  const { filters, draftTag } = parsed.value
  const command = filters[0]?.command ?? draftTag?.command
  return command ? COMMANDS[command].catalog : null
})

const allowedCommands = computed(() => Object.keys(COMMANDS).filter((command) => !lockedCatalog.value || COMMANDS[command].catalog === lockedCatalog.value))

// Chữ dùng để tìm theo tên: các từ đã chốt cộng token dở dang nếu nó không phải lệnh.
const searchText = computed(() => {
  const { words, draft, draftTag } = parsed.value
  return [...words, ...(draft && !draftTag ? [draft] : [])].join(' ')
})

// Mọi bộ lọc sẽ áp dụng: lệnh đã chốt cộng lệnh đang gõ dở nếu đã có giá trị.
const chosenFilters = computed(() => {
  const { filters, draftTag } = parsed.value
  return draftTag?.text ? [...filters, { command: draftTag.command, value: `${draftTag.base}${draftTag.text}` }] : filters
})

const isSignedIn = computed(() => authStore.status === 'authenticated')

function splitMatch(name, lowerQuery) {
  const start = lowerQuery ? name.toLowerCase().indexOf(lowerQuery) : -1
  if (start < 0) return { before: name, match: '', after: '' }
  return { before: name.slice(0, start), match: name.slice(start, start + lowerQuery.length), after: name.slice(start + lowerQuery.length) }
}

function pathFor(catalog, text, filters) {
  if (catalog === 'puzzle') {
    // Loại trừ không có dạng "một trong": "-ptag:a||b" thành hai điều kiện loại trừ riêng. Còn lại "#a||b" nghĩa là có a hoặc b.
    const syntax = filters.flatMap((filter) => {
      const { puzzlePrefix } = COMMANDS[filter.command]
      return puzzlePrefix.startsWith('-') ? filter.value.split('||').map((value) => `${puzzlePrefix}${value}`) : [`${puzzlePrefix}${filter.value}`]
    })
    return { path: '/puzzles', query: { q: [text, ...syntax].filter(Boolean).join(' ') } }
  }
  // Các catalog khác không có tiền tố loại trừ "-", nên bỏ các từ bắt đầu bằng "-" khỏi chữ tìm.
  const plainText = text.split(/\s+/).filter((word) => word && !word.startsWith('-')).join(' ')
  if (catalog === 'community') {
    const nextQuery = {}
    if (plainText) nextQuery.q = plainText
    // Trang explore chỉ lọc AND, nên "a||b" thành hai tag riêng.
    const tags = filters.flatMap((filter) => filter.value.split('||'))
    if (tags.length) nextQuery.ctag = tags
    return { path: '/explore/communities', query: nextQuery }
  }
  if (catalog === 'contest') return { path: '/contests', query: { q: plainText } }
  return { path: '/people', query: { q: plainText } }
}

// Mỗi nhóm có dạng { title, items, emptyText }. Mỗi mục được đánh số liên tục để điều hướng bằng bàn phím.
const sections = computed(() => {
  const text = searchText.value
  const lowerText = text.toLowerCase()
  const { draftTag, draftPrefix } = parsed.value
  const built = []

  // Lệnh còn được phép: ẩn lệnh của catalog khác khi đã dùng lệnh, và chỉ khớp phần đang gõ dở.
  const commandItems = allowedCommands.value
    .filter((command) => !draftPrefix || command.startsWith(draftPrefix))
    .map((command) => ({
      icon: COMMANDS[command].catalog,
      before: `${command}:`,
      match: '',
      after: '',
      meta: COMMANDS[command].description,
      action: 'insert',
      insertText: `${command}:`,
    }))

  // Bảng "?" liệt kê toàn bộ cú pháp; bấm một dòng để chèn mẫu vào ô nhập.
  if (isHelpOpen.value) {
    const plainItems = PLAIN_SYNTAX.map((syntax) => ({
      icon: syntax.icon,
      before: syntax.before,
      match: '',
      after: '',
      meta: syntax.meta,
      action: 'insert',
      insertText: syntax.insertText,
    }))
    const helpCommands = Object.keys(COMMANDS).map((command) => ({
      icon: COMMANDS[command].catalog,
      before: `${command}:`,
      match: '',
      after: '',
      meta: COMMANDS[command].description,
      action: 'insert',
      insertText: `${command}:`,
    }))
    const orItems = OR_SYNTAX.map((syntax) => ({
      icon: 'puzzle',
      before: syntax.before,
      match: '',
      after: '',
      meta: syntax.meta,
      action: 'insert',
      insertText: syntax.insertText,
    }))
    const sectionsForHelp = [{ title: 'Search syntax · click to insert', items: [...plainItems, ...helpCommands, ...orItems] }]
    let helpIndex = 0
    sectionsForHelp[0].items.forEach((item) => (item.index = helpIndex++))
    return sectionsForHelp
  }

  if (draftTag) {
    const command = draftTag.command
    const noun = CATALOGS[COMMANDS[command].catalog].noun
    const sourceLabel = COMMANDS[command].source === 'language' ? 'Languages' : 'Tags'
    built.push({
      title: `${sourceLabel} · ${command}:`,
      emptyText: !isSignedIn.value
        ? `Sign in to see ${sourceLabel.toLowerCase()}.`
        : draftTag.text ? `No match for “${draftTag.text}”.` : `No ${sourceLabel.toLowerCase()} yet.`,
      items: tagSuggestions.value.map((tag) => ({
        icon: 'tag',
        ...splitMatch(tag.name, draftTag.text),
        meta: tag.count == null ? '' : `${tag.count} ${tag.count === 1 ? noun : `${noun}s`}`,
        action: 'insert',
        insertText: `${command}:${draftTag.base}${tag.name} `,
      })),
    })
  }

  const hasQuery = Boolean(text || chosenFilters.value.length)
  if (hasQuery) {
    // Có lệnh lọc thì chỉ catalog của lệnh đó lọc được; không có thì cả bốn catalog.
    const catalogKeys = lockedCatalog.value ? [lockedCatalog.value] : Object.keys(CATALOGS)
    const tagSummary = chosenFilters.value.map((filter) => `${filter.command}:${filter.value}`).join(' ')
    built.push({
      title: '',
      items: catalogKeys.map((catalog) => ({
        icon: catalog,
        before: [text, tagSummary].filter(Boolean).join(' '),
        match: '',
        after: '',
        suffix: ` in ${CATALOGS[catalog].label}`,
        meta: '',
        action: 'navigate',
        to: pathFor(catalog, text, chosenFilters.value),
        remember: query.value.trim(),
      })),
    })
  }

  if (text && !chosenFilters.value.length && matches.value.length) {
    built.push({
      title: 'Top matches',
      items: matches.value.map((entry) => ({
        icon: entry.catalog,
        ...splitMatch(entry.name, lowerText),
        meta: `${CATALOGS[entry.catalog].noun} · ${entry.meta}`,
        action: 'navigate',
        to: entry.to,
      })),
    })
  }

  if (!hasQuery && !draftTag && !draftPrefix && recentSearches.value.length) {
    built.push({
      title: 'Recent',
      items: recentSearches.value.map((recent) => ({ icon: 'recent', ...splitMatch(recent, ''), meta: '', action: 'replace', insertText: recent })),
    })
  }

  // Lệnh đứng sau danh sách catalog để Enter vẫn tìm chữ vừa gõ thay vì chèn lệnh.
  if (!draftTag && commandItems.length) {
    built.push({ title: 'Commands', items: commandItems })
  }

  let index = 0
  built.forEach((section) => section.items.forEach((item) => (item.index = index++)))
  return built.filter((section) => section.items.length || section.emptyText)
})

const allItems = computed(() => sections.value.flatMap((section) => section.items))

async function loadMatches(text) {
  const currentSearch = ++matchNumber
  const settled = await Promise.allSettled([
    fetchPuzzles({ q: text, size: MATCH_LIMIT }),
    exploreCommunities({ query: text, size: MATCH_LIMIT }),
    fetchContests({ query: text, size: MATCH_LIMIT }),
    searchUsers(text, MATCH_LIMIT),
  ])
  if (currentSearch !== matchNumber) return
  const [puzzles, communities, contests, people] = settled.map((result) => (result.status === 'fulfilled' ? result.value : null))
  matches.value = [
    ...(Array.isArray(puzzles) ? puzzles : []).slice(0, MATCH_LIMIT).map((puzzle) => ({
      catalog: 'puzzle',
      name: puzzle.title || puzzle.functionName || 'Untitled puzzle',
      meta: (puzzle.difficulty ?? '').toLowerCase(),
      to: `/puzzle/${puzzle.id}`,
    })),
    ...(communities?.items ?? []).map((community) => ({
      catalog: 'community',
      name: community.name,
      meta: `${community.memberCount} members`,
      to: `/community/${community.name}`,
    })),
    ...(contests?.contests ?? []).slice(0, MATCH_LIMIT).map((contest) => ({
      catalog: 'contest',
      name: contest.title,
      meta: (contest.status ?? '').toLowerCase(),
      to: `/contest/${contest.id}`,
    })),
    ...(Array.isArray(people) ? people : []).map((person) => ({
      catalog: 'person',
      name: person.name,
      meta: '',
      to: `/user/${person.id}`,
    })),
  ]
}

async function loadTagSuggestions(command, text) {
  const currentLoad = ++tagNumber
  try {
    const source = COMMANDS[command].source
    let tags
    if (source === 'puzzleTag') {
      const all = await fetchTags()
      tags = all.filter((tag) => tag.name.toLowerCase().includes(text)).map((tag) => ({ name: tag.name, count: tag.puzzleCount ?? 0 }))
    } else if (source === 'language') {
      const all = await fetchLanguages()
      // Ngôn ngữ có dấu cách không gõ được thành một token nên bỏ qua.
      tags = all.filter((name) => !/\s/.test(name) && name.toLowerCase().includes(text)).map((name) => ({ name: name.toLowerCase(), count: null }))
    } else {
      const all = await fetchCommunityTags(text)
      tags = all.filter((tag) => tag.communityCount > 0).map((tag) => ({ name: tag.name, count: tag.communityCount }))
    }
    if (currentLoad !== tagNumber) return
    const draftBase = parsed.value.draftTag?.base ?? ''
    const taken = new Set([
      ...parsed.value.filters.filter((filter) => filter.command === command).flatMap((filter) => filter.value.split('||')),
      ...draftBase.split('||').filter(Boolean),
    ])
    tagSuggestions.value = tags.filter((tag) => !taken.has(tag.name.toLowerCase())).slice(0, TAG_SUGGESTION_LIMIT)
  } catch {
    if (currentLoad === tagNumber) tagSuggestions.value = []
  }
}

// Theo dõi cả token chứa con trỏ: bấm vào giữa "ptag:ar" cũng phải nạp lại gợi ý dù chữ không đổi.
watch([query, () => parsed.value.draft], () => {
  activeIndex.value = -1
  isHelpOpen.value = false
  window.clearTimeout(matchTimer)
  // Bỏ kết quả của mọi yêu cầu đang bay: chữ đã đổi nên chúng không còn khớp, kể cả khi lần này không gửi yêu cầu mới.
  matchNumber++
  tagNumber++
  const { draftTag } = parsed.value
  const text = searchText.value
  if (!isSignedIn.value) {
    matches.value = []
    tagSuggestions.value = []
    return
  }
  if (!draftTag) tagSuggestions.value = []
  if (!text || chosenFilters.value.length) matches.value = []
  matchTimer = window.setTimeout(() => {
    if (draftTag) loadTagSuggestions(draftTag.command, draftTag.text)
    if (text && !chosenFilters.value.length) loadMatches(text)
    else matches.value = []
  }, SEARCH_DELAY)
})

function open() {
  activeIndex.value = -1
  isOpen.value = true
}

function toggleHelp() {
  isHelpOpen.value = !isHelpOpen.value
  activeIndex.value = -1
  isOpen.value = true
  nextTick(() => inputElement.value?.focus())
}

function close() {
  isOpen.value = false
  isHelpOpen.value = false
  activeIndex.value = -1
}

function setActive(index) {
  const count = allItems.value.length
  if (!count) return
  activeIndex.value = (index + count) % count
  nextTick(() => listElement.value?.querySelector('[aria-selected="true"]')?.scrollIntoView({ block: 'nearest' }))
}

// Thay token đang gõ dở bằng văn bản được chọn và giữ hộp mở để gõ tiếp.
function insertAtDraft(insertText) {
  const { start, end } = parsed.value.draftRange
  const after = query.value.slice(end)
  // Phần còn lại đã bắt đầu bằng dấu cách thì bỏ dấu cách cuối của đoạn chèn để không thành hai dấu cách.
  const inserted = insertText.endsWith(' ') && /^\s/.test(after) ? insertText.trimEnd() : insertText
  query.value = query.value.slice(0, start) + inserted + after
  const nextCaret = start + inserted.length
  nextTick(() => {
    inputElement.value?.focus()
    inputElement.value?.setSelectionRange(nextCaret, nextCaret)
    syncCaret()
  })
}

function choose(item) {
  if (!item) return
  if (item.action === 'insert') {
    insertAtDraft(item.insertText)
    return
  }
  if (item.action === 'replace') {
    query.value = item.insertText
    caret.value = null
    nextTick(() => inputElement.value?.focus())
    return
  }
  if (item.remember) rememberSearch(item.remember)
  close()
  inputElement.value?.blur()
  router.push(item.to)
}

function handleKeydown(event) {
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    setActive(activeIndex.value + 1)
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    setActive(activeIndex.value - 1)
  } else if (event.key === 'Enter') {
    event.preventDefault()
    choose(allItems.value[activeIndex.value > -1 ? activeIndex.value : 0])
  } else if (event.key === 'Escape') {
    close()
    inputElement.value?.blur()
  }
}

function focusSearch() {
  isOpen.value = true
  // Trên điện thoại, ô nhập bị ẩn cho tới khi hộp tìm kiếm mở, nên phải focus sau khi DOM cập nhật.
  nextTick(() => inputElement.value?.focus())
}

// Nhấn "/" ở bất kỳ đâu (ngoài ô nhập liệu) để chuyển tới ô tìm kiếm.
function handleSlashShortcut(event) {
  const tagName = event.target.tagName
  if (event.key !== '/' || tagName === 'INPUT' || tagName === 'TEXTAREA' || event.target.isContentEditable) return
  event.preventDefault()
  focusSearch()
}

onMounted(() => window.addEventListener('keydown', handleSlashShortcut))
onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleSlashShortcut)
  window.clearTimeout(matchTimer)
})
</script>

<template>
  <div class="srch" :class="{ open: isOpen }">
    <button class="sbtn" type="button" aria-label="Search" tabindex="-1" @click="focusSearch">
      <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="m20 20-3.5-3.5" /></svg>
    </button>
    <input
      ref="inputElement"
      v-model="query"
      type="search"
      placeholder="Search puzzles, communities, people"
      autocomplete="off"
      spellcheck="false"
      role="combobox"
      aria-label="Search DevClimb"
      aria-controls="nav-search-options"
      aria-autocomplete="list"
      :aria-expanded="isOpen"
      :aria-activedescendant="activeIndex > -1 ? `nav-search-option-${activeIndex}` : undefined"
      @focus="open"
      @input="isOpen = true; syncCaret()"
      @click="syncCaret"
      @keyup="syncCaret"
      @keydown="handleKeydown"
      @blur="close"
    />
    <!-- Chặn mousedown để bấm "?" không làm ô nhập mất focus (mất focus sẽ đóng hộp ngay). -->
    <button class="help" type="button" aria-label="Search syntax help" :aria-pressed="isHelpOpen" tabindex="-1" @mousedown.prevent @click="toggleHelp">?</button>
    <kbd aria-hidden="true">/</kbd>

    <!-- Chặn mousedown để khi bấm vào một dòng, ô nhập không bị mất focus trước khi sự kiện click xảy ra. -->
    <div
      v-show="isOpen"
      id="nav-search-options"
      ref="listElement"
      class="sugg"
      role="listbox"
      aria-label="Search suggestions"
      @mousedown.prevent
    >
      <template v-for="(section, sectionIndex) in sections" :key="`${sectionIndex}-${section.title}`">
        <div v-if="section.title" class="grp">{{ section.title }}</div>
        <div
          v-for="item in section.items"
          :id="`nav-search-option-${item.index}`"
          :key="item.index"
          role="option"
          :aria-selected="item.index === activeIndex"
          @click="choose(item)"
          @mousemove="item.index !== activeIndex && setActive(item.index)"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true" v-html="ICON_PATHS[item.icon]"></svg>
          <span class="nm"><b>{{ item.before }}<mark v-if="item.match">{{ item.match }}</mark>{{ item.after }}</b>{{ item.suffix }}</span>
          <span class="meta">{{ item.meta }}</span>
          <span class="ent">↵</span>
        </div>
        <div v-if="section.emptyText && !section.items.length" class="none">{{ section.emptyText }}</div>
      </template>
      <div class="ft" aria-hidden="true"><span>↑↓ navigate</span><span>↵ open</span><span>esc close</span></div>
    </div>
  </div>
</template>

<style scoped>
.srch {
  position: relative;
  flex: 1;
  min-width: 0;
  max-width: 420px;
  display: flex;
  align-items: center;
  gap: var(--s-1);
  height: 40px;
  padding: 0 var(--s-2) 0 var(--s-1);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 10px;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.srch:focus-within {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.srch svg,
.sugg svg {
  flex: none;
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.sbtn {
  flex: none;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  color: var(--tx2);
}

.srch input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: none;
  background: none;
  font: 400 var(--t-sm) var(--f-head);
  color: var(--tx);
}

.srch input::placeholder {
  color: var(--tx2);
}

.srch input::-webkit-search-cancel-button {
  display: none;
}

.srch kbd {
  padding: 1px 6px;
  border: 1px solid var(--line2);
  border-radius: 5px;
  font: 400 11px var(--f-mono);
  color: var(--tx2);
}

.srch:focus-within kbd {
  display: none;
}

.help {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 5px;
  font: 500 11px/1 var(--f-mono);
  color: var(--tx2);
  transition: color 0.15s var(--ease), border-color 0.15s var(--ease);
}

.help:hover,
.help[aria-pressed='true'] {
  color: var(--tx);
  border-color: var(--ac);
}

.sugg {
  position: absolute;
  top: calc(100% + 8px);
  left: -1px;
  right: -1px;
  z-index: 50;
  max-height: min(70vh, 480px);
  overflow: auto;
  padding: var(--s-2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
  box-shadow: var(--sh-card);
}

.grp {
  padding: var(--s-3) var(--s-3) var(--s-1);
  font: 400 11px var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.grp:first-child {
  padding-top: var(--s-1);
}

[role='option'] {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  padding: 9px var(--s-3);
  border-radius: var(--r-sm);
  font-size: var(--t-sm);
  color: var(--tx2);
  cursor: pointer;
}

[role='option'] b {
  font-weight: 500;
  color: var(--tx);
}

[role='option'] mark {
  background: none;
  color: var(--ac);
}

[aria-selected='true'] {
  background: var(--s2);
}

.nm {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.meta {
  margin-left: auto;
  font: 400 var(--t-xs) var(--f-mono);
  white-space: nowrap;
  color: var(--tx2);
}

.ent {
  visibility: hidden;
  font: 400 11px var(--f-mono);
  color: var(--tx2);
}

[aria-selected='true'] .ent {
  visibility: visible;
}

.none {
  padding: var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.ft {
  display: flex;
  gap: var(--s-4);
  margin-top: var(--s-2);
  padding: var(--s-3) var(--s-3) var(--s-1);
  border-top: 1px solid var(--line);
  font: 400 11px var(--f-mono);
  color: var(--tx2);
}

/* Trên điện thoại, hộp tìm kiếm thu gọn thành biểu tượng và mở rộng phủ lên navbar khi được mở. */
@media (max-width: 600px) {
  .srch {
    flex: 0 0 40px;
    justify-content: center;
    margin-left: auto;
    padding: 0;
  }

  .srch input,
  .srch kbd,
  .help,
  .ft {
    display: none;
  }

  .srch.open .help {
    display: inline-flex;
  }

  .srch.open {
    position: absolute;
    top: 14px;
    left: var(--s-4);
    right: var(--s-4);
    z-index: 5;
    max-width: none;
    justify-content: flex-start;
    padding: 0 var(--s-2) 0 var(--s-1);
  }

  .srch.open input {
    display: block;
  }
}
</style>
