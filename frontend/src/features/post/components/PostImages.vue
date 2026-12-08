<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  // Hỗ trợ cả mảng URL string và mảng object { src, alt }.
  images: {
    type: Array,
    default: () => [],
  },
})

const normalizedImages = computed(() =>
  (props.images || [])
    .map((image) => {
      if (typeof image === 'string') {
        return { src: image, alt: '' }
      }

      return {
        src: image?.src || image?.url || '',
        alt: image?.alt || '',
      }
    })
    .filter((image) => image.src),
)

const visibleImages = computed(() => normalizedImages.value.slice(0, 4))
const hiddenCount = computed(() => Math.max(0, normalizedImages.value.length - 4))

// Xem toàn bộ ảnh: bấm ảnh bất kỳ (kể cả ô +N) mở khung xem, mũi tên hoặc phím trái/phải để chuyển ảnh.
const viewerIndex = ref(null)
const viewerElement = ref(null)
const isViewerOpen = computed(() => viewerIndex.value !== null)
const currentImage = computed(() => normalizedImages.value[viewerIndex.value] ?? null)
// Phần tử đã mở khung xem, để trả focus về khi đóng.
let triggerElement = null

function openViewer(index, event) {
  triggerElement = event?.currentTarget ?? null
  viewerIndex.value = index
}

function closeViewer() {
  viewerIndex.value = null
}

// Danh sách ảnh đổi khi đang xem (sửa bài, tải lại): đóng nếu ảnh đang xem không còn.
watch(
  () => normalizedImages.value.length,
  (count) => {
    if (isViewerOpen.value && viewerIndex.value >= count) closeViewer()
  },
)

function step(delta) {
  const count = normalizedImages.value.length
  if (!count) return
  viewerIndex.value = (viewerIndex.value + delta + count) % count
}

function handleViewerKeydown(event) {
  if (event.key === 'Escape') {
    // Chỉ đóng khung xem, không để Esc lan sang menu khác ở dưới.
    event.stopImmediatePropagation()
    closeViewer()
  }
  else if (event.key === 'ArrowRight') step(1)
  else if (event.key === 'ArrowLeft') step(-1)
}

