<script setup>
import {
  DIFFICULTY_LABELS,
  SAMPLE_CONTINUE_PUZZLE,
  SAMPLE_MY_COMMUNITIES,
  SAMPLE_STREAK_LEVELS,
  SAMPLE_STREAK_STATS,
} from '../../../sample/sampleHomeData'

// Cột trái của trang Home cho người dùng quay lại: puzzle đang làm dở, cộng đồng đã tham gia và chuỗi ngày giải bài.
const continuePuzzle = SAMPLE_CONTINUE_PUZZLE
const myCommunities = SAMPLE_MY_COMMUNITIES
const streakLevels = SAMPLE_STREAK_LEVELS
const streakStats = SAMPLE_STREAK_STATS
</script>

<template>
  <aside class="side l" aria-label="Your progress">
    <section class="blk">
      <div class="lbl">continue</div>
      <div class="cont">
        <span class="badge" :class="continuePuzzle.diff">
          {{ DIFFICULTY_LABELS[continuePuzzle.diff] }}
        </span>
        <h3>{{ continuePuzzle.title }}</h3>
        <div class="bar" aria-hidden="true">
          <i
            v-for="idx in continuePuzzle.totalTests"
            :key="idx"
            :class="idx <= continuePuzzle.passedTests ? 'on' : 'tle'"
          />
        </div>
        <p>{{ continuePuzzle.statusText }}</p>
        <RouterLink class="btn p" :to="continuePuzzle.to">Resume</RouterLink>
      </div>
    </section>

    <section class="blk mc">
      <div class="lbl">
        my communities
        <RouterLink to="/communities">all</RouterLink>
      </div>
      <ul class="mine">
        <li v-for="comm in myCommunities" :key="comm.name">
          <RouterLink :to="`/community/${comm.name}`">
            <span class="av sq sm">{{ comm.abbr }}</span>
            <span>{{ comm.name }}</span>
            <span
              v-if="comm.unread"
              class="n"
              :aria-label="`${comm.unread} new ${comm.unread === 1 ? 'post' : 'posts'}`"
            >
              {{ comm.unread }}
            </span>
          </RouterLink>
        </li>
      </ul>
    </section>

    <section class="blk st">
      <div class="lbl">last 4 weeks</div>
      <div
        class="streak"
        role="img"
        :aria-label="`Solved puzzles on ${streakStats.solvedDays} of the last ${streakStats.windowDays} days`"
      >
        <i v-for="(lvl, index) in streakLevels" :key="index" :data-l="lvl" />
      </div>
      <div class="streak-cap">
        <span>streak <b>{{ streakStats.currentStreak }} days</b></span>
        <span>best <b>{{ streakStats.bestStreak }}</b></span>
      </div>
    </section>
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

.cont {
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  padding: var(--s-4);
}

.cont h3 {
  font: 500 var(--t-lg) var(--f-head);
  margin: var(--s-1) 0 var(--s-2);
}

.cont .bar {
  display: grid;
  grid-template-columns: repeat(12, 1fr);
  gap: 3px;
  margin: var(--s-3) 0 var(--s-2);
}

.cont .bar i {
  height: 4px;
  border-radius: 2px;
  background: var(--s3);
}

.cont .bar i.on {
  background: var(--ok);
}

.cont .bar i.tle {
  background: var(--warn);
}

.cont p {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  margin-bottom: var(--s-3);
}

.cont .btn {
  width: 100%;
}

.mine {
  display: grid;
  gap: 2px;
  list-style: none;
  margin: 0;
  padding: 0;
}

.mine a {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  padding: 6px var(--s-2);
  border-radius: var(--r-sm);
  font-size: var(--t-sm);
  transition: background 0.15s;
}

.mine a:hover {
  background: var(--s2);
}

.mine .n {
  margin-left: auto;
  font: 400 11px var(--f-mono);
  color: var(--ac);
  background: var(--ac-soft);
  border-radius: 999px;
  padding: 0 6px;
}

.streak {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}

.streak i {
  aspect-ratio: 1;
  border-radius: 3px;
  background: var(--s2);
}

.streak i[data-l='1'] {
  background: color-mix(in srgb, var(--ac) 30%, var(--s2));
}

.streak i[data-l='2'] {
  background: color-mix(in srgb, var(--ac) 60%, var(--s2));
}

.streak i[data-l='3'] {
  background: var(--ac);
}

.streak-cap {
  display: flex;
  justify-content: space-between;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  margin-top: var(--s-2);
}

.streak-cap b {
  color: var(--tx);
  font-weight: 500;
}

@media (max-width: 820px) {
  .side {
    position: static;
  }
  .side.l {
    grid-template-columns: 1fr 1fr;
  }
  .side.l .blk.st {
    display: none;
  }
}

@media (max-width: 600px) {
  .side.l {
    grid-template-columns: 1fr;
  }
  .side.l .blk.mc {
    display: none;
  }
}
</style>
