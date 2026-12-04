<script setup>
import TagList from '../../../components/common/TagList.vue'
import MinimizedContestCard from '../../contest/components/MinimizedContestCard.vue'
import {
  SAMPLE_TRENDING_POST_TAGS,
  SAMPLE_TRENDING_PUZZLE_TAGS,
  SAMPLE_UPCOMING_CONTESTS,
} from '../../../sample/sampleHomeData'

// Cột phải của trang Home: cuộc thi sắp tới, gợi ý cộng đồng và thẻ puzzle/bài viết thịnh hành.
defineProps({
  isReturning: { type: Boolean, default: false },
  upcomingContests: { type: Array, default: () => SAMPLE_UPCOMING_CONTESTS },
  suggestedCommunities: { type: Array, default: () => [] },
  joinedCommunities: { type: Object, default: () => ({}) },
  trendingPuzzleTags: { type: Array, default: () => SAMPLE_TRENDING_PUZZLE_TAGS },
  trendingPostTags: { type: Array, default: () => SAMPLE_TRENDING_POST_TAGS },
})

const emit = defineEmits(['toggle-join'])
</script>

<template>
  <aside class="side r" aria-label="Upcoming and suggestions">
    <section class="blk">
      <div class="lbl">Upcoming contests</div>
      <div class="contest-stack">
        <MinimizedContestCard
          v-for="contest in upcomingContests"
          :key="contest.id"
          :id="contest.id"
          :title="contest.title"
          :status="contest.status"
          :status-tone="contest.statusTone"
          :countdown="contest.countdown"
          :image="contest.image"
        />
      </div>
    </section>

    <section v-if="suggestedCommunities.length" class="blk">
      <div class="lbl">communities to join</div>
      <ul class="list sugc">
        <li v-for="comm in suggestedCommunities" :key="comm.name">
          <span class="av sq">{{ comm.abbr }}</span>
          <div>
            <b>{{ comm.name }}</b>
            <small>{{ comm.meta }}</small>
          </div>
          <button
            class="btn sm"
            :class="{ p: !joinedCommunities[comm.name] }"
            type="button"
            :aria-pressed="Boolean(joinedCommunities[comm.name])"
            @click="emit('toggle-join', comm.name)"
          >
            {{ joinedCommunities[comm.name] ? 'Joined' : 'Join' }}
          </button>
        </li>
      </ul>
    </section>

    <section class="blk">
      <TagList
        title="Trending puzzle tags"
        :tags="trendingPuzzleTags"
        :limit="6"
        compact
        empty-text="No trending puzzle tags yet."
      />
    </section>

    <section class="blk">
      <TagList
        title="Trending post tags"
        :tags="trendingPostTags"
        :limit="6"
        compact
        empty-text="No trending post tags yet."
      />
    </section>
  </aside>
</template>

<style scoped>
/* Giữ toàn bộ thanh bên phải cố định và cân đối trong chiều cao khung nhìn (68px navbar + 24px khoảng cách). */
.side {
  position: sticky;
  top: 92px;
  display: grid;
  gap: var(--s-4);
  max-height: calc(100vh - 116px);
  overflow-y: auto;
  scrollbar-width: none;
}

.side::-webkit-scrollbar {
  display: none;
}

.blk .lbl {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--s-2);
  font: 500 var(--t-sm) / 1.2 var(--f-head);
  color: var(--tx);
  letter-spacing: -0.01em;
}

.contest-stack {
  display: grid;
  gap: var(--s-2);
}

.av.sq {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: var(--s3);
  display: grid;
  place-items: center;
  font: 500 11px var(--f-mono);
  flex: none;
  color: var(--tx);
}

.btn.sm {
  height: 28px;
  font-size: var(--t-xs);
  padding: 0 var(--s-3);
}

.list {
  display: grid;
  list-style: none;
  margin: 0;
  padding: 0;
  border: 1px solid var(--line2);
  border-radius: var(--r);
  background: var(--s1);
  overflow: hidden;
}

.list > li + li {
  border-top: 1px solid var(--line);
}

.sugc li {
  display: grid;
  grid-template-columns: 32px 1fr auto;
  gap: var(--s-3);
  align-items: center;
  padding: var(--s-3) var(--s-4);
}

.sugc b {
  display: block;
  font-weight: 500;
  font-size: var(--t-sm);
}

.sugc small {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

@media (max-width: 1160px) {
  .side.r {
    grid-column: 1 / -1;
    position: static;
    max-height: none;
    overflow-y: visible;
    grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  }
}

@media (max-width: 820px) {
  .side {
    position: static;
    max-height: none;
    overflow-y: visible;
  }
}
</style>
