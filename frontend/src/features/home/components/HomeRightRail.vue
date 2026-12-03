<script setup>
import { computed } from 'vue'
import {
  SAMPLE_COMMUNITY_RANK,
  SAMPLE_NEXT_ACHIEVEMENT,
  SAMPLE_UPCOMING_CONTESTS,
} from '../../../sample/sampleHomeData'

// Cột phải của trang Home: cuộc thi sắp tới, bảng xếp hạng cộng đồng, gợi ý cộng đồng và thành tựu kế tiếp.
const props = defineProps({
  isReturning: { type: Boolean, default: false },
  registeredContests: { type: Object, default: () => ({}) },
  suggestedCommunities: { type: Array, default: () => [] },
  joinedCommunities: { type: Object, default: () => ({}) },
})

const emit = defineEmits(['toggle-join'])

const contests = SAMPLE_UPCOMING_CONTESTS
const communityRank = SAMPLE_COMMUNITY_RANK
const nextAchievement = SAMPLE_NEXT_ACHIEVEMENT

const achievementWidth = computed(
  () => `${Math.round((nextAchievement.current / nextAchievement.target) * 100)}%`,
)
</script>

<template>
  <aside class="side r" aria-label="Upcoming and suggestions">
    <section class="blk">
      <div class="lbl">
        upcoming contests
        <RouterLink to="/contest">all</RouterLink>
      </div>
      <ul class="list">
        <li v-for="contest in contests" :key="contest.id" class="ct">
          <b>{{ contest.title }}</b>
          <span class="meta">
            <span>{{ contest.community }} · {{ contest.when }}</span>
            <span v-if="registeredContests[contest.id]" class="badge easy">registered</span>
          </span>
        </li>
      </ul>
    </section>

    <section v-if="isReturning" class="blk">
      <div class="lbl">{{ communityRank.community }} · rank</div>
      <ol class="list rank">
        <li
          v-for="entry in communityRank.entries"
          :key="entry.rank"
          :class="{ me: entry.isMe }"
          :aria-current="entry.isMe ? 'true' : undefined"
        >
          <b>{{ entry.rank }}</b>
          {{ entry.name }}
          <span>{{ entry.points }}</span>
        </li>
      </ol>
    </section>

    <section class="blk">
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

    <section v-if="isReturning" class="blk">
      <div class="lbl">next achievement</div>
      <div class="ach">
        <span class="ic">
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0zM7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3" />
          </svg>
        </span>
        <div>
          <b>{{ nextAchievement.title }}</b>
          <small>{{ nextAchievement.progressLabel }}</small>
        </div>
        <div
          class="pb"
          role="progressbar"
          :aria-valuenow="nextAchievement.current"
          aria-valuemin="0"
          :aria-valuemax="nextAchievement.target"
          :aria-label="`${nextAchievement.title} progress`"
        >
          <i :style="{ width: achievementWidth }" />
        </div>
      </div>
    </section>

    <p class="foot">
      sample data for illustration<br />
      <RouterLink to="/resources/about">About</RouterLink> ·
      <RouterLink to="/resources/docs">Docs</RouterLink> ·
      <RouterLink to="/resources/report">Report a puzzle</RouterLink>
    </p>
  </aside>
</template>

<style scoped>
.side {
  position: sticky;
  top: 84px;
  display: grid;
  gap: var(--s-6);
}

.blk .lbl {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--s-3);
}

.blk .lbl a {
  color: var(--ac);
  text-transform: none;
  letter-spacing: 0;
  font-size: var(--t-xs);
}

.blk .lbl a:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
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

.list .ct {
  display: grid;
  gap: 4px;
  padding: var(--s-3) var(--s-4);
}

.list .ct b {
  font-weight: 500;
  font-size: var(--t-sm);
}

.list .ct .meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.rank {
  padding-left: 0;
}

.rank li {
  display: grid;
  grid-template-columns: 28px 1fr auto;
  gap: var(--s-2);
  align-items: center;
  padding: 8px var(--s-4);
  font: 400 var(--t-sm) var(--f-mono);
}

.rank li b {
  color: var(--tx2);
  font-weight: 500;
}

.rank li span {
  font-variant-numeric: tabular-nums;
}

.rank li.me {
  background: var(--ac-soft);
}

.rank li.me b,
.rank li.me span {
  color: var(--ac);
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

.ach {
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  padding: var(--s-4);
  display: grid;
  grid-template-columns: 40px 1fr;
  gap: var(--s-3);
  align-items: center;
}

.ach .ic {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: var(--warn-soft);
  color: var(--warn);
  display: grid;
  place-items: center;
}

.ach b {
  font-weight: 500;
  font-size: var(--t-sm);
}

.ach small {
  display: block;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.ach .pb {
  grid-column: 1 / -1;
  height: 6px;
  border-radius: 3px;
  background: var(--s2);
  overflow: hidden;
}

.ach .pb i {
  display: block;
  height: 100%;
  background: var(--warn);
  border-radius: 3px;
}

.foot {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  line-height: 1.8;
}

.foot a:hover {
  color: var(--tx);
}

@media (max-width: 1160px) {
  .side.r {
    grid-column: 1 / -1;
    position: static;
    grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  }
}

@media (max-width: 820px) {
  .side {
    position: static;
  }
}
</style>
