<script setup>
import { computed, ref } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'
import ClearGlassBreakdown from './ClearGlassBreakdown.vue'
import HomeCarousel from './HomeCarousel.vue'

const MAX_CAROUSEL_ITEMS = 6

const props = defineProps({
  users: {
    type: Array,
    default: () => [],
  },
  followedUserIds: {
    type: Object,
    default: () => ({}),
  },
  title: {
    type: String,
    default: 'People to follow',
  },
  debugMode: {
    type: Boolean,
    default: false,
  },
  getTrace: {
    type: Function,
    default: null,
  },
})

const emit = defineEmits(['toggle-follow'])

// Giới hạn tối đa 6 người dùng trong mỗi carousel.
const visibleUsers = computed(() => props.users.slice(0, MAX_CAROUSEL_ITEMS))
const activeDebugId = ref(null)
const activeDebugEntry = computed(() => {
  if (!props.debugMode || !props.getTrace || activeDebugId.value == null) return null
  return props.getTrace('user', activeDebugId.value)
})

function toggleDebug(id) {
  activeDebugId.value = activeDebugId.value === id ? null : id
}

function followerLabel(count) {
  const safeCount = count ?? 0
  return `${safeCount} ${safeCount === 1 ? 'follower' : 'followers'}`
}
</script>

<template>
  <section v-if="visibleUsers.length" class="carousel-section">
    <div class="section-head">
      <h2>{{ title }}</h2>
    </div>

    <HomeCarousel :aria-label="title">
      <div
        v-for="person in visibleUsers"
        :key="person.id"
        class="vertical-slot"
      >
        <article class="vertical-card">
          <RouterLink class="vertical-card__main" :to="`/user/${person.id}`">
            <Avatar
              type="user"
              :src="person.imageUrl || ''"
              :name="person.name"
              :user-id="person.id"
              :size="56"
              :show-name="false"
              :clickable="false"
            />
            <b class="vertical-card__title">{{ person.name }}</b>
            <small class="vertical-card__meta">
              {{ followerLabel(person.followerCount) }}
            </small>
          </RouterLink>

          <button
            class="vertical-card__action"
            :class="{ 'is-active': Boolean(followedUserIds[person.id]) }"
            type="button"
            :aria-pressed="Boolean(followedUserIds[person.id])"
            @click="emit('toggle-follow', person)"
          >
            {{ followedUserIds[person.id] ? 'Following' : 'Follow' }}
          </button>
        </article>

        <button
          v-if="debugMode && getTrace && getTrace('user', person.id)"
          class="cg-trigger"
          type="button"
          :aria-expanded="activeDebugId === person.id"
          @click="toggleDebug(person.id)"
        >
          <span class="cg-trigger__badge">Clear glass</span>
          <span>#{{ getTrace('user', person.id).rank }} · {{ Number(getTrace('user', person.id).score ?? 0).toFixed(3) }}</span>
          <span>{{ activeDebugId === person.id ? '▾' : '▸' }}</span>
        </button>
      </div>
    </HomeCarousel>

    <ClearGlassBreakdown
      v-if="activeDebugEntry"
      :key="activeDebugId"
      item-type="user"
      :item-id="activeDebugId"
      :trace-entry="activeDebugEntry"
      :show-toggle="false"
      default-expanded
    />
  </section>
</template>

<style scoped>
.carousel-section {
  display: grid;
  min-width: 0;
  gap: var(--s-3);
}

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--s-3);
}

.section-head h2 {
  font: 500 var(--t-lg) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
}

/* Luôn hiển thị đúng 3 cột thẻ dọc trong khung nhìn carousel (trừ 2 khoảng gap --s-4). */
.vertical-slot {
  box-sizing: border-box;
  display: flex;
  flex: 0 0 calc((100% - var(--s-4) * 2) / 3);
  flex-direction: column;
  gap: 6px;
  width: calc((100% - var(--s-4) * 2) / 3);
  max-width: calc((100% - var(--s-4) * 2) / 3);
  min-width: 0;
}

.vertical-card {
  box-sizing: border-box;
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  gap: var(--s-3);
  width: 100%;
  min-width: 0;
  overflow: hidden;
  padding: var(--s-4);
  text-align: center;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  transition: border-color 0.15s var(--ease);
}

.vertical-card:hover {
  border-color: var(--tx2);
}

.vertical-card__main {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--s-2);
  width: 100%;
  min-width: 0;
}

.vertical-card__title {
  width: 100%;
  overflow: hidden;
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.vertical-card__meta {
  width: 100%;
  overflow: hidden;
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.vertical-card__action {
  width: 100%;
  margin-top: auto;
  height: 30px;
  padding: 0 var(--s-3);
  font: 500 var(--t-xs) var(--f-head);
  color: var(--ac-ink);
  background: var(--ac);
  border: 1px solid var(--ac);
  border-radius: var(--r-sm);
  transition: opacity 0.15s var(--ease);
}

.vertical-card__action:hover {
  opacity: 0.9;
}

.vertical-card__action.is-active {
  color: var(--tx);
  background: var(--s2);
  border-color: var(--line2);
}

.cg-trigger {
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  width: 100%;
  padding: 3px 8px;
  font: 400 11px var(--f-head);
  color: var(--tx2);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.cg-trigger:hover {
  color: var(--tx);
  border-color: var(--ac);
}

.cg-trigger__badge {
  color: var(--ac);
  font-weight: 500;
}
</style>
