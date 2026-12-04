import { computed, ref, shallowRef } from 'vue'
import { DEFAULT_PROFILE_ID, DEFAULT_SESSION_SEED, TYPE_ORDER } from './constants'
import { createDataset } from './dataset'
import { createRecommendationEngine } from './engine'
import { RECOMMENDATION_PROFILES, getProfile } from './profiles'

const dataset = createDataset()

function emptyGroups() {
  return Object.fromEntries(TYPE_ORDER.map((type) => [type, []]))
}

export function useRecommendation({
  initialSeed = DEFAULT_SESSION_SEED,
  initialProfile = DEFAULT_PROFILE_ID,
  nowMs = Date.now(),
} = {}) {
  const seedInput = ref(String(initialSeed))
  const activeSeed = ref(String(initialSeed))
  const profileId = ref(getProfile(initialProfile).id)
  const currentNowMs = ref(nowMs)
  const groups = shallowRef(emptyGroups())
  const trace = shallowRef(null)
  const requestNumber = ref(0)
  const exhausted = ref(false)
  const activeProfile = computed(() => getProfile(profileId.value))

  let engine = null

  function loadNext() {
    if (!engine || exhausted.value) return
    const result = engine.nextBatch(currentNowMs.value)
    if (result.exhausted) {
      exhausted.value = true
      return
    }
    groups.value = result.groups
    trace.value = result.trace
    requestNumber.value = result.requestNumber
  }

  function rebuild() {
    engine = createRecommendationEngine({
      seed: activeSeed.value,
      profileId: profileId.value,
      dataset,
      nowMs: currentNowMs.value,
    })
    groups.value = emptyGroups()
    trace.value = null
    requestNumber.value = 0
    exhausted.value = false
    loadNext()
  }

  function setProfile(nextProfileId) {
    const nextProfile = getProfile(nextProfileId)
    if (nextProfile.id === profileId.value) return
    profileId.value = nextProfile.id
    rebuild()
  }

  function setSeed(nextSeed) {
    const normalized = String(nextSeed ?? '').trim() || DEFAULT_SESSION_SEED
    seedInput.value = normalized
    activeSeed.value = normalized
    rebuild()
  }

  function setNow(nextNowMs) {
    if (Number.isFinite(nextNowMs)) currentNowMs.value = nextNowMs
  }

  function restart() {
    rebuild()
  }

  rebuild()

  return {
    profiles: RECOMMENDATION_PROFILES,
    seedInput,
    activeSeed,
    profileId,
    activeProfile,
    groups,
    trace,
    requestNumber,
    exhausted,
    setProfile,
    setSeed,
    setNow,
    restart,
    nextBatch: loadNext,
  }
}
