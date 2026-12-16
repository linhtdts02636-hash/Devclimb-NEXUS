<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  itemType: {
    type: String,
    required: true,
  },
  itemId: {
    type: [Number, String],
    required: true,
  },
  // Dữ liệu trace riêng của mục này: { rank, score, u, k, features, seed, candidateCount, weightTotal }.
  traceEntry: {
    type: Object,
    default: null,
  },
  compact: {
    type: Boolean,
    default: false,
  },
  // Cho phép mở sẵn bảng chi tiết và ẩn nút toggle khi đặt panel bên ngoài thẻ (ví dụ dưới carousel).
  defaultExpanded: {
    type: Boolean,
    default: false,
  },
  showToggle: {
    type: Boolean,
    default: true,
  },
})

const expanded = ref(props.defaultExpanded)

const features = computed(() => props.traceEntry?.features ?? [])
const scoreText = computed(() => Number(props.traceEntry?.score ?? 0).toFixed(4))
const uText = computed(() => Number(props.traceEntry?.u ?? 0).toFixed(6))
const kText = computed(() => Number(props.traceEntry?.k ?? 0).toFixed(6))
const inverseScoreText = computed(() => {
  const s = Number(props.traceEntry?.score ?? 0)
  return s > 0 ? (1 / s).toFixed(3) : '∞'
})
</script>

<template>
  <div v-if="traceEntry" class="cg" :class="{ 'is-compact': compact }">
    <button
      v-if="showToggle"
      class="cg__toggle"
      type="button"
      :aria-expanded="expanded"
      @click.stop="expanded = !expanded"
    >
      <span class="cg__badge">Clear glass</span>
      <span class="cg__summary">
        #{{ traceEntry.rank }}<template v-if="traceEntry.candidateCount">/{{ traceEntry.candidateCount }}</template>
        · score {{ scoreText }}
      </span>
      <span class="cg__caret">{{ expanded ? '▾' : '▸' }}</span>
    </button>

    <div v-if="expanded || !showToggle" class="cg__panel" role="region" :aria-label="`Score breakdown for ${itemType} ${itemId}`">
      <div class="cg__head">
        <span>Step 1 · Feature scoring (Σ normalized × weight)</span>
        <span v-if="traceEntry.weightTotal" class="cg__meta">
          total weight = {{ traceEntry.weightTotal }}
        </span>
      </div>

      <ul class="cg__features">
        <li v-for="feat in features" :key="feat.key" class="cg__feat">
          <div class="cg__feat-top">
            <span class="cg__feat-name">
              <b>{{ feat.label }}</b>
              <code v-if="feat.method" class="cg__method">{{ feat.method }}</code>
            </span>
            <span class="cg__feat-contrib">+{{ Number(feat.weighted ?? 0).toFixed(4) }}</span>
          </div>

          <div class="cg__feat-math">
            <span v-if="feat.rawDisplay" class="cg__raw">{{ feat.rawDisplay }}</span>
            <code v-if="feat.formula" class="cg__formula">{{ feat.formula }}</code>
          </div>

          <div class="cg__bar-row">
            <div class="cg__bar-track">
              <div
                class="cg__bar-fill"
                :style="{ width: `${Math.min(100, Math.max(0, Number(feat.normalized ?? 0) * 100))}%` }"
              />
            </div>
            <span class="cg__norm">
              norm {{ Number(feat.normalized ?? 0).toFixed(3) }} × w {{ Number(feat.weight ?? 0).toFixed(3) }}
            </span>
          </div>
        </li>
      </ul>

      <div class="cg__step2">
        <div class="cg__head">
          <span>Step 2 · Weighted random sampling (A-Res)</span>
          <span class="cg__meta">seed {{ traceEntry.seed || 'n/a' }}</span>
        </div>
        <div class="cg__ares">
          <span><code>score</code> = {{ scoreText }}</span>
          <span><code>u</code> ~ SHA-256("{{ traceEntry.seed }}:{{ itemType }}") = {{ uText }}</span>
          <span>
            <code>k = u^(1 / score)</code> = {{ uText }}^({{ inverseScoreText }}) = <b>{{ kText }}</b>
          </span>
          <span class="cg__rank-note">
            Sorted by <code>k</code> DESC → Rank <b>#{{ traceEntry.rank }}</b> of {{ traceEntry.candidateCount }} candidates
          </span>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cg,
.cg * {
  box-sizing: border-box;
}

.cg {
  display: grid;
  gap: 6px;
  width: 100%;
  min-width: 0;
  max-width: 100%;
  text-align: left;
}

.cg.is-compact {
  width: 100%;
}

.cg__toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  width: fit-content;
  max-width: 100%;
  padding: 3px 8px;
  font: 400 11px var(--f-head);
  color: var(--tx2);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.cg.is-compact .cg__toggle {
  flex-wrap: wrap;
  width: 100%;
  justify-content: space-between;
}

.cg__toggle:hover {
  color: var(--tx);
  border-color: var(--ac);
}

.cg__badge {
  color: var(--ac);
  font-weight: 500;
}

.cg__summary {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.cg.is-compact .cg__summary {
  white-space: normal;
  text-align: left;
  word-break: break-word;
}

.cg__caret {
  margin-left: 2px;
}

.cg__panel {
  display: grid;
  gap: 10px;
  width: 100%;
  min-width: 0;
  max-width: 100%;
  overflow: hidden;
  padding: var(--s-3);
  font: 400 11px / 1.45 var(--f-head);
  color: var(--tx);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  overflow-wrap: anywhere;
}

.cg__head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 6px;
  color: var(--tx);
  font-weight: 500;
}

.cg__meta {
  color: var(--tx2);
  font-weight: 400;
}

.cg__features {
  display: grid;
  gap: 8px;
  min-width: 0;
  margin: 0;
  padding: 0;
  list-style: none;
}

.cg__feat {
  display: grid;
  gap: 3px;
  min-width: 0;
  padding-top: 6px;
  border-top: 1px solid var(--line);
}

.cg__feat-top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 4px 8px;
  min-width: 0;
}

.cg__feat-name {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.cg__method {
  padding: 0 5px;
  font-size: 10px;
  color: var(--ac);
  background: var(--ac-soft);
  border-radius: 4px;
}

.cg__feat-contrib {
  color: var(--ok);
  font-weight: 500;
  font-variant-numeric: tabular-nums;
}

.cg__feat-math {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  color: var(--tx2);
}

.cg__formula {
  color: var(--tx);
  word-break: break-word;
}

.cg__bar-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 8px;
  min-width: 0;
}

.cg__bar-track {
  flex: 1 1 48px;
  min-width: 48px;
  height: 4px;
  overflow: hidden;
  background: var(--s3);
  border-radius: 999px;
}

.cg__bar-fill {
  height: 100%;
  background: var(--ac);
  border-radius: 999px;
}

.cg__norm {
  flex: none;
  color: var(--tx2);
  font-size: 10px;
  font-variant-numeric: tabular-nums;
}

.cg__step2 {
  display: grid;
  gap: 6px;
  min-width: 0;
  padding-top: 8px;
  border-top: 1px solid var(--line2);
}

.cg__ares {
  display: grid;
  gap: 3px;
  min-width: 0;
  color: var(--tx2);
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.cg__ares code {
  color: var(--tx);
}

.cg__rank-note {
  color: var(--tx);
}
</style>
