<script setup>
import TagList from '../../../components/common/TagList.vue'
import MinimizedContestCard from '../../contest/components/MinimizedContestCard.vue'

// Cột phải của trang Home: cuộc thi sắp tới và thẻ puzzle/bài viết thịnh hành từ backend.
defineProps({
  upcomingContests: { type: Array, default: () => [] },
  trendingPuzzleTags: { type: Array, default: () => [] },
  trendingPostTags: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
})

// Định dạng thời gian đếm ngược gọn từ startTime/endTime cho MinimizedContestCard.
function formatContestCountdown(contest) {
  if (contest.countdown) return contest.countdown
  const targetRaw = contest.status === 'OPEN' ? contest.endTime : contest.startTime
  if (!targetRaw) return ''
  const diffMs = new Date(targetRaw).getTime() - Date.now()
  if (Number.isNaN(diffMs) || diffMs <= 0) return ''

  const totalMinutes = Math.floor(diffMs / 60000)
  const days = Math.floor(totalMinutes / 1440)
  const hours = Math.floor((totalMinutes % 1440) / 60)
  const minutes = totalMinutes % 60

  if (days > 0) return `${days}d ${hours}h`
  if (hours > 0) return `${hours}h ${minutes}m`
  return `${Math.max(1, minutes)}m`
}
</script>

<template>
  <aside class="side r" aria-label="Upcoming and suggestions">
    <section class="blk">
      <div class="lbl">Upcoming contests</div>
      <div v-if="loading" class="contest-stack">
        <div class="skeleton-card" />
        <div class="skeleton-card" />
      </div>
      <div v-else-if="upcomingContests.length" class="contest-stack">
        <MinimizedContestCard
          v-for="contest in upcomingContests.slice(0, 2)"
          :key="contest.id"
          :id="contest.id"
          :title="contest.title"
          :status="contest.status"
          :status-tone="contest.statusTone"
          :countdown="formatContestCountdown(contest)"
          :image="contest.image"
        />
      </div>
      <p v-else class="empty-msg">No upcoming contests.</p>
    </section>

    <section class="blk">
      <TagList
        title="Trending puzzle tags this week"
        :tags="trendingPuzzleTags"
        :limit="6"
        compact
        empty-text="No trending puzzle tags yet."
      />
    </section>

    <section class="blk">
      <TagList
        title="Trending post tags this week"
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

.skeleton-card {
  height: 68px;
  border-radius: var(--r);
  background: var(--s2);
  border: 1px solid var(--line);
}

.empty-msg {
  padding: var(--s-3) var(--s-4);
  border: 1px dashed var(--line2);
  border-radius: var(--r);
  font-size: var(--t-xs);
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
