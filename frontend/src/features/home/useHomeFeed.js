import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import {
  createSampleFeedPool,
  ONBOARDING_LANGUAGES,
  ONBOARDING_LEVELS,
  SAMPLE_SUGGESTED_COMMUNITIES,
} from '../../sample/sampleHomeData'

const STORAGE_MODE_KEY = 'dc-home-mode'
const STORAGE_ONB_KEY = 'dc-home-onb'
const PAGE_SIZE = 6

// Đọc/ghi localStorage an toàn khi trình duyệt chặn lưu trữ (chế độ riêng tư hoặc môi trường test).
function readStorage(key) {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function writeStorage(key, value) {
  try {
    localStorage.setItem(key, value)
  } catch {
    // Bỏ qua khi không truy cập được localStorage.
  }
}

function createInitialOnboarding() {
  return {
    step: 1,
    langs: [],
    level: 'beginner',
    d1: false,
    d2: false,
    d3: false,
    finished: false,
  }
}

function loadSavedOnboarding() {
  const raw = readStorage(STORAGE_ONB_KEY)
  if (!raw) return createInitialOnboarding()
  try {
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed !== 'object' || !Array.isArray(parsed.langs)) {
      return createInitialOnboarding()
    }
    return { ...createInitialOnboarding(), ...parsed }
  } catch {
    return createInitialOnboarding()
  }
}

