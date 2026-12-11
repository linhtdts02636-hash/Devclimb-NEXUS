<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

// Mỗi icon là lưới 5x5, '1' là ô sáng.
const ICON_BITS = [
  '0010001000100010101000100',
  '0000000001000101010001000',
  '0010001100011101111101110',
  '1111111111011100010001110',
  '0111001110001001111110001',
  '1111000000111000000011111',
  '1010100000101010000010101',
]
const TARGET_CELL_SIZE = 104
const MINIMUM_ROWS = 3
const MINIMUM_WIDTH_FOR_ICONS = 1100
const ICON_CHANGE_INTERVAL = 3600

const root = ref(null)
const copy = ref(null)
const columns = ref(0)
const rows = ref(MINIMUM_ROWS)
const cellSize = ref(TARGET_CELL_SIZE)
const showIcons = ref(false)
const step = ref(0)

let resizeObserver = null
let intervalId = null

// Icon nằm ở hai bên khối chữ (cột ngoài cùng), đối xứng nhưng lệch hàng để không thành hàng đều.
const iconCells = computed(() => {
  if (!showIcons.value) return new Map()
  const lastColumn = columns.value - 1
  const lastRow = rows.value - 1
  return new Map(
    [
      [0, 1],
      [lastRow, 0],
      [1, lastColumn - 1],
      [lastRow, lastColumn],
    ].map(([row, column], index) => [row * columns.value + column, index]),
  )
})

const cells = computed(() => Array.from({ length: columns.value * rows.value }, (_, index) => index))

function bitsOf(iconIndex) {
  return ICON_BITS[(iconIndex * 2 + step.value) % ICON_BITS.length]
}

// Số cột làm tròn theo bề rộng rail và mỗi ô là hình vuông chia đều nên vạch lưới luôn khớp hai mép rail.
function measure() {
  const width = root.value.clientWidth
  if (!width) return
  columns.value = Math.max(3, Math.round(width / TARGET_CELL_SIZE))
  cellSize.value = width / columns.value
  rows.value = Math.max(MINIMUM_ROWS, Math.ceil(copy.value.offsetHeight / cellSize.value))
  // Màn hẹp thì chữ chiếm hết bề ngang, không còn chỗ trống hai bên cho icon.
  showIcons.value = width >= MINIMUM_WIDTH_FOR_ICONS
}

onMounted(() => {
  measure()
  resizeObserver = new ResizeObserver(measure)
  resizeObserver.observe(root.value)
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  if (!reducedMotion) {
    intervalId = window.setInterval(() => {
      if (!document.hidden) step.value += 1
    }, ICON_CHANGE_INTERVAL)
  }
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  window.clearInterval(intervalId)
})
</script>

<template>
  <div ref="root" class="hero" :style="{ minHeight: `${rows * cellSize}px` }">
    <div
      class="cells"
      aria-hidden="true"
      :style="{ gridTemplateColumns: `repeat(${columns}, 1fr)`, gridTemplateRows: `repeat(${rows}, 1fr)` }"
    >
      <div v-for="index in cells" :key="index" class="cell" :class="{ 'has-icon': iconCells.has(index) }">
        <div v-if="iconCells.has(index)" class="pixels">
          <i
            v-for="(bit, position) in bitsOf(iconCells.get(index))"
            :key="position"
            :class="{ on: bit === '1' }"
            :style="{ transitionDelay: `${iconCells.get(index) * 220}ms` }"
          ></i>
        </div>
      </div>
    </div>
    <div ref="copy" class="copy"><slot /></div>
  </div>
</template>

<style scoped>
.hero {
  position: relative;
  display: grid;
  place-items: center;
  overflow: hidden;
  background: radial-gradient(560px 220px at 50% 55%, var(--ac-soft), transparent 72%);
}

.cells {
  position: absolute;
  inset: 0;
  display: grid;
  overflow: hidden;
  pointer-events: none;
}

.cell {
  position: relative;
  border-right: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.cell:not(.has-icon)::after {
  content: '';
  position: absolute;
  top: 50%;
  left: 50%;
  width: 3px;
  height: 3px;
  margin: -1.5px 0 0 -1.5px;
  background: var(--tx3);
  border-radius: 50%;
  opacity: 0.7;
}

.pixels {
  position: absolute;
  inset: 24%;
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12%;
}

.pixels i {
  background: var(--tx3);
  border-radius: 1px;
  opacity: 0;
  transform: scale(0.4);
  transition: opacity 0.35s var(--ease), transform 0.35s var(--ease);
}

.pixels i.on {
  opacity: 0.85;
  transform: none;
}

.copy {
  position: relative;
  z-index: 1;
  display: grid;
  justify-items: center;
  width: min(640px, 100%);
  padding-block: var(--s-5);
  text-align: center;
}

@media (prefers-reduced-motion: reduce) {
  .pixels i {
    transition: none;
  }
}
</style>