watch(isViewerOpen, (open) => {
  if (open) {
    // capture: chạy trước các handler Esc khác của trang.
    document.addEventListener('keydown', handleViewerKeydown, true)
    document.body.style.overflow = 'hidden'
    nextTick(() => viewerElement.value?.focus())
  } else {
    document.removeEventListener('keydown', handleViewerKeydown, true)
    document.body.style.overflow = ''
    triggerElement?.focus?.()
    triggerElement = null
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('keydown', handleViewerKeydown, true)
  if (isViewerOpen.value) document.body.style.overflow = ''
})

const layoutClass = computed(() => {
  const count = normalizedImages.value.length

  if (count === 1) {
    return 'post-images--single'
  }

  if (count === 2) {
    return 'post-images--two'
  }

  if (count === 3) {
    return 'post-images--three'
  }

  return 'post-images--many'
})
</script>

<template>
  <div
    v-if="normalizedImages.length"
    class="post-images"
    :class="layoutClass"
    role="group"
    aria-label="Post images"
  >
    <template v-if="normalizedImages.length === 1">
      <button type="button" class="post-images__open post-images__open--single" aria-label="View image" @click="openViewer(0, $event)">
        <img
          class="post-images__single"
          :src="visibleImages[0].src"
          :alt="visibleImages[0].alt"
          loading="lazy"
          decoding="async"
        />
      </button>
    </template>

    <template v-else>
      <button
        v-for="(image, index) in visibleImages"
        :key="`${image.src}-${index}`"
        type="button"
        class="post-images__cell"
        :class="{ 'post-images__cell--more': index === 3 && hiddenCount > 0 }"
        :aria-label="index === 3 && hiddenCount > 0 ? `View all ${normalizedImages.length} images` : (image.alt || `View image ${index + 1}`)"
        @click="openViewer(index, $event)"
      >
        <img
          class="post-images__image"
          :src="image.src"
          :alt="image.alt"
          loading="lazy"
          decoding="async"
        />
        <span
          v-if="index === 3 && hiddenCount > 0"
          class="post-images__more"
          :aria-label="`${hiddenCount} more images`"
        >
          +{{ hiddenCount }}
        </span>
      </button>
    </template>

    <Teleport to="body">
      <div
        v-if="isViewerOpen"
        ref="viewerElement"
        class="viewer"
        role="dialog"
        aria-modal="true"
        aria-label="Image viewer"
        tabindex="-1"
        @click.self="closeViewer"
      >
        <button type="button" class="viewer__close" aria-label="Close" @click="closeViewer">×</button>
        <button v-if="normalizedImages.length > 1" type="button" class="viewer__nav viewer__nav--prev" aria-label="Previous image" @click="step(-1)">‹</button>
        <img v-if="currentImage" class="viewer__image" :src="currentImage.src" :alt="currentImage.alt" />
        <button v-if="normalizedImages.length > 1" type="button" class="viewer__nav viewer__nav--next" aria-label="Next image" @click="step(1)">›</button>
        <span class="viewer__count">{{ viewerIndex + 1 }} / {{ normalizedImages.length }}</span>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.post-images {
  margin-top: 14px;
  max-width: 100%;
  min-width: 0;
}

.post-images--single {
  display: flex;
  justify-content: center;
  overflow: hidden;
  border-radius: var(--r-sm);
  background: var(--s2);
}

.post-images__open {
  display: block;
  padding: 0;
  border: 0;
  background: none;
  cursor: zoom-in;
}

.post-images__open--single {
  max-width: 100%;
}

.post-images__single {
  display: block;
  width: auto;
  max-width: 100%;
  height: auto;
  max-height: 560px;
  object-fit: contain;
}

.post-images--two,
.post-images--three,
.post-images--many {
  display: grid;
  gap: 6px;
  overflow: hidden;
  border-radius: var(--r-sm);
}

.post-images--two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.post-images--three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.post-images--many {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.post-images__cell {
  position: relative;
  padding: 0;
  border: 0;
  cursor: zoom-in;
  overflow: hidden;
  min-width: 0;
  aspect-ratio: 1 / 1;
  background: var(--s2);
}

.post-images__image {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.post-images__cell--more .post-images__image {
  filter: brightness(0.32) saturate(0.85);
}

.post-images__more {
  position: absolute;
  inset: 0;
  display: grid;
  background: rgb(0 0 0 / 0.7);
  color: #ffffff;
  font-family: var(--mono);
  font-size: 26px;
  font-weight: 600;
  text-shadow: 0 1px 8px rgb(0 0 0 / 0.7);
  place-items: center;
}

.viewer {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: grid;
  place-items: center;
  background: rgb(0 0 0 / 0.88);
  outline: none;
}

.viewer__image {
  max-width: min(92vw, 1200px);
  max-height: 88vh;
  object-fit: contain;
}

.viewer__close,
.viewer__nav {
  position: absolute;
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border: 1px solid var(--line2);
  border-radius: 50%;
  background: var(--s1);
  color: var(--tx);
  font-size: 26px;
  line-height: 1;
  cursor: pointer;
}

.viewer__close:hover,
.viewer__nav:hover {
  border-color: var(--ac);
}

.viewer__close {
  top: var(--s-4);
  right: var(--s-4);
}

.viewer__nav {
  top: 50%;
  transform: translateY(-50%);
}

.viewer__nav--prev {
  left: var(--s-4);
}

.viewer__nav--next {
  right: var(--s-4);
}

.viewer__count {
  position: absolute;
  bottom: var(--s-4);
  left: 50%;
  transform: translateX(-50%);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

/* Trên màn hình hẹp, 3 ảnh chuyển thành 2 cột để không bị quá nhỏ. */
@media (max-width: 480px) {
  .post-images--three {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .post-images--three .post-images__cell:last-child {
    grid-column: span 2;
    aspect-ratio: 2 / 1;
  }

  .post-images__single {
    max-height: 420px;
  }
}
</style>
