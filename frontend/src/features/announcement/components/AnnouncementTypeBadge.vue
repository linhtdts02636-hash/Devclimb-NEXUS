<script setup>
import { computed } from 'vue'
import { announcementType } from '../announcementTypes'

const props = defineProps({
  type: { type: String, default: '' },
  // Dùng trên nền accent của ribbon: chỉ viền và chữ, không tô nền.
  inverse: { type: Boolean, default: false },
})

const meta = computed(() => announcementType(props.type))
</script>

<template>
  <span class="type-badge" :class="[meta.tone, { 'is-inverse': inverse }]">{{ meta.label }}</span>
</template>

<style scoped>
.type-badge {
  display: inline-flex;
  align-items: center;
  padding: 3px 8px;
  border: 1px solid var(--line2);
  border-radius: 999px;
  background: var(--s2);
  color: var(--tx2);
  font: 500 10px / 1.2 var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  white-space: nowrap;
}

.type-badge.accent {
  border-color: color-mix(in srgb, var(--ac) 32%, transparent);
  background: var(--ac-soft);
  color: var(--ac);
}

.type-badge.warn {
  border-color: color-mix(in srgb, var(--warn) 32%, transparent);
  background: color-mix(in srgb, var(--warn) 12%, transparent);
  color: var(--warn);
}

.type-badge.bad {
  border-color: color-mix(in srgb, var(--bad) 32%, transparent);
  background: color-mix(in srgb, var(--bad) 12%, transparent);
  color: var(--bad);
}

.type-badge.is-inverse {
  border-color: currentColor;
  background: transparent;
  color: inherit;
  opacity: 0.95;
}
</style>
