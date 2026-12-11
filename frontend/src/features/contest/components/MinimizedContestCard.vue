<script setup>
import { computed } from 'vue'

const props = defineProps({
  id: { type: [Number, String], required: true },
  title: { type: String, default: 'Weekly Contest' },
  status: { type: String, default: 'UPCOMING' },
  statusTone: { type: String, default: '' },
  countdown: { type: String, default: '' },
  image: { type: String, default: '' },
})

// Ánh xạ trạng thái cuộc thi (OPEN, UPCOMING, CLOSED) sang màu badge chuẩn của DevClimb.
const resolvedStatusTone = computed(() => {
  if (props.statusTone) {
    const tone = props.statusTone.toLowerCase()
    if (['easy', 'medium', 'hard'].includes(tone)) return tone
  }
  const norm = (props.status || '').toUpperCase()
  if (norm === 'OPEN') return 'easy'
  if (norm === 'UPCOMING') return 'medium'
  if (norm === 'CLOSED') return 'hard'
  return 'medium'
})
</script>

<template>
  <!-- Thẻ cuộc thi thu gọn: không có cộng đồng và chân thẻ, bấm vào sẽ điều hướng tới trang cuộc thi. -->
  <RouterLink class="minimized-contest-card" :class="{ 'has-image': Boolean(image) }" :to="`/contest/${id}`">
    <img v-if="image" :src="image" :alt="title" class="card-cover-img" />
    <div v-if="image" class="card-cover-scrim" aria-hidden="true"></div>

    <div class="card-content">
      <div class="card-status-group">
        <span class="badge" :class="resolvedStatusTone">{{ status }}</span>
        <div v-if="countdown" class="timer-chip">
          <svg class="ic timer-ic" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M10 2h4M12 14l3-3" />
            <circle cx="12" cy="14" r="8" />
          </svg>
          <span class="timer-text">{{ countdown }}</span>
        </div>
      </div>

      <h3 class="card-title">{{ title }}</h3>
    </div>
  </RouterLink>
</template>

<style scoped>
.minimized-contest-card {
  position: relative;
  display: block;
  width: 100%;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  overflow: hidden;
  transition: border-color 0.15s var(--ease);
}

.minimized-contest-card:hover {
  border-color: var(--tx2);
}

.card-cover-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.card-cover-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(13, 13, 12, 0.45) 0%, rgba(13, 13, 12, 0.82) 100%);
  pointer-events: none;
}

.card-content {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 6px;
  padding: var(--s-3) var(--s-4);
}

.card-status-group {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.card-title {
  margin: 0;
  font: 500 var(--t-sm) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
  color: var(--tx);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.minimized-contest-card.has-image .card-title {
  color: #ffffff;
  text-shadow: 0 1px 3px rgba(0, 0, 0, 0.65);
}

.badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  padding: 0 7px;
  border: 1px solid transparent;
  border-radius: 999px;
  font: 500 10px / 1 var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  white-space: nowrap;
}

.badge.easy {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 12%, transparent);
  border-color: color-mix(in srgb, var(--ok) 25%, transparent);
}

.badge.medium {
  color: var(--ac);
  background: var(--ac-soft);
  border-color: color-mix(in srgb, var(--ac) 25%, transparent);
}

.badge.hard {
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 12%, transparent);
  border-color: color-mix(in srgb, var(--warn) 25%, transparent);
}

.timer-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 20px;
  padding: 0 7px;
  background: var(--s2);
  border: 1px solid var(--line);
  border-radius: 999px;
  font: 500 11px / 1 var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx2);
  white-space: nowrap;
}

.timer-ic {
  width: 12px;
  height: 12px;
  stroke: currentColor;
  fill: none;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.minimized-contest-card.has-image .timer-chip {
  background: rgba(28, 28, 26, 0.75);
  border-color: rgba(255, 255, 255, 0.16);
  color: #ecebe6;
  backdrop-filter: blur(8px);
}
</style>
