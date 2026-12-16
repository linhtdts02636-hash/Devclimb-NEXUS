<script setup>
import { nextTick, ref, watch } from 'vue'

// Một giao diện gợi ý duy nhất cho ô tìm kiếm toàn cục, ô tìm kiếm puzzle và hộp trợ giúp cú pháp.
// Cha giữ logic (phân tích cú pháp, phím mũi tên); component này chỉ vẽ và báo sự kiện.
const props = defineProps({
  // [{ title, emptyText, items: [{ index, icon, before, match, after, suffix, meta }] }]
  sections: { type: Array, required: true },
  activeIndex: { type: Number, default: -1 },
  // Bảng tên icon -> nội dung SVG tĩnh do cha cung cấp.
  icons: { type: Object, default: () => ({}) },
  footer: { type: Array, default: () => [] },
  idPrefix: { type: String, default: 'suggestion' },
  label: { type: String, default: 'Suggestions' },
  loading: { type: Boolean, default: false },
})

const emit = defineEmits(['select', 'hover'])

const root = ref(null)

// Phím mũi tên đổi activeIndex ở cha; cuộn dòng đang chọn vào vùng nhìn thấy.
watch(
  () => props.activeIndex,
  () => nextTick(() => root.value?.querySelector('[aria-selected="true"]')?.scrollIntoView({ block: 'nearest' })),
)

defineExpose({ root })
</script>

<template>
  <!-- Chặn mousedown để bấm vào một dòng không làm ô nhập mất focus trước khi sự kiện click xảy ra. -->
  <div :id="idPrefix" ref="root" class="sugg" role="listbox" :aria-label="label" @mousedown.prevent>
    <p v-if="loading" class="none">Loading...</p>
    <template v-for="(section, sectionIndex) in sections" :key="`${sectionIndex}-${section.title}`">
      <div v-if="section.title" class="grp">{{ section.title }}</div>
      <div
        v-for="item in section.items"
        :id="`${idPrefix}-option-${item.index}`"
        :key="item.index"
        role="option"
        :class="{ used: item.used }"
        :aria-selected="item.index === activeIndex"
        @click="emit('select', item)"
        @mousemove="item.index !== activeIndex && emit('hover', item.index)"
      >
        <svg v-if="item.icon && icons[item.icon]" viewBox="0 0 24 24" aria-hidden="true" v-html="icons[item.icon]"></svg>
        <span class="nm"><b>{{ item.before }}<mark v-if="item.match">{{ item.match }}</mark>{{ item.after }}</b>{{ item.suffix }}</span>
        <span class="meta">{{ item.meta }}</span>
        <span class="ent">↵</span>
      </div>
      <div v-if="section.emptyText && !section.items.length" class="none">{{ section.emptyText }}</div>
    </template>
    <div v-if="footer.length" class="ft" aria-hidden="true"><span v-for="hint in footer" :key="hint">{{ hint }}</span></div>
  </div>
</template>

<style scoped>
.sugg {
  position: absolute;
  top: calc(100% + 8px);
  left: -1px;
  right: -1px;
  z-index: 70;
  max-height: min(70vh, 480px);
  overflow: auto;
  padding: var(--s-2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
  box-shadow: var(--sh-card);
  scrollbar-color: var(--line2) transparent;
  scrollbar-width: thin;
}

.sugg svg {
  flex: none;
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.grp {
  padding: var(--s-3) var(--s-3) var(--s-1);
  font: 400 11px var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.grp:first-child {
  padding-top: var(--s-1);
}

[role='option'] {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  padding: 9px var(--s-3);
  border-radius: var(--r-sm);
  font-size: var(--t-sm);
  color: var(--tx2);
  cursor: pointer;
}

[role='option'] b {
  font-weight: 500;
  color: var(--tx);
}

[role='option'].used b {
  color: var(--ac);
}

[role='option'] mark {
  background: none;
  color: var(--ac);
}

[role='option']:hover,
[aria-selected='true'] {
  background: var(--s2);
}

.nm {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.meta {
  margin-left: auto;
  font: 400 var(--t-xs) var(--f-head);
  white-space: nowrap;
  color: var(--tx2);
}

.ent {
  visibility: hidden;
  font: 400 11px var(--f-head);
  color: var(--tx2);
}

[aria-selected='true'] .ent {
  visibility: visible;
}

.none {
  margin: 0;
  padding: var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.ft {
  display: flex;
  gap: var(--s-4);
  margin-top: var(--s-2);
  padding: var(--s-3) var(--s-3) var(--s-1);
  border-top: 1px solid var(--line);
  font: 400 11px var(--f-head);
  color: var(--tx2);
}

@media (max-width: 600px) {
  .ft {
    display: none;
  }
}
</style>
