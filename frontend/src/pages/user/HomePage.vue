<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import CommunityCard from '../../features/community/components/CommunityCard.vue'
import HomeFeedCard from '../../features/home/components/HomeFeedCard.vue'
import HomeCarousel from '../../features/home/components/HomeCarousel.vue'
import HomeLeftRail from '../../features/home/components/HomeLeftRail.vue'
import HomeRightRail from '../../features/home/components/HomeRightRail.vue'
import RecommendationControls from '../../features/home/components/RecommendationControls.vue'
import RecommendationInspector from '../../features/home/components/RecommendationInspector.vue'
import {
  toCommunityFeedItem,
  toPeopleFeedItem,
  toPostFeedItem,
  toPuzzleFeedItem,
} from '../../features/home/recommendation/recommendationMappers'
import { useRecommendation } from '../../features/home/recommendation/useRecommendation'
import { useHomeFeed } from '../../features/home/useHomeFeed'
import { FEED_TABS } from '../../sample/sampleHomeData'
import { useAuthStore } from '../../stores/authStore'
import '../../features/home/homeTokens.css'

const authStore = useAuthStore()
const { filter, nowMs, startClock, setFilter } = useHomeFeed({ initialMode: 'returning' })

const recommendation = useRecommendation({ nowMs: nowMs.value })
const {
  profiles,
  activeSeed,
  profileId,
  activeProfile,
  groups,
  trace,
  requestNumber,
  exhausted,
  setProfile,
  setSeed,
  setNow,
  restart,
  nextBatch,
} = recommendation
const inspectorOpen = ref(false)
const greetRef = ref(null)
const tabRefs = ref([])

watch(nowMs, (value) => {
  setNow(value)
})

const displayName = computed(() => authStore.profile?.name || 'Khoa')
const puzzleItems = computed(() =>
  groups.value.puzzle.map((entry) => toPuzzleFeedItem(entry, nowMs.value)).filter(Boolean),
)
const postItems = computed(() =>
  groups.value.post.map((entry) => toPostFeedItem(entry, nowMs.value)).filter(Boolean),
)
const communityItems = computed(() =>
  groups.value.community.map((entry) => toCommunityFeedItem(entry)).filter(Boolean),
)
const peopleItem = computed(() => toPeopleFeedItem(groups.value.user))

const showPuzzles = computed(() => filter.value === 'all' || filter.value === 'puzzle')
const showPosts = computed(() => filter.value === 'all' || filter.value === 'post')
const showPeople = computed(() => filter.value === 'all' || filter.value === 'people')
const showCommunities = computed(() => filter.value === 'all' || filter.value === 'community')
const visibleSectionCount = computed(() => {
  let count = 0
  if (showPuzzles.value && puzzleItems.value.length) count += 1
  if (showPosts.value && postItems.value.length) count += 1
  if (showPeople.value && peopleItem.value) count += 1
  if (showCommunities.value && communityItems.value.length) count += 1
  return count
})

const visibleTabs = computed(() => FEED_TABS)
const greetingLead = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return 'Good morning'
  if (hour < 18) return 'Good afternoon'
  return 'Good evening'
})

const greetingSub = computed(
  () =>
    `${activeProfile.value.short} profile · seed ${activeSeed.value} · ${requestNumber.value === 0 ? 'starting session' : `batch ${requestNumber.value}`}.`,
)

function setTabRef(index, el) {
  if (el) {
    tabRefs.value[index] = el
  }
}

function handleTabKeydown(event, currentIndex) {
  if (event.key !== 'ArrowRight' && event.key !== 'ArrowLeft') return
  event.preventDefault()
  const count = visibleTabs.value.length
  const nextIndex = (currentIndex + (event.key === 'ArrowRight' ? 1 : -1) + count) % count
  setFilter(visibleTabs.value[nextIndex].key)
  nextTick(() => {
    tabRefs.value[nextIndex]?.focus()
  })
}

onMounted(() => {
  startClock()
})
</script>

<template>
  <div class="home-page">
    <UserNavbar />

    <div class="wrap">
      <HomeLeftRail />

      <main>
        <div class="hello">
          <h1 ref="greetRef" tabindex="-1">
            {{ greetingLead }}, <span>{{ displayName }}</span>
          </h1>
          <p>{{ greetingSub }}</p>
        </div>

        <div class="feed-wrap">
          <div class="ftabs" role="tablist" aria-label="Feed filter">
            <button
              v-for="(tab, index) in visibleTabs"
              :key="tab.key"
              :ref="(el) => setTabRef(index, el)"
              class="ftab"
              role="tab"
              type="button"
              :aria-selected="filter === tab.key"
              :tabindex="filter === tab.key ? 0 : -1"
              @click="setFilter(tab.key)"
              @keydown="handleTabKeydown($event, index)"
            >
              {{ tab.label }}
            </button>
          </div>

          <div class="feed" role="feed">
            <section v-if="showPuzzles && puzzleItems.length" class="feed-section">
              <div class="section-head">
                <h2>Recommended puzzles</h2>
                <span class="section-count">{{ puzzleItems.length }}</span>
              </div>
              <HomeFeedCard v-for="item in puzzleItems" :key="item.id" :item="item" />
            </section>

            <section v-if="showPosts && postItems.length" class="feed-section">
              <div class="section-head">
                <h2>Recommended posts</h2>
                <span class="section-count">{{ postItems.length }}</span>
              </div>
              <HomeFeedCard v-for="item in postItems" :key="item.id" :item="item" />
            </section>

            <section v-if="showPeople && peopleItem" class="feed-section">
              <div class="section-head">
                <h2>People to follow</h2>
                <span class="section-count">{{ peopleItem.people.length }}</span>
              </div>
              <HomeFeedCard :item="peopleItem" />
            </section>

            <section v-if="showCommunities && communityItems.length" class="feed-section">
              <div class="section-head">
                <h2>Communities for you</h2>
                <span class="section-count">{{ communityItems.length }}</span>
              </div>
              <HomeCarousel aria-label="Recommended communities">
                <CommunityCard
                  v-for="community in communityItems"
                  :key="community.id"
                  v-bind="community"
                />
              </HomeCarousel>
            </section>

            <p v-if="visibleSectionCount === 0" class="empty">
              This filter has no recommendation entries in the current batch.
            </p>
          </div>

          <RecommendationInspector v-if="inspectorOpen" :trace="trace" />
        </div>
      </main>

      <HomeRightRail
        :is-returning="true"
        :registered-contests="{}"
        :suggested-communities="[]"
        :joined-communities="{}"
      />
    </div>

    <RecommendationControls
      :profiles="profiles"
      :profile-id="profileId"
      :seed="activeSeed"
      :request-number="requestNumber"
      :exhausted="exhausted"
      :inspector-open="inspectorOpen"
      @profile-change="setProfile"
      @seed-change="setSeed"
      @new-session="restart"
      @next-batch="nextBatch"
      @toggle-inspector="inspectorOpen = !inspectorOpen"
    />
  </div>
