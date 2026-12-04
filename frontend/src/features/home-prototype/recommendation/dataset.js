import { DATASET_SEED, TYPE_CONFIG } from './constants'
import { createPrng, pick, randomInt, sample } from './prng'

const TOPICS = [
  'arrays',
  'strings',
  'hash map',
  'two pointers',
  'stack',
  'queue',
  'linked list',
  'binary search',
  'sorting',
  'recursion',
  'dynamic programming',
  'greedy',
  'graphs',
  'trees',
  'heap',
  'backtracking',
  'math',
  'bit manipulation',
  'design',
  'sliding window',
]

const FIRST_NAMES = [
  'minh',
  'linh',
  'hung',
  'khoa',
  'an',
  'binh',
  'chi',
  'dung',
  'giang',
  'hoa',
  'khanh',
  'lam',
  'mai',
  'nam',
  'phuc',
  'quan',
  'son',
  'trang',
  'tuan',
  'vy',
]

const LAST_NAMES = [
  'tran',
  'le',
  'nguyen',
  'pham',
  'hoang',
  'vu',
  'do',
  'bui',
  'dang',
  'ngo',
  'vo',
  'dinh',
  'duong',
  'huynh',
  'ly',
  'mai',
  'phan',
  'truong',
  'ton',
  'quach',
]

const COMMUNITY_PREFIXES = [
  'fpt',
  'sd',
  'night',
  'graph',
  'algo',
  'compet',
  'java',
  'python',
  'web',
  'data',
  'cloud',
  'game',
  'security',
  'open',
  'daily',
  'code',
  'leet',
  'dp',
  'tree',
  'system',
]

const COMMUNITY_SUFFIXES = ['club', 'lounge', 'lab', 'circle', 'guild', 'crew', 'hub', 'works', 'den', 'forum']

const POST_TEMPLATES = [
  ['Why my {topic} solution was slower than it looked', 'I measured the hot path before changing it. The bottleneck was not the algorithm, it was rebuilding {topic} state on every iteration.'],
  ['A cleaner way to think about {topic}', 'The invariant matters more than the code. Write it down first, then let the implementation follow the invariant.'],
  ['{topic} notes from this week', 'Three small lessons from solving {topic} problems: name the state, bound the state, and test the smallest failing case.'],
  ['I finally understood {topic}', 'The turning point was drawing the state transitions. Once the diagram was small enough, the code almost wrote itself.'],
  ['Common {topic} mistakes', 'The most expensive mistake is skipping the brute force. Start there, measure it, and only then add the optimization.'],
]

const PUZZLE_TEMPLATES = [
  ['Balanced {topic} window', 'Find the longest valid segment with at most two distinct values.'],
  ['Shortest {topic} path', 'Return the minimum number of steps from the start state to the target state.'],
  ['Count {topic} patterns', 'Count the number of valid patterns modulo 1,000,000,007.'],
  ['Merge {topic} intervals', 'Merge every overlapping interval and return the resulting ranges.'],
  ['Design a {topic} cache', 'Support get and put in constant average time with a fixed capacity.'],
  ['Recover the {topic} order', 'Return any valid order that satisfies all dependency constraints.'],
  ['Minimum {topic} cost', 'Choose a sequence of operations that minimizes total cost.'],
  ['Detect a {topic} cycle', 'Return the first repeated state, or null if the sequence is finite.'],
]

function titleCase(value) {
  return value.replace(/\b\w/g, (letter) => letter.toUpperCase())
}

function communityName(index) {
  const prefix = COMMUNITY_PREFIXES[index % COMMUNITY_PREFIXES.length]
  const suffix = COMMUNITY_SUFFIXES[Math.floor(index / COMMUNITY_PREFIXES.length) % COMMUNITY_SUFFIXES.length]
  return `${prefix}-${suffix}`
}

function communityAbbr(name) {
  return name
    .split('-')
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase()
}

