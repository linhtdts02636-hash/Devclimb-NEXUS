<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { PIXEL_ICON_BITS } from './pixelIcons'

const DESKTOP_CELL_SIZE = 128
const MOBILE_CELL_SIZE = 76
const MOBILE_BREAKPOINT = 640
const ICON_CHANGE_INTERVAL = 3600
const FLASH_INTERVAL = 1800
const FLASH_DURATION = 1400
// Vị trí icon đặt theo góc quanh tâm trên một vành elip, để chúng bao quanh nội dung thay vì rải đều.
const DESKTOP_ICON_ANGLES = [200, 332, 24, 156, 262, 84]
const MOBILE_ICON_ANGLES = [250, 300, 60, 120]
const RING_RADIUS = 0.74
const RING_INNER_LIMIT = 0.55
// Khoảng đệm quanh khối nội dung mà icon không được đặt vào, tính bằng px.
const AVOID_MARGIN = 28
const MAX_SEARCH_DISTANCE = 3

const props = defineProps({
  // Phần tử chứa nội dung; icon sẽ tránh hộp bao của các con trực tiếp của nó.
  avoid: { type: Object, default: null },
})

const root = ref(null)
const columns = ref(0)
const rows = ref(0)
const cellSize = ref(DESKTOP_CELL_SIZE)
const isMobile = ref(false)
const step = ref(0)
const flashedIndex = ref(-1)
const blockedCells = ref(new Set())

let resizeObserver = null
let iconTimer = null
let flashTimer = null
let flashResetTimer = null

function cellDistanceFromCenter(row, column) {
  const horizontal = (column - (columns.value - 1) / 2) / (columns.value / 2)
  const vertical = (row - (rows.value - 1) / 2) / (rows.value / 2)
  return Math.hypot(horizontal, vertical)
}

// Chỉ những ô nằm trên vành (không quá sát tâm) mới được dùng, vùng giữa luôn để trống cho chữ.
const ringCellIndexes = computed(() => {
  const indexes = []
  for (let row = 0; row < rows.value; row += 1) {
    for (let column = 0; column < columns.value; column += 1) {
      if (cellDistanceFromCenter(row, column) >= RING_INNER_LIMIT) indexes.push(row * columns.value + column)
    }
  }
  return indexes
})

// Hàng đầu và hàng cuối là chỗ của thanh logo và link Admin sign in nên không đặt icon vào đó.
function isUsableCell(row, column, taken) {
  if (row < 1 || row > rows.value - 2 || column < 0 || column >= columns.value) return false
  const index = row * columns.value + column
  return !taken.has(index) && !blockedCells.value.has(index)
}

// Tìm ô hợp lệ gần ô mục tiêu nhất; không có ô nào trong tầm thì bỏ icon đó thay vì ép đặt sát chữ.
function nearestUsableCell(targetRow, targetColumn, taken) {
  let best = null
  let bestDistance = Infinity
  for (let row = targetRow - MAX_SEARCH_DISTANCE; row <= targetRow + MAX_SEARCH_DISTANCE; row += 1) {
    for (let column = targetColumn - MAX_SEARCH_DISTANCE; column <= targetColumn + MAX_SEARCH_DISTANCE; column += 1) {
      if (!isUsableCell(row, column, taken)) continue
      if (cellDistanceFromCenter(row, column) < RING_INNER_LIMIT) continue
      const distance = Math.hypot(row - targetRow, column - targetColumn)
      if (distance < bestDistance) {
        best = row * columns.value + column
        bestDistance = distance
      }
    }
  }
  return best
}

const iconCells = computed(() => {
  const angles = isMobile.value ? MOBILE_ICON_ANGLES : DESKTOP_ICON_ANGLES
  const centerColumn = (columns.value - 1) / 2
  const centerRow = (rows.value - 1) / 2
  const taken = new Set()
  const placements = new Map()
  angles.forEach((degrees, iconIndex) => {
    const radians = (degrees * Math.PI) / 180
    const targetColumn = Math.round(centerColumn + Math.cos(radians) * RING_RADIUS * (columns.value / 2))
    const targetRow = Math.round(centerRow + Math.sin(radians) * RING_RADIUS * (rows.value / 2))
    const index = nearestUsableCell(targetRow, targetColumn, taken)
    if (index === null) return
    taken.add(index)
    placements.set(index, iconIndex)
  })
  return placements
})

const cells = computed(() => Array.from({ length: columns.value * rows.value }, (_, index) => index))

function bitsOf(iconIndex) {
  return PIXEL_ICON_BITS[(iconIndex * 2 + step.value) % PIXEL_ICON_BITS.length]
}

