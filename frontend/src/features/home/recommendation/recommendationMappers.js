import { difficultySlug } from './dataset'
import { relativeAgeLabel } from './normalizers'

export function toPuzzleFeedItem(entry, nowMs = Date.now()) {
  if (!entry?.item) return null
  const puzzle = entry.item
  return {
    id: `puzzle-${puzzle.id}`,
    puzzleId: puzzle.id,
    type: 'puzzle',
    title: puzzle.title,
    diff: difficultySlug(puzzle.difficulty),
    tags: puzzle.topics,
    acc: `${Math.round(puzzle.acceptance * 100)}%`,
    friends: [],
    fcount: 0,
    rank: entry.trace?.rank ?? null,
    recommendedAt: nowMs,
  }
}

export function toPostFeedItem(entry, nowMs = Date.now()) {
  if (!entry?.item) return null
  const post = entry.item
  return {
    id: `post-${post.id}`,
    type: 'post',
    comm: post.communityName,
    author: post.authorHandle,
    ago: relativeAgeLabel(post.createdAt, nowMs),
    title: post.title,
    body: post.body,
    tags: post.topics,
    likes: post.likes,
    comments: post.comments,
    rank: entry.trace?.rank ?? null,
  }
}

export function toCommunityFeedItem(entry) {
  if (!entry?.item) return null
  const community = entry.item
  return {
    id: `community-${community.id}`,
    name: community.name,
    abbr: community.abbr,
    meta: `${community.memberCount} members · ${community.topics[0] ?? 'general'}`,
    rank: entry.trace?.rank ?? null,
  }
}

export function toPeopleFeedItem(entries) {
  if (!entries?.length) return null
  return {
    id: `people-${entries.map((entry) => entry.item.id).join('-')}`,
    type: 'people',
    people: entries.map((entry) => {
      const user = entry.item
      const points = Math.round(120 + user.skill * 120 + user.activity * 480)
      return {
        initials: user.initials,
        handle: user.handle,
        meta: `${points} pts · ${user.communityIds.length} communities`,
      }
    }),
  }
}