// Composable quản lý toàn bộ trạng thái trang Home Feed (lọc tab, phân trang, onboarding, tương tác thẻ).
export function useHomeFeed({ initialMode = null, onNotify = null } = {}) {
  const savedMode = initialMode || readStorage(STORAGE_MODE_KEY)
  const mode = ref(savedMode === 'returning' ? 'returning' : 'new')
  const filter = ref('all')
  const shown = ref(PAGE_SIZE)
  const isLoadingMore = ref(false)
  const announcementVisible = ref(true)
  const nowMs = ref(Date.now())

  const pool = ref(createSampleFeedPool(nowMs.value))
  const onboarding = reactive(loadSavedOnboarding())

  // Bản đồ trạng thái tương tác theo id mục feed / tên cộng đồng / handle người dùng.
  const whyOpen = reactive({})
  const hiddenItems = reactive({})
  const likedItems = reactive({})
  const savedItems = reactive({})
  const registeredContests = reactive({})
  const followedUsers = reactive({})
  const joinedCommunities = reactive({})

  let clockTimer = null
  let loadMoreTimer = null

  function startClock() {
    if (clockTimer) return
    clockTimer = setInterval(() => {
      nowMs.value = Date.now()
    }, 1000)
  }

  function stopClock() {
    clearInterval(clockTimer)
    clockTimer = null
    clearTimeout(loadMoreTimer)
    loadMoreTimer = null
  }

  onBeforeUnmount(stopClock)

  function saveOnboarding() {
    writeStorage(STORAGE_ONB_KEY, JSON.stringify({ ...onboarding }))
  }

  // Người dùng mới chưa hoàn tất hoặc chưa bỏ qua setup sẽ thấy thẻ hướng dẫn tập trung.
  const isOnboardingActive = computed(() => mode.value === 'new' && !onboarding.finished)

  const completedStepsCount = computed(
    () => (onboarding.d1 ? 1 : 0) + (onboarding.d2 ? 1 : 0) + (onboarding.d3 ? 1 : 0),
  )

  const showSetupBar = computed(
    () => mode.value === 'new' && onboarding.finished && completedStepsCount.value < 3,
  )

  const selectedLanguageLabels = computed(() =>
    ONBOARDING_LANGUAGES.filter((lang) => onboarding.langs.includes(lang.id)).map((lang) => lang.label),
  )

  const selectedLevelLabel = computed(() => {
    const found = ONBOARDING_LEVELS.find((lvl) => lvl.id === onboarding.level)
    return found ? found.label.toLowerCase() : 'just starting'
  })

  const joinedCommunityNames = computed(() =>
    Object.keys(joinedCommunities).filter((name) => joinedCommunities[name]),
  )

  // Danh sách mục feed đã lọc theo chế độ người xem (new / returning) và tab hiện tại.
  const filteredItems = computed(() => {
    const isNew = mode.value === 'new'
    const items = pool.value
      .filter((item) => (isNew ? Boolean(item.cold) : item.only !== 'new'))
      .filter((item) => filter.value === 'all' || item.type === filter.value)
      .map((item) => (isNew ? { ...item, ...item.cold } : item))

    return isNew ? items.sort((a, b) => a.cold.rank - b.cold.rank) : items
  })

  const visibleItems = computed(() => filteredItems.value.slice(0, shown.value))
  const hasMoreItems = computed(() => filteredItems.value.length > shown.value)

  function setMode(nextMode) {
    if (nextMode !== 'new' && nextMode !== 'returning') return
    if (nextMode === mode.value) return
    mode.value = nextMode
    writeStorage(STORAGE_MODE_KEY, nextMode)

    if (nextMode === 'new') {
      Object.assign(onboarding, createInitialOnboarding())
      Object.keys(joinedCommunities).forEach((key) => {
        delete joinedCommunities[key]
      })
      saveOnboarding()
      if (filter.value === 'people') {
        filter.value = 'all'
      }
    }
    shown.value = PAGE_SIZE
  }

  function setFilter(nextFilter) {
    filter.value = nextFilter
    shown.value = PAGE_SIZE
  }

  function loadMore() {
    if (isLoadingMore.value || !hasMoreItems.value) return
    isLoadingMore.value = true
    loadMoreTimer = setTimeout(() => {
      shown.value += PAGE_SIZE
      isLoadingMore.value = false
    }, 450)
  }

  function toggleWhy(id) {
    whyOpen[id] = !whyOpen[id]
  }

  function toggleSave(id) {
    savedItems[id] = !savedItems[id]
    onNotify?.(savedItems[id] ? 'Saved to your list.' : 'Removed from saved.')
  }

  function toggleLike(id) {
    likedItems[id] = !likedItems[id]
  }

  function toggleRegister(id) {
    registeredContests[id] = !registeredContests[id]
    onNotify?.(
      registeredContests[id]
        ? 'Registered. We will remind you 15 minutes before.'
        : 'Registration cancelled.',
    )
  }

  function toggleFollow(handle) {
    followedUsers[handle] = !followedUsers[handle]
  }

  function hideItem(id) {
    hiddenItems[id] = true
    onNotify?.('Hidden from your feed.', 'Undo', () => {
      delete hiddenItems[id]
    })
  }

  function undoHide(id) {
    delete hiddenItems[id]
  }

  function toggleJoinCommunity(name) {
    joinedCommunities[name] = !joinedCommunities[name]
  }

  function dismissAnnouncement() {
    announcementVisible.value = false
  }

  // Điều khiển từng bước trong thẻ Onboarding cho người dùng mới.
  function toggleOnboardingLanguage(langId) {
    const idx = onboarding.langs.indexOf(langId)
    if (idx > -1) {
      onboarding.langs.splice(idx, 1)
    } else {
      onboarding.langs.push(langId)
    }
    saveOnboarding()
  }

  function setOnboardingLevel(levelId) {
    onboarding.level = levelId
    saveOnboarding()
  }

  function completeOnboardingStep(stepNum) {
    if (stepNum === 1 && onboarding.langs.length === 0) return
    onboarding[`d${stepNum}`] = true
    if (stepNum < 3) {
      onboarding.step = stepNum + 1
    }
    saveOnboarding()
  }

  function editOnboardingStep(stepNum) {
    onboarding.step = stepNum
    saveOnboarding()
  }

  function finishOnboardingLater() {
    onboarding.finished = true
    saveOnboarding()
  }

  function resumeOnboarding() {
    onboarding.finished = false
    onboarding.step = !onboarding.d1 ? 1 : !onboarding.d2 ? 2 : 3
    saveOnboarding()
  }

  // Tính bộ đếm ngược [ngày, giờ, phút, giây] cho thẻ cuộc thi.
  function getCountdownParts(startsMs) {
    const totalSeconds = Math.max(0, Math.floor((startsMs - nowMs.value) / 1000))
    const days = Math.floor(totalSeconds / 86400)
    const hours = Math.floor((totalSeconds % 86400) / 3600)
    const minutes = Math.floor((totalSeconds % 3600) / 60)
    const seconds = totalSeconds % 60
    return [
      { value: String(days).padStart(2, '0'), label: 'days' },
      { value: String(hours).padStart(2, '0'), label: 'hrs' },
      { value: String(minutes).padStart(2, '0'), label: 'min' },
      { value: String(seconds).padStart(2, '0'), label: 'sec' },
    ]
  }

  return {
    mode,
    filter,
    shown,
    isLoadingMore,
    nowMs,
    announcementVisible,
    onboarding,
    whyOpen,
    hiddenItems,
    likedItems,
    savedItems,
    registeredContests,
    followedUsers,
    joinedCommunities,
    suggestedCommunities: SAMPLE_SUGGESTED_COMMUNITIES,
    isOnboardingActive,
    completedStepsCount,
    showSetupBar,
    selectedLanguageLabels,
    selectedLevelLabel,
    joinedCommunityNames,
    filteredItems,
    visibleItems,
    hasMoreItems,
    startClock,
    stopClock,
    setMode,
    setFilter,
    loadMore,
    toggleWhy,
    toggleSave,
    toggleLike,
    toggleRegister,
    toggleFollow,
    hideItem,
    undoHide,
    toggleJoinCommunity,
    dismissAnnouncement,
    toggleOnboardingLanguage,
    setOnboardingLevel,
    completeOnboardingStep,
    editOnboardingStep,
    finishOnboardingLater,
    resumeOnboarding,
    getCountdownParts,
  }
}
