import { toContestCard } from '../contest/contestMapper'
import { DIFFICULTY_LABELS } from '../../sample/sampleHomeData'

const PROOF_TONES = ['av-accent', 'av-easy', 'av-warn']

// Dữ liệu feed Home dùng tên ngắn (diff, acc, friends) nên cần chuyển sang props của PuzzleCard.
export function toHomePuzzleCard(item) {
  const friends = item.friends ?? []

  return {
    id: item.puzzleId ?? null,
    title: item.title,
    difficulty: DIFFICULTY_LABELS[item.diff] ?? 'Medium',
    tags: item.tags ?? [],
    acceptance: item.acc ?? '',
    showProof: Boolean(friends.length || item.fcount),
    proofAvatars: friends.map((initials, index) => ({
      initials,
      tone: PROOF_TONES[index % PROOF_TONES.length],
    })),
    proofText: item.fcount ? `${item.fcount} people you follow solved this` : '',
  }
}

// Chuyển "3 h", "1 d", "2 w" trong dữ liệu mẫu thành mốc thời gian cho PostCard.
function relativeLabelToDate(label) {
  const match = /^(\d+)\s*([hdw])$/i.exec(label ?? '')
  if (!match) return new Date()

  const amount = Number(match[1])
  const unit = match[2].toLowerCase()
  const unitMs = unit === 'h' ? 3600000 : unit === 'd' ? 86400000 : 604800000
  return new Date(Date.now() - amount * unitMs)
}

export function toHomePostCard(item) {
  return {
    id: Number(String(item.id).replace(/\D/g, '')) || item.id,
    title: item.title,
    content: item.body,
    createdAt: relativeLabelToDate(item.ago).toISOString(),
    author: { name: item.author },
    // Phase 1/3: gi? t?n community ?? ?i?u h??ng post detail; gi? commentCount n?u backend/mock c? tr?.
    communityName: item.communityName || item.comm || 'community',
    commentCount: Number(item.commentCount ?? item.comments ?? 0),
    reaction: {
      upvotes: item.likes ?? 0,
      downvotes: 0,
      myReaction: null,
    },
  }
}

export function toHomeContestCard(item, now = Date.now()) {
  return toContestCard(
    {
      id: item.contestId ?? item.id,
      title: item.title,
      status: 'UPCOMING',
      startTime: new Date(item.starts).toISOString(),
      puzzleCount: item.puzzlesCount,
      registeredCount: item.reg,
      communityName: item.comm,
    },
    now,
  )
}

export function toHomeCommunityCard(community, isJoined) {
  return {
    name: community.name,
    abbr: community.abbr,
    meta: community.meta,
    isJoined: Boolean(isJoined),
  }
}
