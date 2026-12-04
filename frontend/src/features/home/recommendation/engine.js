import { ASSUMPTIONS, TYPE_CONFIG, TYPE_LABELS, TYPE_ORDER } from './constants'
import { getProfile } from './profiles'
import { createPrng } from './prng'
import { SCORERS } from './scorers'

function createSeenState() {
  return Object.fromEntries(TYPE_ORDER.map((type) => [type, new Set()]))
}

function createPoolState() {
  return Object.fromEntries(TYPE_ORDER.map((type) => [type, { poolIndex: 0, cursor: 0 }]))
}

function candidateExclusion(item, type, profile) {
  if (type === 'user' && profile.following.includes(item.id)) return 'already following'
  if (type === 'community' && profile.communityIds.includes(item.id)) return 'already joined'
  return null
}

function ensurePool(type, state, dataset) {
  const config = TYPE_CONFIG[type]
  const pool = state.pools[type]
  const pools = dataset.pools[type]

  while (pool.poolIndex < pools.length - 1 && pool.cursor + config.serve > pools[pool.poolIndex].length) {
    pool.poolIndex += 1
    pool.cursor = 0
  }

  while (pool.poolIndex < pools.length - 1 && pool.cursor >= pools[pool.poolIndex].length) {
    pool.poolIndex += 1
    pool.cursor = 0
  }

  return { pool, currentPool: pools[pool.poolIndex] ?? [] }
}

function retrieveType(type, context) {
  const { dataset, profile, seen, maps, nowMs, prng } = context
  const config = TYPE_CONFIG[type]
  const { pool, currentPool } = ensurePool(type, context.state, dataset)
  const cursorBefore = pool.cursor
  const excluded = []
  const eligible = []
  let seenSkipped = 0

  currentPool.forEach((item) => {
    if (seen[type].has(item.id)) {
      seenSkipped += 1
      return
    }
    const reason = candidateExclusion(item, type, profile)
    if (reason) {
      excluded.push({
        id: item.id,
        label: item.title ?? item.handle ?? item.name,
        reason,
      })
      return
    }
    eligible.push(item)
  })

  const candidates = eligible.map((item) => {
    const result = SCORERS[type](item, profile, {
      ...maps,
      nowMs,
    })
    return {
      type,
      id: item.id,
      label: item.title ?? item.handle ?? item.name,
      item,
      ...result,
      u: null,
      k: 0,
      rank: null,
      served: false,
    }
  })

  candidates.forEach((candidate) => {
    candidate.u = prng.next()
    candidate.k = candidate.score > 0 ? Math.pow(candidate.u, 1 / candidate.score) : 0
  })

  const sorted = [...candidates].sort((left, right) => right.k - left.k || left.id - right.id)
  const selected = sorted.slice(0, config.serve)
  const allZero = candidates.length > 0 && candidates.every((candidate) => candidate.score <= 0)

  selected.forEach((candidate, index) => {
    candidate.rank = index + 1
    candidate.served = true
    seen[type].add(candidate.id)
  })

  pool.cursor = Math.min(currentPool.length, cursorBefore + selected.length)

  return {
    type,
    label: TYPE_LABELS[type],
    poolIndex: pool.poolIndex,
    poolCount: dataset.pools[type].length,
    poolSize: currentPool.length,
    cursorBefore,
    cursorAfter: pool.cursor,
    candidateCount: candidates.length,
    selected,
    candidates: sorted,
    excluded,
    seenSkipped,
    seenCount: seen[type].size,
    allZero,
  }
}

function emptyGroups() {
  return Object.fromEntries(TYPE_ORDER.map((type) => [type, []]))
}

export function createRecommendationEngine({ seed, profileId, dataset, nowMs = Date.now() }) {
  const profile = getProfile(profileId)
  const prng = createPrng(seed)
  const seen = createSeenState()
  const state = {
    requestNumber: 0,
    pools: createPoolState(),
    seen,
  }
  const maps = {
    communityById: new Map(dataset.communities.map((community) => [community.id, community])),
    userById: new Map(dataset.users.map((user) => [user.id, user])),
  }

  function nextBatch(batchNowMs = nowMs) {
    const prngStateBefore = prng.state
    const prngDrawsBefore = prng.draws
    const types = {}
    let totalSelected = 0

    TYPE_ORDER.forEach((type) => {
      types[type] = retrieveType(type, {
        dataset,
        profile,
        seen,
        state,
        maps,
        nowMs: batchNowMs,
        prng,
      })
      totalSelected += types[type].selected.length
    })

    if (totalSelected === 0) {
      return {
        requestNumber: state.requestNumber,
        exhausted: true,
        groups: emptyGroups(),
        trace: {
          seed: String(seed),
          profileId: profile.id,
          profileName: profile.name,
          requestNumber: state.requestNumber,
          nowMs: batchNowMs,
          prngStateBefore,
          prngStateAfter: prng.state,
          prngDrawsBefore,
          prngDrawsAfter: prng.draws,
          types,
          assumptions: ASSUMPTIONS,
        },
      }
    }

    state.requestNumber += 1

    const groups = Object.fromEntries(
      TYPE_ORDER.map((type) => [
        type,
        types[type].selected.map((candidate) => ({
          item: candidate.item,
          trace: candidate,
        })),
      ]),
    )

    return {
      requestNumber: state.requestNumber,
      exhausted: false,
      groups,
      trace: {
        seed: String(seed),
        profileId: profile.id,
        profileName: profile.name,
        requestNumber: state.requestNumber,
        nowMs: batchNowMs,
        prngStateBefore,
        prngStateAfter: prng.state,
        prngDrawsBefore,
        prngDrawsAfter: prng.draws,
        types,
        assumptions: ASSUMPTIONS,
      },
    }
  }

  return {
    nextBatch,
    profile,
    seed,
    get requestNumber() {
      return state.requestNumber
    },
  }
}
