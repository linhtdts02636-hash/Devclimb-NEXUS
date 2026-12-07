import { computed, ref } from 'vue'
import { describeApiError } from '../../config/apiClient'
import { joinCommunity, leaveCommunity } from '../community/communityApi'
import { followUser, unfollowUser } from '../user/userApi'
import { fetchHomeFeed } from './homeApi'

// Lịch tăng dần kích thước batch theo số lần gọi backend (batch 1 -> 25, 2 -> 25, 3 -> 50, từ 4 trở đi -> 100).
const BATCH_SIZE_SCHEDULE = [25, 25, 50, 100]
const CAROUSEL_INTERVAL = 10
const CAROUSEL_MIN_ITEMS = 3
const CAROUSEL_MAX_ITEMS = 6

function resolveBatchSize(batchNumber) {
  const index = Math.min(Math.max(batchNumber - 1, 0), BATCH_SIZE_SCHEDULE.length - 1)
  return BATCH_SIZE_SCHEDULE[index]
}

// Tạo bộ sinh số ngẫu nhiên theo seed (Mulberry32) để trộn puzzle và post ổn định giữa các lần render.
function createSeededRng(seedText) {
  let hash = 2166136261
  const text = String(seedText || 'devclimb')
  for (let i = 0; i < text.length; i += 1) {
    hash ^= text.charCodeAt(i)
    hash = Math.imul(hash, 16777619)
  }
  let state = hash >>> 0
  return () => {
    state = (state + 0x6d2b79f5) >>> 0
    let t = Math.imul(state ^ (state >>> 15), 1 | state)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

// Trộn ngẫu nhiên các bài viết và puzzle mới theo tỷ lệ số lượng còn lại của mỗi loại.
function mixBatchContent(posts, puzzles, seedText) {
  const rng = createSeededRng(seedText)
  const mixed = []
  let postIdx = 0
  let puzzleIdx = 0

  while (postIdx < posts.length || puzzleIdx < puzzles.length) {
    const remPosts = posts.length - postIdx
    const remPuzzles = puzzles.length - puzzleIdx
    const pickPuzzle = remPuzzles > 0 && (remPosts === 0 || rng() < remPuzzles / (remPosts + remPuzzles))
    if (pickPuzzle) {
      const puzzle = puzzles[puzzleIdx++]
      mixed.push({ kind: 'puzzle', key: `puzzle-${puzzle.id}`, item: puzzle })
    } else {
      const entry = posts[postIdx++]
      mixed.push({ kind: 'post', key: `post-${entry.post.id}`, item: entry })
    }
  }
  return mixed
}

// Quản lý danh sách đề xuất từ backend theo bộ đếm batch tăng dần, không giữ cache cắt lát ở frontend.
export function useHomeRecommendation({ debug = false } = {}) {
  const seed = ref(null)
  const batchCounter = ref(0)
  const loading = ref(false)
  const loadingMore = ref(false)
  const error = ref('')
  const exhausted = ref(false)
  const trace = ref(null)
  // Lưu bảng tra cứu trace theo khóa `${type}:${id}` qua các batch để mục cũ không mất dữ liệu debug khi tải thêm.
  const traceMap = ref({})

  // Danh sách các mục đang hiển thị trực tiếp trên UI sau mỗi lần nhận batch từ backend.
  const displayedPosts = ref([])
  const displayedPuzzles = ref([])
  const displayedUsers = ref([])
  const displayedCommunities = ref([])
  // Luồng nội dung đã trộn ngẫu nhiên giữa puzzle và post qua từng batch.
  const feedContentItems = ref([])
  // Luồng hiển thị nối tiếp theo từng batch; các carousel đã render được giữ nguyên để không phình ngược phía trên.
  const feedStream = ref([])

  let contentCount = 0
  let carouselCount = 0
  let pendingUsers = []
  let pendingCommunities = []

  const followedUserIds = ref({})
  const joinedCommunities = ref({})

  // Tập ID đã hiển thị, gửi lên backend để loại trừ ở các lần gọi tiếp theo.
  const seenPostIds = new Set()
  const seenPuzzleIds = new Set()
  const seenUserIds = new Set()
  const seenCommunityIds = new Set()

  // Nối các mục mới vào danh sách hiển thị, bỏ qua mục trùng ID đã có và trả về danh sách vừa thêm.
  function appendUnique(target, incoming, getId, onAdded) {
    const existingIds = new Set(target.value.map(getId))
    const fresh = (incoming ?? []).filter((item) => {
      const id = getId(item)
      return id != null && !existingIds.has(id)
    })
    if (fresh.length) {
      target.value = [...target.value, ...fresh]
      if (onAdded) {
        fresh.forEach(onAdded)
      }
    }
    return fresh
  }

  // Gọi backend lấy batch kế tiếp với kích thước tương ứng bộ đếm và hiển thị thẳng lên UI.
  async function fetchNextBatch() {
    const nextBatch = batchCounter.value + 1
    const batchSize = resolveBatchSize(nextBatch)
    const data = await fetchHomeFeed({
      seed: seed.value,
      seenPostIds: [...seenPostIds],
      seenPuzzleIds: [...seenPuzzleIds],
      seenUserIds: [...seenUserIds],
      seenCommunityIds: [...seenCommunityIds],
      batchSize,
      debug,
    })

    // Chỉ tăng bộ đếm khi request thành công để retry không làm nhảy cóc kích thước batch.
    batchCounter.value = nextBatch
    if (data.seed) {
      seed.value = data.seed
    }
    if (data.trace) {
      trace.value = data.trace
      const nextTraceMap = { ...traceMap.value }
      for (const [typeKey, group] of Object.entries(data.trace.types ?? {})) {
        for (const entry of group?.ranked ?? []) {
          nextTraceMap[`${typeKey}:${entry.id}`] = {
            ...entry,
            seed: data.trace.seed,
            candidateCount: group.candidateCount,
            weightTotal: group.weightTotal,
          }
        }
      }
      traceMap.value = nextTraceMap
    }
    exhausted.value = Boolean(data.exhausted)

    const freshPosts = appendUnique(
      displayedPosts,
      data.posts,
      (entry) => entry.post?.id,
      (entry) => seenPostIds.add(entry.post.id),
    )
    const freshPuzzles = appendUnique(
      displayedPuzzles,
      data.puzzles,
      (puzzle) => puzzle.id,
      (puzzle) => seenPuzzleIds.add(puzzle.id),
    )
    const mixedBatch =
      freshPosts.length || freshPuzzles.length
        ? mixBatchContent(freshPosts, freshPuzzles, `${seed.value || 'home'}:${nextBatch}`)
        : []
    if (mixedBatch.length) {
      feedContentItems.value = [...feedContentItems.value, ...mixedBatch]
    }

    const freshUsers = appendUnique(
      displayedUsers,
      data.users,
      (user) => user.id,
      (user) => seenUserIds.add(user.id),
    )
    const freshCommunities = appendUnique(
      displayedCommunities,
      data.communities,
      (comm) => comm.id,
      (comm) => {
        seenCommunityIds.add(comm.id)
        if (comm.joined) {
          joinedCommunities.value[comm.name] = true
        }
      },
    )

    if (freshUsers.length) {
      pendingUsers = [...pendingUsers, ...freshUsers]
    }
    if (freshCommunities.length) {
      pendingCommunities = [...pendingCommunities, ...freshCommunities]
    }

    // Chèn carousel mới ở các mốc 10 mục thuộc batch vừa tải, và xả nốt hàng đợi khi feed đã cạn.
    const newBlocks = []
    for (const entry of mixedBatch) {
      newBlocks.push(entry)
      contentCount += 1

      if (contentCount % CAROUSEL_INTERVAL === 0) {
        const preferCommunity = carouselCount % 2 === 0
        // Chỉ dựng carousel khi đủ tối thiểu 3 thẻ (tránh trống cột thứ 3), trừ khi feed đã cạn hoàn toàn.
        const hasCommunities =
          pendingCommunities.length >= CAROUSEL_MIN_ITEMS ||
          (exhausted.value && pendingCommunities.length > 0)
        const hasUsers =
          pendingUsers.length >= CAROUSEL_MIN_ITEMS ||
          (exhausted.value && pendingUsers.length > 0)

        if ((preferCommunity && hasCommunities) || (!preferCommunity && !hasUsers && hasCommunities)) {
          const slice = pendingCommunities.splice(0, CAROUSEL_MAX_ITEMS)
          carouselCount += 1
          newBlocks.push({
            kind: 'community-carousel',
            key: `comm-carousel-${carouselCount}`,
            items: slice,
          })
        } else if (hasUsers) {
          const slice = pendingUsers.splice(0, CAROUSEL_MAX_ITEMS)
          carouselCount += 1
          newBlocks.push({
            kind: 'user-carousel',
            key: `user-carousel-${carouselCount}`,
            items: slice,
          })
        }
      }
    }

    if (exhausted.value) {
      while (pendingCommunities.length > 0 || pendingUsers.length > 0) {
        const preferCommunity = carouselCount % 2 === 0
        if ((preferCommunity && pendingCommunities.length > 0) || (!pendingUsers.length && pendingCommunities.length > 0)) {
          const slice = pendingCommunities.splice(0, CAROUSEL_MAX_ITEMS)
          carouselCount += 1
          newBlocks.push({
            kind: 'community-carousel',
            key: `comm-carousel-${carouselCount}`,
            items: slice,
          })
        } else if (pendingUsers.length > 0) {
          const slice = pendingUsers.splice(0, CAROUSEL_MAX_ITEMS)
          carouselCount += 1
          newBlocks.push({
            kind: 'user-carousel',
            key: `user-carousel-${carouselCount}`,
            items: slice,
          })
        }
      }
    }

    if (newBlocks.length) {
      feedStream.value = [...feedStream.value, ...newBlocks]
    }
  }

  // Đặt lại trạng thái và tải batch đầu tiên (batch 1 -> 25 mục); cho phép truyền seed tùy chỉnh khi bật debug.
  async function loadInitial(requestedSeed = undefined) {
    loading.value = true
    error.value = ''
    batchCounter.value = 0
    if (requestedSeed !== undefined) {
      const normalized = typeof requestedSeed === 'string' ? requestedSeed.trim() : ''
      seed.value = normalized || null
    }
    exhausted.value = false
    displayedPosts.value = []
    displayedPuzzles.value = []
    displayedUsers.value = []
    displayedCommunities.value = []
    feedContentItems.value = []
    feedStream.value = []
    contentCount = 0
    carouselCount = 0
    pendingUsers = []
    pendingCommunities = []
    trace.value = null
    traceMap.value = {}
    seenPostIds.clear()
    seenPuzzleIds.clear()
    seenUserIds.clear()
    seenCommunityIds.clear()

    try {
      await fetchNextBatch()
    } catch (err) {
      error.value = describeApiError(err).message
    } finally {
      loading.value = false
    }
  }

  // Gọi trực tiếp backend để tải batch tiếp theo khi người dùng cuộn qua 50% trang.
  async function loadMore() {
    if (loading.value || loadingMore.value || exhausted.value) return
    error.value = ''

    loadingMore.value = true
    try {
      await fetchNextBatch()
    } catch (err) {
      error.value = describeApiError(err).message
    } finally {
      loadingMore.value = false
    }
  }

  // Cập nhật lạc quan trạng thái theo dõi và hoàn tác nếu gọi API thất bại.
  async function toggleFollowUser(user) {
    const currentlyFollowing = Boolean(followedUserIds.value[user.id])
    followedUserIds.value = { ...followedUserIds.value, [user.id]: !currentlyFollowing }
    try {
      if (currentlyFollowing) {
        await unfollowUser(user.id)
      } else {
        await followUser(user.id)
      }
    } catch (err) {
      followedUserIds.value = { ...followedUserIds.value, [user.id]: currentlyFollowing }
      error.value = describeApiError(err).message
    }
  }

  // Cập nhật lạc quan trạng thái tham gia cộng đồng và hoàn tác nếu gọi API thất bại.
  async function toggleJoinCommunity(community) {
    const currentlyJoined = Boolean(joinedCommunities.value[community.name])
    joinedCommunities.value = { ...joinedCommunities.value, [community.name]: !currentlyJoined }
    try {
      if (currentlyJoined) {
        await leaveCommunity(community.name)
      } else {
        await joinCommunity(community.name)
      }
    } catch (err) {
      joinedCommunities.value = { ...joinedCommunities.value, [community.name]: currentlyJoined }
      error.value = describeApiError(err).message
    }
  }

  const hasMore = computed(() => !exhausted.value)
  const isEmpty = computed(
    () =>
      !loading.value &&
      !displayedPosts.value.length &&
      !displayedPuzzles.value.length &&
      !displayedUsers.value.length &&
      !displayedCommunities.value.length,
  )

  function getTraceFor(type, id) {
    return traceMap.value[`${type}:${id}`] ?? null
  }

  return {
    seed,
    batchCounter,
    loading,
    loadingMore,
    error,
    exhausted,
    hasMore,
    isEmpty,
    trace,
    traceMap,
    getTraceFor,
    displayedPosts,
    displayedPuzzles,
    displayedUsers,
    displayedCommunities,
    feedContentItems,
    feedStream,
    followedUserIds,
    joinedCommunities,
    loadInitial,
    loadMore,
    toggleFollowUser,
    toggleJoinCommunity,
  }
}
