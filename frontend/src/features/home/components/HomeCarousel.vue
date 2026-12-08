<script setup>
import { nextTick, onBeforeUnmount, onMounted, onUpdated, ref } from 'vue'

defineProps({
  ariaLabel: { type: String, default: 'Carousel' },
})

const track = ref(null)
const hasOverflow = ref(false)
let resizeObserver = null

function updateOverflow() {
  const el = track.value
  hasOverflow.value = el ? el.scrollWidth > el.clientWidth + 4 : false
}

function scrollByCard(direction) {
  const el = track.value
  if (!el) return

  const first = el.firstElementChild
  const gap = Number.parseFloat(getComputedStyle(el).columnGap) || 0
  const distance = (first?.getBoundingClientRect().width ?? el.clientWidth) + gap
  el.scrollBy({ left: direction * distance, behavior: 'smooth' })
}

onMounted(async () => {
  await nextTick()
  updateOverflow()
  window.addEventListener('resize', updateOverflow)
  if (typeof ResizeObserver !== 'undefined' && track.value) {
    resizeObserver = new ResizeObserver(updateOverflow)
    resizeObserver.observe(track.value)
  }
})

onUpdated(() => {
  updateOverflow()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', updateOverflow)
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
})
</script>

<template>
  <div class="carousel">
    <button
      v-if="hasOverflow"
      class="carousel-arrow prev"
      type="button"
      aria-label="Scroll left"
      @click="scrollByCard(-1)"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
    </button>

    <div ref="track" class="carousel-track" role="region" :aria-label="ariaLabel">
      <slot />
    </div>

    <button
      v-if="hasOverflow"
      class="carousel-arrow next"
      type="button"
      aria-label="Scroll right"
      @click="scrollByCard(1)"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6" /></svg>
    </button>
  </div>
</template>

<style scoped>
.carousel {
  position: relative;
  min-width: 0;
  max-width: 100%;
}

.carousel-track {
  display: flex;
  gap: var(--s-4);
  min-width: 0;
  max-width: 100%;
  overflow-x: auto;
  scroll-snap-type: x mandatory;
  padding-bottom: 2px;
  scrollbar-width: none;
}

.carousel-track::-webkit-scrollbar {
  display: none;
}

.carousel-track > :deep(*) {
  flex: 0 0 auto;
  scroll-snap-align: start;
}

.carousel-track :deep(.community-card) {
  width: 280px;
}

.carousel-arrow {
  position: absolute;
  top: 50%;
  z-index: 2;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 50%;
  transform: translateY(-50%);
  transition: background 0.15s var(--ease), color 0.15s var(--ease);
}

.carousel-arrow:hover {
  color: var(--tx);
  background: var(--s3);
}

.carousel-arrow.prev {
  left: 4px;
}

.carousel-arrow.next {
  right: 4px;
}

.carousel-arrow svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>
