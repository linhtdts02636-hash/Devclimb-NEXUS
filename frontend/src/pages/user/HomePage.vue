<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import AppToast from '../../components/common/AppToast.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { useToast } from '../../composables/useToast'
import HomeFeedCard from '../../features/home/components/HomeFeedCard.vue'
import HomeLeftRail from '../../features/home/components/HomeLeftRail.vue'
import HomeRightRail from '../../features/home/components/HomeRightRail.vue'
import OnboardingCard from '../../features/home/components/OnboardingCard.vue'
import { useHomeFeed } from '../../features/home/useHomeFeed'
import { FEED_TABS, SAMPLE_ANNOUNCEMENT } from '../../sample/sampleHomeData'
import { useAuthStore } from '../../stores/authStore'
import '../../features/home/homeTokens.css'

const authStore = useAuthStore()
const { visible: toastVisible, message: toastMessage, actionLabel: toastAction, showToast, triggerAction } = useToast()

const {
  mode,
  filter,
  isLoadingMore,
  announcementVisible,
  onboarding,
  whyOpen,
  hiddenItems,
  likedItems,
  savedItems,
  registeredContests,
  followedUsers,
  joinedCommunities,
  suggestedCommunities,
  isOnboardingActive,
  completedStepsCount,
  showSetupBar,
  selectedLanguageLabels,
  selectedLevelLabel,
  joinedCommunityNames,
  visibleItems,
  hasMoreItems,
  startClock,
  setMode,
  setFilter,
  loadMore,
  toggleWhy,
  toggleSave,
  toggleLike,
  toggleRegister,
  toggleFollow,
  hideItem,
  undoHide,
  toggleJoinCommunity,
  dismissAnnouncement,
  toggleOnboardingLanguage,
  setOnboardingLevel,
  completeOnboardingStep,
  editOnboardingStep,
  finishOnboardingLater,
  resumeOnboarding,
  getCountdownParts,
} = useHomeFeed({ onNotify: showToast })

const greetRef = ref(null)
const tabRefs = ref([])

const displayName = computed(() => authStore.profile?.name || 'Khoa')
const isReturning = computed(() => mode.value === 'returning')

const visibleTabs = computed(() =>
  FEED_TABS.filter((tab) => !(mode.value === 'new' && tab.key === 'people')),
)

const greetingLead = computed(() => {
  if (mode.value === 'new') {
    return isOnboardingActive.value ? 'Welcome to DevClimb' : 'Welcome'
  }
  const hour = new Date().getHours()
  if (hour < 12) return 'Good morning'
  if (hour < 18) return 'Good afternoon'
  return 'Good evening'
})

const greetingSub = computed(() => {
  if (isReturning.value) {
    return 'Picked for you from your solves, your communities and what is coming up.'
  }
  if (isOnboardingActive.value) {
    return 'Three quick steps, about two minutes. You can skip any of them.'
  }
  if (selectedLanguageLabels.value.length) {
    return `Based on ${selectedLanguageLabels.value.join(', ')} · ${selectedLevelLabel.value}. Your feed learns from what you solve.`
  }
  return 'A gentle start. Your feed learns from what you solve.'
})

const layoutClass = computed(() => {
  if (isOnboardingActive.value) return 'solo'
  if (mode.value === 'new') return 'nol'
  return ''
})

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

function handleSkipOnboarding() {
  finishOnboardingLater()
  nextTick(() => {
    greetRef.value?.focus()
  })
}

function handleDismissAnnouncement() {
  dismissAnnouncement()
  const activeIdx = visibleTabs.value.findIndex((t) => t.key === filter.value)
  nextTick(() => {
    tabRefs.value[Math.max(0, activeIdx)]?.focus()
  })
}

onMounted(() => {
  startClock()
})
</script>