function userInitials(handle) {
  return handle
    .split(/[._-]/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('')
}

function buildPools(items, type) {
  const config = TYPE_CONFIG[type]
  return Array.from({ length: config.poolCount }, (_, index) =>
    items.slice(index * config.poolSize, (index + 1) * config.poolSize),
  )
}

export function difficultySlug(difficulty) {
  if (difficulty <= 2) return 'easy'
  if (difficulty === 3) return 'med'
  return 'hard'
}

export function createDataset({ nowMs = Date.now() } = {}) {
  const rng = createPrng(DATASET_SEED)

  const users = Array.from({ length: 50 }, (_, index) => {
    const first = FIRST_NAMES[index % FIRST_NAMES.length]
    const last = LAST_NAMES[Math.floor(index / FIRST_NAMES.length) % LAST_NAMES.length]
    const handle = `${first}.${last}${String(index + 1).padStart(2, '0')}`
    return {
      id: index + 1,
      handle,
      initials: userInitials(handle),
      topics: sample(rng, TOPICS, randomInt(rng, 2, 4)),
      skill: randomInt(rng, 1, 5),
      activity: rng.next(),
      reciprocity: rng.next(),
      communityIds: [],
      follows: [],
      createdAt: nowMs - randomInt(rng, 30, 900) * 86400000,
    }
  })

  users.forEach((user) => {
    const candidates = users.filter((other) => other.id !== user.id).map((other) => other.id)
    user.follows = sample(rng, candidates, randomInt(rng, 2, 8))
  })

  const communities = Array.from({ length: 50 }, (_, index) => {
    const name = communityName(index)
    const memberIds = sample(
      rng,
      users.map((user) => user.id),
      randomInt(rng, 10, 30),
    )
    return {
      id: index + 1,
      name,
      abbr: communityAbbr(name),
      topics: sample(rng, TOPICS, randomInt(rng, 2, 4)),
      memberIds,
      memberCount: memberIds.length * randomInt(rng, 5, 20),
      activity: rng.next(),
      growth: rng.next(),
      createdAt: nowMs - randomInt(rng, 20, 720) * 86400000,
    }
  })

  users.forEach((user) => {
    const memberships = communities.filter((community) => community.memberIds.includes(user.id))
    if (memberships.length) {
      user.communityIds = memberships.map((community) => community.id)
      return
    }
    const fallback = pick(rng, communities)
    fallback.memberIds.push(user.id)
    user.communityIds = [fallback.id]
  })

  const puzzles = Array.from({ length: 100 }, (_, index) => {
    const community = pick(rng, communities)
    const topics = sample(rng, TOPICS, randomInt(rng, 1, 3))
    const [titleTemplate, body] = PUZZLE_TEMPLATES[index % PUZZLE_TEMPLATES.length]
    const difficulty = randomInt(rng, 1, 5)
    return {
      id: index + 1,
      title: titleTemplate.replace('{topic}', titleCase(topics[0])),
      body,
      topics,
      difficulty,
      acceptance: Number((0.18 + rng.next() * 0.68).toFixed(3)),
      communityId: community.id,
      communityName: community.name,
      solvedByIds: sample(
        rng,
        users.map((user) => user.id),
        randomInt(rng, 0, 18),
      ),
      solvedCount: randomInt(rng, 12, 2400),
      attemptCount: randomInt(rng, 40, 5200),
      followUpOf: index > 10 && rng.next() < 0.24 ? randomInt(rng, 1, index) : null,
      createdAt: nowMs - randomInt(rng, 1, 2400) * 3600000,
    }
  })

  const posts = Array.from({ length: 200 }, (_, index) => {
    const author = pick(rng, users)
    const communityId = author.communityIds.length ? pick(rng, author.communityIds) : pick(rng, communities).id
    const community = communities.find((entry) => entry.id === communityId)
    const topics = sample(rng, community.topics.length ? community.topics : TOPICS, randomInt(rng, 1, 3))
    const [titleTemplate, body] = POST_TEMPLATES[index % POST_TEMPLATES.length]
    return {
      id: index + 1,
      title: titleTemplate.replace('{topic}', topics[0]),
      body: body.replace('{topic}', topics[0]),
      authorId: author.id,
      authorHandle: author.handle,
      communityId,
      communityName: community.name,
      topics,
      difficulty: randomInt(rng, 1, 5),
      likes: randomInt(rng, 3, 220),
      comments: randomInt(rng, 0, 64),
      createdAt: nowMs - randomInt(rng, 1, 1800) * 3600000,
    }
  })

  return {
    users,
    communities,
    puzzles,
    posts,
    pools: {
      post: buildPools(posts, 'post'),
      puzzle: buildPools(puzzles, 'puzzle'),
      user: buildPools(users, 'user'),
      community: buildPools(communities, 'community'),
    },
  }
}
