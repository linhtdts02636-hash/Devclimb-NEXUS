<script setup>
import { computed } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'

const props = defineProps({
  community: { type: Object, required: true },
  isJoining: { type: Boolean, default: false },
})

defineEmits(['join'])

// Banner có thể trống (cộng đồng không đặt ảnh): dùng nền màu sinh từ tên để cùng tên luôn ra cùng màu.
const bannerBackground = computed(() => {
  if (props.community.bannerUrl) return `center / cover url("${props.community.bannerUrl}")`
  let hue = 0
  for (const character of props.community.name) hue = (hue * 31 + character.charCodeAt(0)) % 360
  return `linear-gradient(135deg, hsl(${hue} 55% 38%), hsl(${(hue + 50) % 360} 60% 22%))`
})

// Chỉ hiện vài tag đầu để card không bị kéo cao; phần còn lại gộp vào chip +N.
const VISIBLE_TAG_LIMIT = 3
const visibleTags = computed(() => props.community.tags.slice(0, VISIBLE_TAG_LIMIT))
const hiddenTags = computed(() => props.community.tags.slice(VISIBLE_TAG_LIMIT))

const memberLabel = computed(() => {
  const count = props.community.memberCount
  return `${count.toLocaleString('en-US')} ${count === 1 ? 'member' : 'members'}`
})
</script>

<template>
  <article class="card">
    <div class="banner" :style="{ background: bannerBackground }"></div>
    <Avatar class="avatar" :src="community.imageUrl" :name="community.name" :size="52" :show-name="false" :clickable="false" />
    <div class="body">
      <div class="name">
        <RouterLink class="stretch" :to="`/community/${community.name}`">{{ community.name }}</RouterLink>
        <span v-if="!community.isPublic" class="badge">private</span>
      </div>
      <p class="description">{{ community.shoutout }}</p>
      <ul v-if="community.tags.length" class="tags" aria-label="Tags">
        <li v-for="tag in visibleTags" :key="tag" :title="tag">{{ tag }}</li>
        <li v-if="hiddenTags.length" class="more" :title="hiddenTags.join(', ')">+{{ hiddenTags.length }}</li>
      </ul>
      <div class="foot">
        <span class="members"><i></i>{{ memberLabel }}</span>
        <span v-if="community.isMember" class="joined">
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12 5 5 9-10" /></svg>Joined
        </span>
        <button v-else-if="community.isPublic" type="button" class="btn join" :disabled="isJoining" @click="$emit('join', community)">Join</button>
      </div>
    </div>
  </article>
</template>

<style scoped>
.card {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  transition: border-color 0.2s var(--ease), transform 0.2s var(--ease);
}

.card:hover {
  border-color: var(--ac);
  transform: translateY(-2px);
}

.banner {
  height: 104px;
  background: var(--s3);
}

.avatar {
  position: relative;
  width: max-content;
  margin: -26px 0 0 var(--s-4);
}

.avatar :deep(.avatar-box) {
  border: 3px solid var(--s1);
  border-radius: 14px;
}

.body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: var(--s-2);
  padding: var(--s-2) var(--s-4) var(--s-4);
}

.name {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  min-width: 0;
  font-weight: 600;
}

.name a {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Cả thẻ bấm được: vùng bấm của liên kết tên phủ lên toàn thẻ, nút Join nổi lên trên. */
.stretch::after {
  content: '';
  position: absolute;
  inset: 0;
}

.badge {
  flex: none;
  padding: 1px var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  background: var(--s2);
  border-radius: 999px;
}

.description {
  flex: 1;
  display: -webkit-box;
  overflow: hidden;
  font-size: var(--t-sm);
  color: var(--tx2);
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-1);
  margin: 0;
  padding: 0;
  list-style: none;
}

.tags li {
  min-width: 0;
  max-width: 100%;
  padding: 1px var(--s-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  background: var(--s2);
  border-radius: var(--r-sm);
}

.foot {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  justify-content: space-between;
  margin-top: var(--s-2);
}

.members {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  white-space: nowrap;
}

.members i {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--tx3);
}

.join {
  position: relative;
  z-index: 1;
  flex: none;
  height: 32px;
  padding: 0 var(--s-3);
  white-space: nowrap;
}

.joined {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  font-size: var(--t-xs);
  font-weight: 500;
  color: var(--ok);
  white-space: nowrap;
}

.joined svg {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>