</template>

<style scoped>
.wrap {
  max-width: var(--rail);
  margin: 0 auto;
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr) 300px;
  gap: var(--s-6);
  padding: var(--s-5) var(--s-5) var(--s-7);
  align-items: start;
}

.wrap.solo {
  grid-template-columns: minmax(0, 1fr);
  max-width: 720px;
}

.wrap.nol {
  grid-template-columns: minmax(0, 1fr) 300px;
  max-width: 1040px;
}

main {
  min-width: 0;
}

.hello {
  margin-bottom: var(--s-4);
}

.hello h1 {
  font: 600 var(--t-xxl) / 1.15 var(--f-head);
  letter-spacing: -0.025em;
}

.hello h1:focus {
  outline: none;
}

.hello h1 span {
  color: var(--ac);
}

.hello p {
  color: var(--tx2);
  font-size: var(--t-sm);
  margin-top: 2px;
}

.setupbar {
  display: flex;
  align-items: center;
  gap: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  padding: var(--s-3) var(--s-4);
  margin-bottom: var(--s-4);
  font-size: var(--t-sm);
}

.setup-txt {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  flex-wrap: wrap;
}

.setupbar .prog {
  display: inline-flex;
  gap: 4px;
}

.setupbar .prog i {
  width: 20px;
  height: 4px;
  border-radius: 2px;
  background: var(--s3);
}

.setupbar .prog i.on {
  background: var(--ac);
}

.setupbar .btn {
  margin-left: auto;
}

.ann {
  display: flex;
  gap: var(--s-3);
  align-items: flex-start;
  background: var(--ac-soft);
  border-radius: var(--r);
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  margin-bottom: var(--s-4);
}

.ann > svg {
  color: var(--ac);
  margin-top: 2px;
}

.ann b {
  font-weight: 600;
}

.ann .btn {
  margin: -4px -6px 0 auto;
}

.ftabs {
  display: flex;
  gap: 2px;
  border-bottom: 1px solid var(--line);
  margin-bottom: var(--s-4);
  overflow-x: auto;
  scrollbar-width: none;
}

.ftab {
  height: 38px;
  padding: 0 var(--s-3);
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx2);
  position: relative;
  white-space: nowrap;
  transition: color 0.15s;
}

.ftab:hover {
  color: var(--tx);
}

.ftab[aria-selected='true'] {
  color: var(--tx);
}

.ftab[aria-selected='true']::after {
  content: '';
  position: absolute;
  left: var(--s-2);
  right: var(--s-2);
  bottom: -1px;
  height: 2px;
  background: var(--ac);
}

.feed {
  display: grid;
  min-width: 0;
  gap: var(--s-6);
}

.feed-section {
  display: grid;
  min-width: 0;
  gap: var(--s-3);
}

.feed-section > * {
  min-width: 0;
  max-width: 100%;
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

.section-count {
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-mono);
  font-variant-numeric: tabular-nums;
}

.empty {
  text-align: center;
  color: var(--tx2);
  font-size: var(--t-sm);
  padding: var(--s-7) var(--s-4);
  border: 1px dashed var(--line2);
  border-radius: var(--r);
}

.prev {
  position: fixed;
  left: var(--s-4);
  bottom: var(--s-4);
  z-index: 45;
  display: flex;
  align-items: center;
  gap: 2px;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 999px;
  padding: 3px;
  box-shadow: var(--sh-pop);
  font: 400 var(--t-xs) var(--f-mono);
}

.prev span {
  padding: 0 var(--s-2) 0 var(--s-3);
  color: var(--tx2);
}

.prev button {
  height: 26px;
  padding: 0 var(--s-3);
  border-radius: 999px;
  color: var(--tx2);
}

.prev button:hover {
  color: var(--tx);
}

.prev button[aria-pressed='true'] {
  background: var(--ac-soft);
  color: var(--ac);
}

@media (max-width: 1160px) {
  .wrap {
    grid-template-columns: 220px minmax(0, 1fr);
  }
}

@media (max-width: 820px) {
  .wrap,
  .wrap.nol,
  .wrap.solo {
    grid-template-columns: 1fr;
    gap: var(--s-5);
    padding: var(--s-4) var(--s-4) var(--s-7);
  }
}

@media (max-width: 600px) {
  .prev span {
    display: none;
  }
}
</style>
