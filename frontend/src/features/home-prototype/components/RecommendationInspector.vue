<script setup>
import { computed } from 'vue'
import { TYPE_LABELS, TYPE_ORDER } from '../recommendation/constants'

const props = defineProps({
  trace: { type: Object, default: null },
})

const typeTraces = computed(() => {
  if (!props.trace?.types) return []
  return TYPE_ORDER.map((type) => props.trace.types[type]).filter(Boolean)
})

function fixed(value, digits = 2) {
  return Number(value || 0).toFixed(digits)
}

function formatRaw(value) {
  if (value == null) return '-'
  if (typeof value === 'number' && value > 100000000000) {
    return new Date(value).toISOString().slice(0, 10)
  }
  if (typeof value === 'number') return fixed(value, 2)
  return String(value)
}

function selectedIds(typeTrace) {
  return typeTrace.selected.map((candidate) => `#${candidate.id}`).join(', ') || 'none'
}
</script>

<template>
  <section class="glass" aria-label="Recommendation inspection">
    <header class="glass__head">
      <div>
        <p class="glass__eyebrow">clear glass</p>
        <h2>Recommendation inspection</h2>
        <p class="glass__hint">
          Retrieval, exclusions, feature math, weighted sampling and cursors for the current batch.
        </p>
      </div>

      <dl v-if="trace" class="glass__session">
        <div><dt>seed</dt><dd>{{ trace.seed }}</dd></div>
        <div><dt>profile</dt><dd>{{ trace.profileName }}</dd></div>
        <div><dt>request</dt><dd>{{ trace.requestNumber }}</dd></div>
        <div><dt>PRNG draws</dt><dd>{{ trace.prngDrawsBefore }} → {{ trace.prngDrawsAfter }}</dd></div>
        <div><dt>PRNG state</dt><dd>{{ trace.prngStateBefore }} → {{ trace.prngStateAfter }}</dd></div>
      </dl>
    </header>

    <p v-if="!trace" class="glass__empty">No batch has been generated yet.</p>

    <template v-else>
      <p class="glass__formula">
        Score <b>S</b> is the weighted sum of normalized features. Draw <b>u</b> once per candidate in
        ascending ID order, then rank by <b>k = u<sup>1 / S</sup></b> descending, with ID ascending as the
        tie-breaker. The top served count wins.
      </p>

      <details
        v-for="(typeTrace, index) in typeTraces"
        :key="typeTrace.type"
        class="glass__type"
        :open="index === 0"
      >
        <summary>
          <b>{{ TYPE_LABELS[typeTrace.type] }}</b>
          <span>pool {{ typeTrace.poolIndex + 1 }}/{{ typeTrace.poolCount }}</span>
          <span>cursor {{ typeTrace.cursorBefore }} → {{ typeTrace.cursorAfter }}</span>
          <span>{{ typeTrace.candidateCount }} candidates</span>
          <span>{{ typeTrace.seenCount }} seen</span>
          <span class="glass__selected">served {{ selectedIds(typeTrace) }}</span>
        </summary>

        <div class="glass__poolmeta">
          <span>pool size {{ typeTrace.poolSize }}</span>
          <span>{{ typeTrace.seenSkipped }} already served</span>
          <span v-if="typeTrace.allZero" class="glass__warn">all scores zero: stable ID fallback</span>
        </div>

        <div v-if="typeTrace.excluded.length" class="glass__excluded">
          <p>excluded before scoring</p>
          <ul>
            <li v-for="entry in typeTrace.excluded" :key="`${typeTrace.type}-${entry.id}`">
              <b>#{{ entry.id }}</b>
              <span>{{ entry.label }}</span>
              <span class="glass__reason">{{ entry.reason }}</span>
            </li>
          </ul>
        </div>

        <div class="glass__candidates">
          <details
            v-for="candidate in typeTrace.candidates"
            :key="`${typeTrace.type}-${candidate.id}`"
            class="glass__candidate"
            :class="{ 'is-served': candidate.served }"
          >
            <summary>
              <span class="glass__id">#{{ candidate.id }}</span>
              <span class="glass__title">{{ candidate.label }}</span>
              <span>S {{ fixed(candidate.score) }}</span>
              <span>u {{ fixed(candidate.u, 4) }}</span>
              <span>k {{ fixed(candidate.k, 4) }}</span>
              <span v-if="candidate.served" class="glass__rank">rank {{ candidate.rank }}</span>
              <span v-else class="glass__muted">not served</span>
            </summary>

            <div class="glass__features">
              <div class="glass__feature glass__feature--head">
                <span>feature</span>
                <span>raw</span>
                <span>normalized</span>
                <span>weight</span>
                <span>weighted</span>
              </div>
              <div
                v-for="feature in candidate.features"
                :key="feature.key"
                class="glass__feature"
              >
                <span>{{ feature.label }}</span>
                <span>{{ formatRaw(feature.raw) }}</span>
                <span>{{ fixed(feature.normalized, 3) }}</span>
                <span>{{ fixed(feature.weight, 0) }}</span>
                <span>{{ fixed(feature.weighted) }}</span>
              </div>
              <div class="glass__feature glass__feature--total">
                <span>total</span>
                <span />
                <span />
                <span />
                <span>S {{ fixed(candidate.score) }}</span>
              </div>
            </div>
          </details>
        </div>
      </details>

      <details class="glass__notes">
        <summary>Assumptions used for unspecified constants</summary>
        <ul>
          <li v-for="assumption in trace.assumptions" :key="assumption">{{ assumption }}</li>
        </ul>
      </details>
    </template>
  </section>
