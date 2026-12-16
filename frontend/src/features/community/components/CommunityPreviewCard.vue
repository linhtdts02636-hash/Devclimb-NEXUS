<script setup>
import { computed } from 'vue'

const props = defineProps({
  name: { type: String, default: '' },
  description: { type: String, default: '' },
  isPublic: { type: Boolean, default: true },
  imageUrl: { type: String, default: '' },
  bannerUrl: { type: String, default: '' },
  tags: { type: Array, default: () => [] },
  memberCount: { type: Number, default: null },
  createdAt: { type: String, default: '' },
})

const displayName = computed(() => props.name.trim() || 'community-name')
const initials = computed(() => displayName.value.replace(/[^a-z0-9]/gi, '').slice(0, 2) || '?')
const trimmedDescription = computed(() => props.description.trim())
const memberLabel = computed(() => {
  if (props.memberCount === null) return ''
  return `${props.memberCount} ${props.memberCount === 1 ? 'Member' : 'Members'}`
})
const establishedLabel = computed(() => {
  const date = new Date(props.createdAt)
  if (!props.createdAt || Number.isNaN(date.getTime())) return ''
  return `Est. ${date.toLocaleDateString('en-US', { month: 'short', year: 'numeric' })}`
})
</script>

<template>
  <aside class="preview" role="img" :aria-label="`Preview of community ${displayName}`">
    <p class="caption">Preview</p>

    <div v-if="isPublic" class="card">
      <div class="banner" :style="bannerUrl ? { backgroundImage: `url(${bannerUrl})` } : undefined"></div>
      <div class="icon">
        <img v-if="imageUrl" :src="imageUrl" alt="" />
        <span v-else>{{ initials }}</span>
      </div>
      <div class="body">
        <h3>{{ displayName }}</h3>
        <p v-if="memberLabel || establishedLabel" class="facts">
          <span v-if="memberLabel"><i class="dot"></i>{{ memberLabel }}</span>
          <span v-if="establishedLabel">{{ establishedLabel }}</span>
        </p>
        <p v-if="trimmedDescription" class="description">{{ trimmedDescription }}</p>
        <ul v-if="tags.length" class="tags">
          <li v-for="tag in tags" :key="tag">{{ tag }}</li>
        </ul>
      </div>
    </div>

    <div v-else class="card private">
      <div class="banner"></div>
      <div class="icon lock">
        <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="11" width="14" height="9" rx="2" /><path d="M8 11V8a4 4 0 0 1 8 0v3" /></svg>
      </div>
      <div class="body">
        <h3>Private community</h3>
        <p class="description">Only members can see this community. Nobody else can find or join it.</p>
      </div>
    </div>
  </aside>
</template>

<style scoped>
.preview {
  display: grid;
  gap: var(--s-2);
}

.caption {
  font: 400 11px var(--f-head);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.card {
  position: relative;
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 14px;
}

/* Banner mặc định: dải chuyển màu trung tính lấy từ token, để thẻ vẫn có bố cục khi chưa chọn ảnh. */
.banner {
  height: 96px;
  background: linear-gradient(180deg, var(--s3), var(--s2)) center / cover no-repeat;
}

.icon {
  position: absolute;
  top: 56px;
  left: var(--s-4);
  display: grid;
  place-items: center;
  width: 68px;
  height: 68px;
  overflow: hidden;
  font: 600 var(--t-md) var(--f-head);
  text-transform: uppercase;
  color: var(--tx);
  background: var(--s2);
  border: 4px solid var(--s1);
  border-radius: 18px;
}

.icon img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.icon.lock svg {
  width: 28px;
  height: 28px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.body {
  display: grid;
  gap: var(--s-2);
  padding: var(--s-9, 44px) var(--s-4) var(--s-4);
}

h3 {
  font: 600 var(--t-md) / 1.3 var(--f-head);
  overflow-wrap: anywhere;
}

.facts {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  font-size: var(--t-xs);
  color: var(--tx2);
}

.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  margin-right: 5px;
  background: var(--tx2);
  border-radius: 999px;
}

.description {
  display: -webkit-box;
  overflow: hidden;
  font-size: var(--t-sm);
  line-height: 1.5;
  color: var(--tx2);
  overflow-wrap: anywhere;
  white-space: pre-line;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-1);
  padding: 0;
  margin: 0;
  list-style: none;
}

.tags li {
  padding: 2px var(--s-2);
  font: 400 11px var(--f-head);
  color: var(--tx2);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.private .banner {
  height: 72px;
}

.private .icon {
  top: 36px;
}
</style>
