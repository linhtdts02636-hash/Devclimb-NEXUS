import { FEATURE_WEIGHTS, MAX_ENGAGEMENT } from './constants'
import {
  acceptanceTarget,
  clamp01,
  difficultyFit,
  jaccard,
  logNorm,
  overlapRatio,
  timeDecay,
} from './normalizers'

function feature(key, label, weight, raw, normalized = raw) {
  return {
    key,
    label,
    weight,
    raw,
    normalized: clamp01(normalized),
    weighted: clamp01(normalized) * weight,
  }
}

function buildScore(type, features) {
  return {
    features,
    score: features.reduce((total, entry) => total + entry.weighted, 0),
  }
}

export function scorePost(item, profile, context) {
  const community = context.communityById.get(item.communityId)
  const topic = overlapRatio(profile.topics, item.topics)
  const communitySignal = profile.communityIds.includes(item.communityId)
    ? 1
    : clamp01(0.5 * overlapRatio(profile.topics, community?.topics ?? []))
  const difficulty = difficultyFit(profile.targetDifficulty, item.difficulty)
  const freshness = timeDecay(item.createdAt, context.nowMs)
  const engagement = logNorm(item.likes + item.comments, MAX_ENGAGEMENT)
  const following = profile.following.includes(item.authorId) ? 1 : 0

  return buildScore('post', [
    feature('topic', 'Topic match', 35, topic),
    feature('community', 'Community', 35, communitySignal),
    feature('difficulty', 'Difficulty fit', 25, difficulty),
    feature('freshness', 'Freshness', 20, item.createdAt, freshness),
    feature('engagement', 'Engagement', 20, item.likes + item.comments, engagement),
    feature('following', 'Following', 15, following),
  ])
}

export function scorePuzzle(item, profile, context) {
  const community = context.communityById.get(item.communityId)
  const topic = overlapRatio(profile.topics, item.topics)
  const difficulty = difficultyFit(profile.targetDifficulty, item.difficulty)
  const communityTrend = community
    ? clamp01(0.6 * community.activity + 0.4 * overlapRatio(profile.topics, community.topics))
    : 0
  const targetAcceptance = acceptanceTarget(item.difficulty)
  const acceptance = clamp01(1 - Math.abs(item.acceptance - targetAcceptance))
  const freshness = timeDecay(item.createdAt, context.nowMs)
  const unsolved = profile.solvedPuzzleIds.includes(item.id) ? 0 : 1
  const followUp = item.followUpOf && profile.solvedPuzzleIds.includes(item.followUpOf) ? 1 : 0

  return buildScore('puzzle', [
    feature('topic', 'Topic match', 30, topic),
    feature('difficulty', 'Difficulty fit', 35, difficulty),
    feature('community', 'Community trend', 45, communityTrend),
    feature('acceptance', 'Acceptance fit', 25, acceptance),
    feature('freshness', 'Freshness', 25, item.createdAt, freshness),
    feature('unsolved', 'Unsolved', 10, unsolved),
    feature('followUp', 'Follow-up', 15, followUp),
  ])
}

export function scoreUser(item, profile, context) {
  const topic = jaccard(profile.topics, item.topics)
  const community = jaccard(profile.communityIds, item.communityIds)
  const skill = clamp01(1 - Math.abs(profile.targetDifficulty - item.skill) / 4)
  const activity = clamp01(item.activity)
  const reciprocity = clamp01(item.reciprocity)

  return buildScore('user', [
    feature('topic', 'Topic overlap', 40, topic),
    feature('community', 'Community overlap', 50, community),
    feature('skill', 'Skill similarity', 35, skill),
    feature('activity', 'Activity', 25, activity),
    feature('reciprocity', 'Reciprocity', 30, reciprocity),
  ])
}

export function scoreCommunity(item, profile, context) {
  const topic = jaccard(profile.topics, item.topics)
  const members = overlapRatio(profile.following, item.memberIds)
  const activity = clamp01(item.activity)
  const growth = clamp01(item.growth)

  return buildScore('community', [
    feature('topic', 'Topic overlap', 40, topic),
    feature('members', 'Member overlap', 35, members),
    feature('activity', 'Activity', 30, activity),
    feature('growth', 'Growth', 35, growth),
  ])
}

export const SCORERS = {
  post: scorePost,
  puzzle: scorePuzzle,
  user: scoreUser,
  community: scoreCommunity,
}

export function getFeatureDefinition(type) {
  return FEATURE_WEIGHTS[type].map(([key, label, weight]) => ({ key, label, weight }))
}