<template>
  <div class="home-page" :data-mode="mode">
    <UserNavbar />

    <div class="wrap" :class="layoutClass">
      <!-- Cột trái chỉ hiển thị với người dùng quay lại -->
      <HomeLeftRail v-if="isReturning" />

      <!-- Cột giữa: Lời chào + Onboarding hoặc Feed gợi ý -->
      <main>
        <div class="hello">
          <h1 ref="greetRef" tabindex="-1">
            {{ greetingLead }}, <span>{{ displayName }}</span>
          </h1>
          <p>{{ greetingSub }}</p>
        </div>

        <OnboardingCard
          v-if="isOnboardingActive"
          :onboarding="onboarding"
          :completed-count="completedStepsCount"
          :selected-language-labels="selectedLanguageLabels"
          :selected-level-label="selectedLevelLabel"
          :suggested-communities="suggestedCommunities"
          :joined-communities="joinedCommunities"
          :joined-community-names="joinedCommunityNames"
          @toggle-language="toggleOnboardingLanguage"
          @set-level="setOnboardingLevel"
          @complete-step="completeOnboardingStep"
          @edit-step="editOnboardingStep"
          @toggle-join="toggleJoinCommunity"
          @skip="handleSkipOnboarding"
        />

        <div v-else class="feed-wrap">
          <!-- Thanh nhắc hoàn tất setup khi người dùng mới đã bỏ qua -->
          <div v-if="showSetupBar" class="setupbar">
            <span class="setup-txt">
              Finish setting up · {{ completedStepsCount }} of 3 done
              <span class="prog" role="img" :aria-label="`${completedStepsCount} of 3 steps done`">
                <i v-for="n in 3" :key="n" :class="{ on: onboarding[`d${n}`] }" />
              </span>
            </span>
            <button class="btn sm" type="button" @click="resumeOnboarding">Continue setup</button>
          </div>

          <!-- Thông báo nền tảng cho người dùng quay lại -->
          <div v-if="isReturning && announcementVisible" class="ann" role="note">
            <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
              <path d="M3 11v2a1 1 0 0 0 1 1h2l5 4V6L6 10H4a1 1 0 0 0-1 1zM16 8a5 5 0 0 1 0 8" />
            </svg>
            <div>
              <b>{{ SAMPLE_ANNOUNCEMENT.title }}</b> {{ SAMPLE_ANNOUNCEMENT.body }}
            </div>
            <button
              class="btn ghost icon"
              type="button"
              aria-label="Dismiss announcement"
              @click="handleDismissAnnouncement"
            >
              <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
                <path d="M6 6l12 12M18 6 6 18" />
              </svg>
            </button>
          </div>

          <!-- Thanh tab lọc feed theo chủ đề -->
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

          <!-- Danh sách thẻ feed -->
          <div class="feed" role="feed" :aria-busy="isLoadingMore">
            <template v-if="visibleItems.length">
              <HomeFeedCard
                v-for="item in visibleItems"
                :key="item.id"
                :item="item"
                :is-hidden="Boolean(hiddenItems[item.id])"
                :is-why-open="Boolean(whyOpen[item.id])"
                :is-saved="Boolean(savedItems[item.id])"
                :is-liked="Boolean(likedItems[item.id])"
                :is-registered="Boolean(registeredContests[item.id])"
                :followed-users="followedUsers"
                :countdown-parts="item.type === 'contest' ? getCountdownParts(item.starts) : []"
                @toggle-why="toggleWhy"
                @toggle-save="toggleSave"
                @toggle-like="toggleLike"
                @toggle-register="toggleRegister"
                @toggle-follow="toggleFollow"
                @hide="hideItem"
                @undo-hide="undoHide"
              />
            </template>
            <p v-else class="empty">
              Nothing here yet. Solve a few puzzles or join a community and this tab fills up.
            </p>

            <!-- Skeleton khi đang tải thêm -->
            <div v-if="isLoadingMore" class="skel" aria-hidden="true">
              <i style="width: 30%" />
              <i style="width: 70%" />
              <i style="width: 55%" />
            </div>
          </div>

          <div v-if="hasMoreItems" class="more">
            <button class="btn" type="button" :disabled="isLoadingMore" @click="loadMore">
              Show more
            </button>
          </div>
        </div>
      </main>

      <!-- Cột phải ẩn khi đang trong thẻ onboarding -->
      <HomeRightRail
        v-if="!isOnboardingActive"
        :is-returning="isReturning"
        :registered-contests="registeredContests"
        :suggested-communities="suggestedCommunities"
        :joined-communities="joinedCommunities"
        @toggle-join="toggleJoinCommunity"
      />
    </div>

    <!-- Bộ chuyển xem trước 2 trạng thái (New user / Returning) -->
    <div class="prev" role="group" aria-label="Design preview: who is viewing">
      <span>preview as</span>
      <button type="button" :aria-pressed="mode === 'new'" @click="setMode('new')">New user</button>
      <button type="button" :aria-pressed="mode === 'returning'" @click="setMode('returning')">
        Returning
      </button>
    </div>

    <AppToast
      :visible="toastVisible"
      :message="toastMessage"
      :action-label="toastAction"
      @action="triggerAction"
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
  gap: var(--s-3);
}

.skel {
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
  padding: var(--s-4) var(--s-5);
  display: grid;
  gap: 10px;
}

.skel i {
  display: block;
  height: 10px;
  border-radius: 5px;
  background: linear-gradient(90deg, var(--s2), var(--s3), var(--s2));
  background-size: 200% 100%;
  animation: sh 1.2s linear infinite;
}

@keyframes sh {
  to {
    background-position: -200% 0;
  }
}

.more {
  display: flex;
  justify-content: center;
  margin-top: var(--s-4);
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