</template>

<style scoped>
.glass {
  display: grid;
  gap: 10px;
  min-width: 0;
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  font: 400 var(--t-xs) / 1.5 var(--f-mono);
}

.glass__head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-4);
  align-items: flex-start;
  justify-content: space-between;
}

.glass__eyebrow {
  color: var(--ac);
  font-size: 10px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.glass h2 {
  margin: 2px 0;
  font: 600 var(--t-lg) / 1.3 var(--f-head);
}

.glass__hint {
  max-width: 560px;
  color: var(--tx2);
  font-family: var(--f-head);
}

.glass__session {
  display: grid;
  grid-template-columns: repeat(2, minmax(150px, 1fr));
  gap: 3px 12px;
  margin: 0;
  padding: 8px 10px;
  background: var(--s2);
  border-radius: var(--r-sm);
}

.glass__session div {
  display: flex;
  gap: 6px;
  min-width: 0;
}

.glass__session dt {
  color: var(--tx2);
}

.glass__session dd {
  margin: 0;
  overflow: hidden;
  color: var(--tx);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.glass__formula,
.glass__empty {
  padding: 8px 10px;
  color: var(--tx2);
  background: var(--s2);
  border-radius: var(--r-sm);
}

.glass__formula b {
  color: var(--tx);
}

.glass__type {
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--s1);
}

.glass__type > summary {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  align-items: baseline;
  padding: 9px 10px;
  cursor: pointer;
  color: var(--tx2);
}

.glass__type > summary b {
  color: var(--tx);
  font: 600 var(--t-sm) var(--f-head);
}

.glass__selected {
  margin-left: auto;
  color: var(--ac);
}

.glass__poolmeta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding: 0 10px 8px;
  color: var(--tx2);
}

.glass__warn {
  color: var(--warn);
}

.glass__excluded {
  margin: 0 10px 8px;
  padding: 8px 10px;
  background: var(--s2);
  border-radius: var(--r-sm);
}

.glass__excluded p {
  margin-bottom: 4px;
  color: var(--tx2);
}

.glass__excluded ul,
.glass__notes ul {
  display: grid;
  gap: 3px;
  margin: 0;
  padding-left: 16px;
}

.glass__excluded li {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.glass__reason {
  color: var(--warn);
}

.glass__candidates {
  display: grid;
  gap: 4px;
  padding: 0 10px 10px;
}

.glass__candidate {
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--s2);
}

.glass__candidate.is-served {
  border-color: var(--ac);
  background: var(--ac-soft);
}

.glass__candidate > summary {
  display: grid;
  grid-template-columns: 44px minmax(120px, 1fr) 74px 74px 74px 78px;
  gap: 8px;
  align-items: center;
  padding: 6px 8px;
  cursor: pointer;
  color: var(--tx2);
}

.glass__id {
  color: var(--ac);
}

.glass__title {
  overflow: hidden;
  color: var(--tx);
  font-family: var(--f-head);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.glass__rank {
  color: var(--ac);
  font-weight: 600;
}

.glass__muted {
  color: var(--tx2);
}

.glass__features {
  display: grid;
  gap: 2px;
  padding: 0 8px 8px;
}

.glass__feature {
  display: grid;
  grid-template-columns: minmax(110px, 1fr) 90px 80px 54px 70px;
  gap: 8px;
  padding: 2px 6px;
  color: var(--tx2);
}

.glass__feature span:nth-child(n + 3) {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.glass__feature--head {
  color: var(--tx);
  font-size: 10px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  border-bottom: 1px solid var(--line2);
}

.glass__feature--total {
  color: var(--tx);
  border-top: 1px solid var(--line2);
}

.glass__notes {
  padding: 8px 10px;
  color: var(--tx2);
  background: var(--s2);
  border-radius: var(--r-sm);
}

.glass__notes summary {
  cursor: pointer;
  color: var(--tx);
}

.glass__notes ul {
  margin-top: 6px;
}

@media (max-width: 720px) {
  .glass__candidate > summary {
    grid-template-columns: 40px minmax(100px, 1fr) 64px 64px;
  }

  .glass__candidate > summary span:nth-child(n + 5) {
    display: none;
  }

  .glass__feature {
    grid-template-columns: minmax(90px, 1fr) 70px 64px 44px 58px;
  }
}
</style>
