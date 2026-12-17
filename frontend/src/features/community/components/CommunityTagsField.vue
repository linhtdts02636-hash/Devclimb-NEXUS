<script setup>
import { computed, onMounted, ref } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { describeApiError } from '../../../config/apiClient'
import { fetchCommunityTags } from '../communityTagApi'

const MAX_TAGS = 5
const MAX_TAG_LENGTH = 50

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  disabled: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'edit'])

const isPickerOpen = ref(false)
const draftTags = ref([])
const availableTags = ref([])
const tagsLoading = ref(false)
const tagsError = ref('')
const hasLoaded = ref(false)
const tagQuery = ref('')
const tagError = ref('')

const normalizedQuery = computed(() => normalizeTag(tagQuery.value))
const filteredTags = computed(() => {
  if (!normalizedQuery.value) return availableTags.value
  return availableTags.value.filter((tag) => tag.name.toLowerCase().includes(normalizedQuery.value))
})
const canCreateTag = computed(() => {
  const name = normalizedQuery.value
  if (!name || name.length > MAX_TAG_LENGTH || draftTags.value.length >= MAX_TAGS) return false
  if (draftTags.value.includes(name)) return false
  return !availableTags.value.some((tag) => tag.name.toLowerCase() === name)
})

function normalizeTag(value) {
  return (value ?? '')
    .trim()
    .toLowerCase()
    .replace(/\s+/g, '-')
    .replace(/-+/g, '-')
    .replace(/^-|-$/g, '')
}

async function loadTags() {
  tagsLoading.value = true
  tagsError.value = ''
  try {
    availableTags.value = await fetchCommunityTags()
    hasLoaded.value = true
  } catch (error) {
    tagsError.value = describeApiError(error).message
  } finally {
    tagsLoading.value = false
  }
}

function openPicker() {
  if (props.disabled) return
  // Sao chép tag hiện tại thành draft để người dùng có thể thử bỏ/chọn tag
  // mà không thay đổi community cho đến khi bấm Confirm.
  draftTags.value = [...props.modelValue]
  tagQuery.value = ''
  tagError.value = ''
  isPickerOpen.value = true
  if (!hasLoaded.value && !tagsLoading.value) loadTags()
}

function closePicker() {
  isPickerOpen.value = false
  tagQuery.value = ''
  tagError.value = ''
}

function handleOpenChange(open) {
  if (!open) closePicker()
}

function selectTag(name) {
  if (draftTags.value.includes(name)) return
  if (draftTags.value.length >= MAX_TAGS) {
    tagError.value = `You can select up to ${MAX_TAGS} tags.`
    return
  }
  draftTags.value = [...draftTags.value, name]
  tagError.value = ''
}

function toggleTag(name) {
  if (draftTags.value.includes(name)) {
    draftTags.value = draftTags.value.filter((tag) => tag !== name)
    tagError.value = ''
    return
  }
  selectTag(name)
}

function removeDraftTag(name) {
  draftTags.value = draftTags.value.filter((tag) => tag !== name)
  tagError.value = ''
}

function submitQuery() {
  const name = normalizedQuery.value
  if (!name) return
  if (name.length > MAX_TAG_LENGTH) {
    tagError.value = `Tags can be at most ${MAX_TAG_LENGTH} characters.`
    return
  }

  const existing = availableTags.value.find((tag) => tag.name.toLowerCase() === name)
  if (existing) {
    if (draftTags.value.includes(existing.name)) {
      tagQuery.value = ''
      return
    }
    selectTag(existing.name)
    tagQuery.value = ''
    return
  }
  createTag()
}

function createTag() {
  const name = normalizedQuery.value
  if (!name || !canCreateTag.value) return

  // Tag mới chưa được community nào dùng, count tạm là 0 cho tới lần tải lại catalog.
  availableTags.value = [...availableTags.value, { name, communityCount: 0 }]
  selectTag(name)
  tagQuery.value = ''
  tagError.value = ''
}

function confirmTags() {
  const nextTags = [...draftTags.value]
  // Chỉ emit nếu danh sách thay đổi để tránh gọi PUT/update thừa.
  if (!sameTags(nextTags, props.modelValue)) {
    emit('update:modelValue', nextTags)
    emit('edit')
  }
  closePicker()
}

function sameTags(first, second) {
  return first.length === second.length && first.every((tag, index) => tag === second[index])
}

function removeTag(name) {
  emit('update:modelValue', props.modelValue.filter((tag) => tag !== name))
  emit('edit')
}

onMounted(loadTags)
</script>

