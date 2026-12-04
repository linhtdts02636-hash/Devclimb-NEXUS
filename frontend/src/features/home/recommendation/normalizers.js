import { DAY_MS, DECAY_LAMBDA } from './constants'

export function clamp01(value) {
  if (!Number.isFinite(value)) return 0
  return Math.max(0, Math.min(1, value))
}

export function logNorm(value, maxValue) {
  if (value <= 0) return 0
  if (maxValue <= 0) return 0
  return clamp01(Math.log1p(value) / Math.log1p(maxValue))
}

export function timeDecay(createdAt, nowMs) {
  const ageDays = Math.max(0, (nowMs - createdAt) / DAY_MS)
  return clamp01(Math.exp(-DECAY_LAMBDA * ageDays))
}

export function difficultyFit(targetDifficulty, difficulty) {
  return clamp01(Math.max(0, 1 - 0.5 * Math.abs(targetDifficulty - difficulty)))
}

export function acceptanceTarget(difficulty) {
  return [0.7, 0.65, 0.55, 0.45, 0.4][Math.max(0, Math.min(4, difficulty - 1))]
}

export function overlapRatio(source, candidate) {
  if (!source?.length || !candidate?.length) return 0
  const candidateSet = new Set(candidate)
  const shared = source.filter((value) => candidateSet.has(value)).length
  return clamp01(shared / source.length)
}

export function jaccard(left, right) {
  if (!left?.length || !right?.length) return 0
  const leftSet = new Set(left)
  const rightSet = new Set(right)
  let intersection = 0
  leftSet.forEach((value) => {
    if (rightSet.has(value)) intersection += 1
  })
  const union = new Set([...left, ...right]).size
  return union ? clamp01(intersection / union) : 0
}

export function relativeAgeLabel(createdAt, nowMs = Date.now()) {
  const minutes = Math.max(0, Math.floor((nowMs - createdAt) / 60000))
  if (minutes < 60) return `${Math.max(1, minutes)} min`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} h`
  const days = Math.floor(hours / 24)
  return `${days} d`
}
