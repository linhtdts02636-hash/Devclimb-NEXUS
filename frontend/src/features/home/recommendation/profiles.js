export const RECOMMENDATION_PROFILES = [
  {
    id: 'cold-start',
    name: 'New / cold start',
    short: 'Cold start',
    description: 'No topics, follows, solves or communities. Only safe popularity, freshness and difficulty signals apply.',
    topics: [],
    targetDifficulty: 2,
    communityIds: [],
    following: [],
    solvedPuzzleIds: [],
    activity: 0.12,
  },
  {
    id: 'post-oriented',
    name: 'Post-oriented',
    short: 'Posts',
    description: 'Reads editorials and discussion threads from a small set of active communities.',
    topics: ['arrays', 'strings', 'hash map', 'sorting', 'design', 'dynamic programming'],
    targetDifficulty: 3,
    communityIds: [1, 2, 3, 4],
    following: [1, 2, 3, 4, 5, 6, 7, 8],
    solvedPuzzleIds: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12],
    activity: 0.9,
  },
  {
    id: 'puzzle-oriented',
    name: 'Puzzle-oriented',
    short: 'Puzzles',
    description: 'Solves harder graph, tree and dynamic-programming puzzles and follows the people who post them.',
    topics: ['graphs', 'dynamic programming', 'trees', 'binary search', 'greedy', 'backtracking'],
    targetDifficulty: 4,
    communityIds: [5, 6, 7, 8],
    following: [9, 10, 11, 12, 13, 14],
    solvedPuzzleIds: [
      13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36,
    ],
    activity: 0.82,
  },
  {
    id: 'community-oriented',
    name: 'Community-oriented',
    short: 'Communities',
    description: 'Joins many communities, follows active members and prefers approachable problems.',
    topics: ['arrays', 'strings', 'design', 'math', 'sorting', 'sliding window'],
    targetDifficulty: 2,
    communityIds: [9, 10, 11, 12, 13, 14, 15, 16, 17, 18],
    following: [15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25],
    solvedPuzzleIds: [
      37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56,
    ],
    activity: 0.7,
  },
  {
    id: 'mixed',
    name: 'Mixed',
    short: 'Mixed',
    description: 'A balanced profile: some solves, a few communities, follows a handful of people.',
    topics: ['arrays', 'hash map', 'graphs', 'dynamic programming', 'sorting', 'design'],
    targetDifficulty: 3,
    communityIds: [1, 5, 9, 13],
    following: [1, 5, 9, 13, 17, 21],
    solvedPuzzleIds: [
      1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25,
    ],
    activity: 0.65,
  },
]

export function getProfile(profileId) {
  return RECOMMENDATION_PROFILES.find((profile) => profile.id === profileId) ?? RECOMMENDATION_PROFILES[0]
}