<template>
  <div class="tags-field">
    <div class="field-head">
      <span class="field-label">Community tags</span>
      <span class="field-meta">{{ modelValue.length }} / {{ MAX_TAGS }}</span>
    </div>
    <p class="field-hint">Help people find this community. Choose up to {{ MAX_TAGS }} tags.</p>

    <div v-if="modelValue.length" class="chips">
      <span v-for="tag in modelValue" :key="tag" class="chip">
        <span>{{ tag }}</span>
        <button type="button" :disabled="disabled" :aria-label="`Remove ${tag} tag`" @click="removeTag(tag)">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="m6 6 12 12M18 6 6 18" />
          </svg>
        </button>
      </span>
    </div>
    <p v-else class="field-hint">No tags selected.</p>

    <button type="button" class="add-btn" :disabled="disabled" :aria-expanded="isPickerOpen" @click="openPicker">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 5v14M5 12h14" />
      </svg>
      Add tags
    </button>

    <BaseModal :open="isPickerOpen" title="Community tags" size="md" @update:open="handleOpenChange">
      <div class="picker">
        <div class="picker-selected">
          <p class="picker-label">
            Selected
            <span>{{ draftTags.length }} / {{ MAX_TAGS }}</span>
          </p>
          <div v-if="draftTags.length" class="chips">
            <span v-for="tag in draftTags" :key="tag" class="chip">
              <span>{{ tag }}</span>
              <button type="button" :aria-label="`Remove ${tag} tag`" @click="removeDraftTag(tag)">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="m6 6 12 12M18 6 6 18" />
                </svg>
              </button>
            </span>
          </div>
          <p v-else class="field-hint">No tags selected yet.</p>
        </div>

        <input
          v-model="tagQuery"
          class="search"
          type="text"
          autocomplete="off"
          spellcheck="false"
          placeholder="Search or create a tag..."
          aria-label="Search or create a tag"
          data-autofocus
          @input="tagError = ''"
          @keydown.enter.prevent="submitQuery"
        />

        <p v-if="tagError" class="field-error" role="alert">{{ tagError }}</p>

        <div class="tag-list" role="listbox" aria-label="Community tags" aria-multiselectable="true">
          <p v-if="tagsLoading" class="list-state">Loading tags...</p>

          <template v-else-if="tagsError">
            <p class="list-state">{{ tagsError }}</p>
            <button type="button" class="btn retry" @click="loadTags">Try again</button>
          </template>

          <template v-else>
            <button
              v-for="tag in filteredTags"
              :key="tag.name"
              type="button"
              class="tag-row"
              :class="{ selected: draftTags.includes(tag.name) }"
              role="option"
              :aria-selected="draftTags.includes(tag.name)"
              @click="toggleTag(tag.name)"
            >
              <span class="check">
                <svg v-if="draftTags.includes(tag.name)" viewBox="0 0 24 24" aria-hidden="true">
                  <path d="m5 12 4 4L19 6" />
                </svg>
              </span>
              <span class="tag-name">{{ tag.name }}</span>
              <span class="tag-count">
                {{ tag.communityCount }} {{ tag.communityCount === 1 ? 'community' : 'communities' }}
              </span>
            </button>

            <button v-if="canCreateTag" type="button" class="tag-row create" @click="createTag">
              <span class="check">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M12 5v14M5 12h14" />
                </svg>
              </span>
              <span class="tag-name">Create "{{ normalizedQuery }}"</span>
            </button>

            <p v-if="!filteredTags.length && !canCreateTag" class="list-state">No matching tags.</p>
          </template>
        </div>
      </div>

      <template #footer>
        <button type="button" class="btn" @click="closePicker">Cancel</button>
        <button type="button" class="btn p" @click="confirmTags">Done</button>
      </template>
    </BaseModal>
  </div>
</template>

<style scoped>
.tags-field {
  display: grid;
  gap: var(--s-2);
}

.field-head {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  justify-content: space-between;
}

.field-label {
  font-size: var(--t-sm);
  font-weight: 500;
}

.field-meta {
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx3);
}

.field-hint {
  margin: 0;
  font-size: var(--t-sm);
  color: var(--tx2);
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.chip {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  padding: 3px 4px 3px 8px;
  font-size: var(--t-xs);
  color: var(--tx2);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 999px;
  white-space: nowrap;
}

.chip > button {
  display: grid;
  place-items: center;
  width: 16px;
  height: 16px;
  color: var(--tx2);
  border-radius: 50%;
}

.chip > button:hover:not(:disabled) {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 10%, transparent);
}

.chip svg {
  width: 10px;
  height: 10px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
}

.add-btn {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  justify-self: start;
  height: 30px;
  padding: 0 10px;
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx);
  white-space: nowrap;
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  transition: background 0.15s var(--ease);
}

.add-btn:hover:not(:disabled) {
  background: var(--s3);
}

.add-btn svg {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.picker {
  display: grid;
  gap: var(--s-3);
}

.picker-selected {
  display: grid;
  gap: var(--s-2);
}

.picker-label {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  justify-content: space-between;
  font: 400 11px var(--f-head);
  text-transform: uppercase;
  letter-spacing: 0.06em;
  color: var(--tx2);
}

.picker-label span {
  color: var(--tx3);
  letter-spacing: 0;
}

.search {
  width: 100%;
  height: 34px;
  padding: 0 var(--s-3);
  font: inherit;
  font-size: var(--t-sm);
  color: var(--tx);
  background: var(--s2);
  border: 1px solid transparent;
  border-radius: var(--r-sm);
  outline: none;
  transition: border-color 0.2s var(--ease), box-shadow 0.2s var(--ease);
}

.search:focus-visible {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.tag-list {
  display: grid;
  max-height: 260px;
  overflow-y: auto;
  scrollbar-color: var(--line2) transparent;
  scrollbar-width: thin;
}

.tag-row {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  min-height: 34px;
  padding: 0 var(--s-2);
  font: 400 var(--t-sm) var(--f-head);
  color: var(--tx);
  text-align: left;
  border-radius: 6px;
}

.tag-row:hover {
  background: var(--s2);
}

.tag-row.selected {
  color: var(--ac);
  background: var(--ac-soft);
}

.check {
  display: inline-grid;
  flex: none;
  place-items: center;
  width: 14px;
  height: 14px;
  color: var(--ac);
}

.check svg {
  width: 13px;
  height: 13px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.tag-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tag-count {
  flex: none;
  margin-left: auto;
  font: 400 11px var(--f-head);
  color: var(--tx3);
  font-variant-numeric: tabular-nums;
}

.tag-row.selected .tag-count {
  color: var(--ac);
  opacity: 0.8;
}

.tag-row.create {
  color: var(--ac);
}

.list-state {
  margin: 0;
  padding: 8px var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.retry {
  justify-self: start;
  height: 32px;
  padding: 0 var(--s-3);
}

.field-error {
  margin: 0;
  font-size: var(--t-sm);
  color: var(--bad);
}
</style>
