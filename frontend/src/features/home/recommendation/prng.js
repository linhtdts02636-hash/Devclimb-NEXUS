function hashSeed(seed) {
  const text = String(seed ?? '')
  let hash = 2166136261
  for (let index = 0; index < text.length; index += 1) {
    hash ^= text.charCodeAt(index)
    hash = Math.imul(hash, 16777619)
  }
  return hash >>> 0
}

export function createPrng(seed) {
  let state = hashSeed(seed)
  let draws = 0

  function next() {
    draws += 1
    state = (state + 0x6d2b79f5) >>> 0
    let value = state
    value = Math.imul(value ^ (value >>> 15), value | 1)
    value ^= value + Math.imul(value ^ (value >>> 7), value | 61)
    return ((value ^ (value >>> 14)) >>> 0) / 4294967296
  }

  return {
    next,
    get state() {
      return state >>> 0
    },
    get draws() {
      return draws
    },
  }
}

export function pick(rng, items) {
  if (!items.length) return undefined
  return items[Math.floor(rng.next() * items.length)]
}

export function sample(rng, items, count) {
  const copy = [...items]
  const take = Math.max(0, Math.min(count, copy.length))
  for (let index = 0; index < take; index += 1) {
    const swapIndex = index + Math.floor(rng.next() * (copy.length - index))
    const value = copy[index]
    copy[index] = copy[swapIndex]
    copy[swapIndex] = value
  }
  return copy.slice(0, take)
}

export function randomInt(rng, min, max) {
  return min + Math.floor(rng.next() * (max - min + 1))
}

export function shuffle(rng, items) {
  return sample(rng, items, items.length)
}
