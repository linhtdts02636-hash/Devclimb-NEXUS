<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { formatFullDate, formatRelativeTime } from '../../../composables/useRelativeTime'

// Bảng ánh xạ trạng thái subm_status_enum sang nhãn hiển thị và nhóm màu ngữ nghĩa.
const STATUS_META = {
  ACCEPTED: { label: 'Accepted', tone: 'ok' },
  WRONG_ANSWER: { label: 'Wrong Answer', tone: 'bad' },
  TIME_LIMIT: { label: 'Time Limit', tone: 'warn' },
  RUNTIME_ERROR: { label: 'Runtime Error', tone: 'bad' },
  COMPILE_ERROR: { label: 'Compile Error', tone: 'bad' },
  PENDING: { label: 'Pending', tone: 'warn' },
}

const props = defineProps({
  submission: {
    type: Object,
    required: true,
  },
})

const codeExpanded = ref(false)
const copied = ref(false)
let copyTimer = null

// Sao chép mã nguồn của bài nộp vào clipboard và hiện trạng thái Copied tạm thời.
async function copyCode() {
  if (!props.submission.code) return
  try {
    await navigator.clipboard.writeText(props.submission.code)
    copied.value = true
    if (copyTimer) window.clearTimeout(copyTimer)
    copyTimer = window.setTimeout(() => {
      copied.value = false
    }, 1500)
  } catch {
    // Bỏ qua nếu trình duyệt chặn quyền clipboard.
  }
}

onBeforeUnmount(() => {
  if (copyTimer) window.clearTimeout(copyTimer)
})

const statusMeta = computed(
  () => STATUS_META[props.submission.status] ?? { label: props.submission.status || 'Unknown', tone: 'warn' },
)

const runtimeLabel = computed(() => {
  const time = Number(props.submission.time)
  return Number.isFinite(time) && time > 0 ? `${Math.round(time)} ms` : '—'
})

const relativeDate = computed(() => formatRelativeTime(props.submission.submittedAt) || '—')
const fullDate = computed(() => formatFullDate(props.submission.submittedAt))
const codeLines = computed(() => (props.submission.code ? props.submission.code.split('\n').length : 0))
const hasCode = computed(() => Boolean(props.submission.code?.trim()))
</script>

<template>
  <article class="submission-card">
    <header class="submission-card__head">
      <span class="submission-status" :class="`submission-status--${statusMeta.tone}`">
        {{ statusMeta.label }}
      </span>
      <time
        class="submission-date"
        :datetime="submission.submittedAt"
        :title="fullDate"
      >
        {{ relativeDate }}
      </time>
    </header>

    <dl class="submission-meta">
      <div class="submission-meta__item">
        <dt>Runtime</dt>
        <dd>{{ runtimeLabel }}</dd>
      </div>
      <div class="submission-meta__item">
        <dt>Submitted</dt>
        <dd>{{ fullDate || '—' }}</dd>
      </div>
    </dl>

    <div v-if="hasCode" class="submission-code-wrap">
      <button
        type="button"
        class="submission-code-toggle"
        :aria-expanded="codeExpanded"
        @click="codeExpanded = !codeExpanded"
      >
        <span>{{ codeExpanded ? 'Hide code' : 'View code' }}</span>
        <span class="submission-code-lines">{{ codeLines }} lines</span>
      </button>

      <div v-if="codeExpanded" class="submission-code-panel">
        <button
          type="button"
          class="submission-copy-btn"
          :aria-label="copied ? 'Code copied' : 'Copy code'"
          @click="copyCode"
        >
          <svg v-if="copied" class="ic ok" viewBox="0 0 24 24" aria-hidden="true">
            <polyline points="20 6 9 17 4 12" />
          </svg>
          <svg v-else class="ic" viewBox="0 0 24 24" aria-hidden="true">
            <rect width="14" height="14" x="8" y="8" rx="2" />
            <path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2" />
          </svg>
        </button>
        <pre class="submission-code"><code>{{ submission.code }}</code></pre>
      </div>
    </div>
    <p v-else class="submission-empty-code">No source code recorded.</p>
  </article>
</template>

<style scoped>
.submission-card {
  display: grid;
  min-width: 0;
  gap: var(--s-3);
  padding: var(--s-3) var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.submission-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
}

.submission-status {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 999px;
  font: 500 11px var(--f-head);
  letter-spacing: 0.02em;
}

.submission-status--ok {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 12%, transparent);
}

.submission-status--bad {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 12%, transparent);
}

.submission-status--warn {
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 12%, transparent);
}

.submission-date {
  color: var(--tx2);
  font: 400 11px var(--f-head);
  font-variant-numeric: tabular-nums;
}

.submission-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2) var(--s-5);
  margin: 0;
  padding-top: var(--s-2);
  border-top: 1px solid var(--line);
}

.submission-meta__item {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.submission-meta__item dt {
  color: var(--tx2);
  font: 400 10px var(--f-head);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.submission-meta__item dd {
  margin: 0;
  color: var(--tx);
  font: 500 12px var(--f-head);
  font-variant-numeric: tabular-nums;
  white-space: normal;
}

.submission-code-wrap {
  display: grid;
  min-width: 0;
  gap: var(--s-2);
}

.submission-code-toggle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 6px 10px;
  color: var(--tx2);
  background: var(--s2);
  border: 1px solid var(--line);
  border-radius: var(--r-sm);
  font: 500 11px var(--f-head);
  cursor: pointer;
  transition: color 0.15s var(--ease), background 0.15s var(--ease);
}

.submission-code-toggle:hover {
  color: var(--tx);
  background: var(--s3);
}

.submission-code-lines {
  color: var(--tx2);
  font-weight: 400;
}

.submission-code-panel {
  position: relative;
  min-width: 0;
  max-width: 100%;
}

.submission-copy-btn {
  position: absolute;
  top: 8px;
  right: 8px;
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  color: var(--editor-tx);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 6px;
  cursor: pointer;
  transition: background 0.15s var(--ease), border-color 0.15s var(--ease);
}

.submission-copy-btn:hover {
  background: var(--s3);
}

.submission-copy-btn .ic {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.submission-copy-btn .ic.ok {
  color: var(--ok);
}

.submission-code {
  margin: 0;
  max-width: 100%;
  padding: var(--s-3);
  padding-right: 44px;
  overflow-x: auto;
  color: var(--editor-tx);
  background: var(--editor-bg);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  font: 400 12px/1.55 var(--f-mono);
  tab-size: 4;
}

.submission-empty-code {
  margin: 0;
  color: var(--tx2);
  font: 400 12px var(--f-mono);
}
</style>