// Hộp bao của các con trực tiếp (nhãn, tiêu đề, đoạn mô tả, thẻ trạng thái) chứ không phải cả khung rộng 720px,
// để icon vẫn được đặt sát hai bên tiêu đề ở màn hình rộng mà không chạm chữ.
function contentBounds() {
  const children = Array.from(props.avoid?.children ?? [])
  const rects = children.map((child) => child.getBoundingClientRect()).filter((rect) => rect.width && rect.height)
  if (!rects.length) return null
  return {
    left: Math.min(...rects.map((rect) => rect.left)) - AVOID_MARGIN,
    right: Math.max(...rects.map((rect) => rect.right)) + AVOID_MARGIN,
    top: Math.min(...rects.map((rect) => rect.top)) - AVOID_MARGIN,
    bottom: Math.max(...rects.map((rect) => rect.bottom)) + AVOID_MARGIN,
  }
}

function measureBlockedCells() {
  const bounds = contentBounds()
  const blocked = new Set()
  if (bounds && cellSize.value) {
    // Lưới căn giữa theo chiều dọc và dư ra ở trên/dưới, nên gốc của hàng đầu tiên tính theo chiều cao thật.
    const rootRect = root.value.getBoundingClientRect()
    const origin = { left: rootRect.left, top: rootRect.top + (rootRect.height - rows.value * cellSize.value) / 2 }
    for (let row = 0; row < rows.value; row += 1) {
      for (let column = 0; column < columns.value; column += 1) {
        const left = origin.left + column * cellSize.value
        const top = origin.top + row * cellSize.value
        const overlaps =
          left < bounds.right &&
          left + cellSize.value > bounds.left &&
          top < bounds.bottom &&
          top + cellSize.value > bounds.top
        if (overlaps) blocked.add(row * columns.value + column)
      }
    }
  }
  blockedCells.value = blocked
}

function measure() {
  const { clientWidth, clientHeight } = root.value
  if (!clientWidth || !clientHeight) return
  isMobile.value = clientWidth < MOBILE_BREAKPOINT
  const targetSize = isMobile.value ? MOBILE_CELL_SIZE : DESKTOP_CELL_SIZE
  columns.value = Math.max(4, Math.round(clientWidth / targetSize))
  cellSize.value = clientWidth / columns.value
  rows.value = Math.max(3, Math.ceil(clientHeight / cellSize.value))
  measureBlockedCells()
}

function flashRandomRingCell() {
  const candidates = ringCellIndexes.value.filter((index) => !iconCells.value.has(index))
  if (!candidates.length || document.hidden) return
  flashedIndex.value = candidates[Math.floor(Math.random() * candidates.length)]
  window.clearTimeout(flashResetTimer)
  flashResetTimer = window.setTimeout(() => {
    flashedIndex.value = -1
  }, FLASH_DURATION)
}

onMounted(() => {
  measure()
  resizeObserver = new ResizeObserver(measure)
  resizeObserver.observe(root.value)
  if (props.avoid) resizeObserver.observe(props.avoid)
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  iconTimer = window.setInterval(() => {
    if (!document.hidden) step.value += 1
  }, ICON_CHANGE_INTERVAL)
  flashTimer = window.setInterval(flashRandomRingCell, FLASH_INTERVAL)
})

// Phần tử nội dung được truyền vào sau khi trang gắn xong, nên phải đo lại và theo dõi kích thước của nó.
watch(
  () => props.avoid,
  (element) => {
    if (!element || !resizeObserver) return
    resizeObserver.observe(element)
    measure()
  },
)

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  window.clearInterval(iconTimer)
  window.clearInterval(flashTimer)
  window.clearTimeout(flashResetTimer)
})
</script>

<template>
  <div ref="root" class="backdrop" aria-hidden="true">
    <div
      class="cells"
      :style="{
        gridTemplateColumns: `repeat(${columns}, 1fr)`,
        gridTemplateRows: `repeat(${rows}, ${cellSize}px)`,
      }"
    >
      <div
        v-for="index in cells"
        :key="index"
        class="cell"
        :class="{ 'has-icon': iconCells.has(index), flashed: flashedIndex === index }"
      >
        <div v-if="iconCells.has(index)" class="pixels">
          <i
            v-for="(bit, position) in bitsOf(iconCells.get(index))"
            :key="position"
            :class="{ on: bit === '1' }"
            :style="{ transitionDelay: `${iconCells.get(index) * 180 + position * 6}ms` }"
          ></i>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.backdrop {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
  /* Vành sáng: ô mờ dần về tâm (chừa chỗ cho chữ) và mờ dần ra mép trang nên lưới không phủ kín màn hình. */
  mask-image: radial-gradient(ellipse 58% 56% at 50% 50%, transparent 20%, #000 52%, #000 64%, transparent 100%);
}

.cells {
  position: absolute;
  inset: 0;
  display: grid;
  align-content: center;
}

.cell {
  position: relative;
  border-right: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
  transition: background-color 0.7s var(--ease);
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
  opacity: 0.6;
}

.cell.flashed {
  background: color-mix(in srgb, var(--ac) 5%, transparent);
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
  opacity: 0.9;
  transform: none;
}

@media (prefers-reduced-motion: reduce) {
  .cell,
  .pixels i {
    transition: none;
  }
}
</style>
