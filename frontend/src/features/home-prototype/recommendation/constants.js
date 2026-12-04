export const DATASET_SEED = 'devclimb-nexus-recs-2026'
export const DEFAULT_SESSION_SEED = 'devclimb-2026'
export const DEFAULT_PROFILE_ID = 'mixed'

export const TYPE_ORDER = ['post', 'puzzle', 'user', 'community']

export const TYPE_LABELS = {
  post: 'Posts',
  puzzle: 'Puzzles',
  user: 'People',
  community: 'Communities',
}

export const TYPE_CONFIG = {
  post: { poolSize: 50, poolCount: 4, serve: 4 },
  puzzle: { poolSize: 50, poolCount: 2, serve: 4 },
  user: { poolSize: 50, poolCount: 1, serve: 2 },
  community: { poolSize: 50, poolCount: 1, serve: 2 },
}

export const DECAY_LAMBDA = Math.log(2) / 7
export const DAY_MS = 86400000
export const MAX_ENGAGEMENT = 600

export const FEATURE_WEIGHTS = {
  post: [
    ['topic', 'Topic match', 35],
    ['community', 'Community', 35],
    ['difficulty', 'Difficulty fit', 25],
    ['freshness', 'Freshness', 20],
    ['engagement', 'Engagement', 20],
    ['following', 'Following', 15],
  ],
  user: [
    ['topic', 'Topic overlap', 40],
    ['community', 'Community overlap', 50],
    ['skill', 'Skill similarity', 35],
    ['activity', 'Activity', 25],
    ['reciprocity', 'Reciprocity', 30],
  ],
  puzzle: [
    ['topic', 'Topic match', 30],
    ['difficulty', 'Difficulty fit', 35],
    ['community', 'Community trend', 45],
    ['acceptance', 'Acceptance fit', 25],
    ['freshness', 'Freshness', 25],
    ['unsolved', 'Unsolved', 10],
    ['followUp', 'Follow-up', 15],
  ],
  community: [
    ['topic', 'Topic overlap', 40],
    ['members', 'Member overlap', 35],
    ['activity', 'Activity', 30],
    ['growth', 'Growth', 35],
  ],
}

export const ASSUMPTIONS = [
  'Time decay uses a 7-day half-life: lambda = ln(2) / 7.',
  'Acceptance fit targets 70% for difficulty 1, 65% for 2, 55% for 3, 45% for 4 and 40% for 5.',
  'Post engagement is log-normalized against 600 interactions.',
  'Community trend blends 60% community activity with 40% community topic overlap.',
  'Reciprocity is the synthetic follow-back signal stored on each generated user.',
]
