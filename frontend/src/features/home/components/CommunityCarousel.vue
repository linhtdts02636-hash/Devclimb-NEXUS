<script setup>
import { computed, ref } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'
import ClearGlassBreakdown from './ClearGlassBreakdown.vue'
import HomeCarousel from './HomeCarousel.vue'

const MAX_CAROUSEL_ITEMS = 6

const props = defineProps({
  communities: {
    type: Array,
    default: () => [],
  },
  joinedCommunities: {
    type: Object,
    default: () => ({}),
  },
  title: {
    type: String,
    default: 'Communities for you',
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

const emit = defineEmits(['toggle-join'])

// Giới hạn tối đa 6 cộng đồng trong mỗi carousel để giữ nhịp cuộn gọn nhẹ.
const visibleCommunities = computed(() => props.communities.slice(0, MAX_CAROUSEL_ITEMS))
const activeDebugId = ref(null)
const activeDebugEntry = computed(() => {
  if (!props.debugMode || !props.getTrace || activeDebugId.value == null) return null
  return props.getTrace('community', activeDebugId.value)
})

function toggleDebug(id) {
  activeDebugId.value = activeDebugId.value === id ? null : id
}

function memberLabel(count) {
  if (count == null) return ''
  return `${count} ${count === 1 ? 'member' : 'members'}`
}
</script>

<template>
  <section v-if="visibleCommunities.length" class="carousel-section">
    <div class="section-head">
      <h2>{{ title }}</h2>
    </div>

    <HomeCarousel :aria-label="title">
      <div
        v-for="comm in visibleCommunities"
        :key="comm.id ?? comm.name"
        class="vertical-slot"
      >
        <article class="vertical-card">
          <RouterLink class="vertical-card__main" :to="`/community/${encodeURIComponent(comm.name)}`">
            <Avatar
              type="community"
              :src="comm.imageUrl || ''"
              :name="comm.name"
              :size="56"
              :show-name="false"
              :clickable="false"
            />
            <b class="vertical-card__title">{{ comm.name }}</b>
            <small class="vertical-card__meta">{{ memberLabel(comm.memberCount) }}</small>
          </RouterLink>

          <div class="vertical-card__badges">
            <span v-if="comm.owner" class="vertical-card__badge">owner</span>
            <span v-if="comm.publicCommunity === false" class="vertical-card__badge">private</span>
          </div>

          <button
            class="vertical-card__action"
            :class="{ 'is-active': Boolean(joinedCommunities[comm.name]) }"
            type="button"
            :aria-pressed="Boolean(joinedCommunities[comm.name])"
            @click="emit('toggle-join', comm)"
          >
            {{ joinedCommunities[comm.name] ? 'Joined' : 'Join' }}
          </button>
        </article>

        <button
          v-if="debugMode && getTrace && getTrace('community', comm.id)"
          class="cg-trigger"
          type="button"
          :aria-expanded="activeDebugId === comm.id"
          @click="toggleDebug(comm.id)"
        >
          <span class="cg-trigger__badge">Clear glass</span>
          <span>#{{ getTrace('community', comm.id).rank }} · {{ Number(getTrace('community', comm.id).score ?? 0).toFixed(3) }}</span>
          <span>{{ activeDebugId === comm.id ? '▾' : '▸' }}</span>
        </button>
      </div>
    </HomeCarousel>

    <ClearGlassBreakdown
      v-if="activeDebugEntry"
      :key="activeDebugId"
      item-type="community"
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
  font: 400 var(--t-xs) var(--f-mono);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.vertical-card__badges {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--s-1);
  min-height: 20px;
}

.vertical-card__badge {
  padding: 1px var(--s-2);
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-mono);
  background: var(--s2);
  border-radius: 999px;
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
  font: 400 11px var(--f-mono);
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
