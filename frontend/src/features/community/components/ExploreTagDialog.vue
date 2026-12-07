<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { fetchCommunityTags } from '../communityTagApi'

const props = defineProps({
  open: { type: Boolean, default: false },
  selected: { type: Array, default: () => [] },
})

const emit = defineEmits(['toggle', 'clear', 'close'])

const SEARCH_DELAY = 250

const dialog = ref(null)
const searchInput = ref(null)
const search = ref('')
const tags = ref([])
const isLoading = ref(false)
const failed = ref(false)

let searchTimer = null
let requestNumber = 0

async function loadTags() {
  const currentRequest = ++requestNumber
  isLoading.value = true
  failed.value = false
  try {
    const result = await fetchCommunityTags(search.value.trim())
    if (currentRequest !== requestNumber) return
    // Tag chưa gắn cộng đồng nào thì lọc cũng ra rỗng, nên không hiện.
    tags.value = result.filter((tag) => tag.communityCount > 0)
  } catch {
    if (currentRequest === requestNumber) failed.value = true
  } finally {
    if (currentRequest === requestNumber) isLoading.value = false
  }
}

watch(
  () => props.open,
  async (isOpen) => {
    if (isOpen) {
      search.value = ''
      dialog.value.showModal()
      loadTags()
      await nextTick()
      searchInput.value?.focus()
    } else if (dialog.value?.open) {
      dialog.value.close()
    }
  },
)

watch(search, () => {
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(loadTags, SEARCH_DELAY)
})

onBeforeUnmount(() => window.clearTimeout(searchTimer))
</script>

<template>
  <dialog ref="dialog" class="dialog" aria-labelledby="explore-tags-title" @close="emit('close')">
    <div class="head">
      <h2 id="explore-tags-title">All tags</h2>
      <button type="button" class="btn small" @click="emit('close')">Close</button>
    </div>
    <div class="search">
      <input ref="searchInput" v-model="search" type="search" placeholder="Search tags" aria-label="Search tags" autocomplete="off" />
    </div>
    <div class="list" :aria-busy="isLoading">
      <p v-if="failed" class="empty" role="alert">Could not load tags. Try again.</p>
      <p v-else-if="!isLoading && !tags.length" class="empty">No tag matches.</p>
      <button
        v-for="tag in tags"
        :key="tag.id"
        type="button"
        class="chip"
        :aria-pressed="selected.includes(tag.name)"
        @click="emit('toggle', tag.name)"
      >
        {{ tag.name }}<small>{{ tag.communityCount }}</small>
      </button>
    </div>
    <div class="foot">
      <span class="hint">Pick several tags to narrow the list</span>
      <span class="actions">
        <button type="button" class="btn small" :disabled="!selected.length" @click="emit('clear')">Clear</button>
        <button type="button" class="btn p small" @click="emit('close')">Done</button>
      </span>
    </div>
  </dialog>
</template>

<style scoped>
.dialog {
  width: min(560px, calc(100vw - 32px));
  max-height: min(620px, 80vh);
  padding: 0;
  margin: auto;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
  box-shadow: var(--sh-card);
}

.dialog[open] {
  display: flex;
  flex-direction: column;
}

.dialog::backdrop {
  background: rgba(0, 0, 0, 0.55);
}

.head {
  display: flex;
  gap: var(--s-3);
  align-items: center;
  justify-content: space-between;
  padding: var(--s-4);
  border-bottom: 1px solid var(--line);
}

.head h2 {
  font: 600 var(--t-md) var(--f-head);
}

.search {
  padding: var(--s-3) var(--s-4);
  border-bottom: 1px solid var(--line);
}

.search input {
  width: 100%;
  height: 40px;
  padding: 0 var(--s-3);
  font-size: var(--t-sm);
  background: var(--bg);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.search input:focus {
  outline: none;
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.list {
  display: flex;
  flex: 1;
  flex-wrap: wrap;
  gap: var(--s-2);
  align-content: flex-start;
  min-height: 120px;
  padding: var(--s-3) var(--s-4) var(--s-4);
  overflow-y: auto;
}

.chip {
  height: 30px;
  padding: 0 var(--s-3);
  font-size: var(--t-xs);
  color: var(--tx2);
  white-space: nowrap;
  border: 1px solid var(--line2);
  border-radius: 999px;
  transition: color 0.2s var(--ease), border-color 0.2s var(--ease), background 0.2s var(--ease);
}

.chip:hover {
  color: var(--tx);
  border-color: var(--tx3);
}

.chip[aria-pressed='true'] {
  color: var(--tx);
  background: var(--ac-soft);
  border-color: var(--ac);
}

.chip small {
  margin-left: 6px;
  font: 400 11px var(--f-mono);
  color: var(--tx3);
}

.empty {
  padding: var(--s-4);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.foot {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  align-items: center;
  justify-content: space-between;
  padding: var(--s-3) var(--s-4);
  border-top: 1px solid var(--line);
}

.hint {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.actions {
  display: flex;
  gap: var(--s-2);
}

.btn.small {
  height: 32px;
  padding: 0 var(--s-3);
  white-space: nowrap;
}
</style>
