<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  achievements: { type: Array, default: () => [] },
})

const currentIndex = ref(0)

const currentAchievement = computed(() => {
  if (!props.achievements.length) return null
  const safeIndex = ((currentIndex.value % props.achievements.length) + props.achievements.length) % props.achievements.length
  return props.achievements[safeIndex]
})

function prev() {
  if (props.achievements.length <= 1) return
  currentIndex.value = (currentIndex.value - 1 + props.achievements.length) % props.achievements.length
}

function next() {
  if (props.achievements.length <= 1) return
  currentIndex.value = (currentIndex.value + 1) % props.achievements.length
}
</script>

<template>
  <section class="achievements-card">
    <header class="card-head">
      <div>
        <h2 class="card-title">Achievements</h2>
        <p v-if="achievements.length" class="card-sub">
          {{ currentIndex + 1 }} / {{ achievements.length }}
        </p>
      </div>
      <div v-if="achievements.length > 1" class="nav-btns">
        <button class="nav-btn" type="button" aria-label="Previous achievement" @click="prev">
          <svg class="ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
        </button>
        <button class="nav-btn" type="button" aria-label="Next achievement" @click="next">
          <svg class="ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6" /></svg>
        </button>
      </div>
    </header>

    <div v-if="currentAchievement" class="slide">
      <img class="badge-img" :src="currentAchievement.image" :alt="currentAchievement.name" />
      <div class="slide-body">
        <h3 class="badge-name">{{ currentAchievement.name }}</h3>
        <p v-if="currentAchievement.content" class="badge-content">{{ currentAchievement.content }}</p>
        <p class="badge-contest">{{ currentAchievement.contest }}</p>
        <p class="badge-date">{{ currentAchievement.date }}</p>
      </div>
      <div v-if="achievements.length > 1" class="dots" aria-label="Achievement slides">
        <button
          v-for="(item, index) in achievements"
          :key="item.id ?? index"
          type="button"
          class="dot-btn"
          :class="{ active: index === currentIndex }"
          :aria-label="`Show achievement ${index + 1}`"
          @click="currentIndex = index"
        ></button>
      </div>
    </div>

    <p v-else class="empty">No achievements earned yet.</p>
  </section>
</template>

<style scoped>
.achievements-card {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  padding-bottom: var(--s-3);
  border-bottom: 1px solid var(--line);
}

.card-title {
  font: 500 var(--t-md) / 1.2 var(--f-head);
  letter-spacing: -0.01em;
}

.card-sub {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.nav-btns {
  display: inline-flex;
  gap: var(--s-1);
}

.nav-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: var(--r-sm);
  background: var(--s2);
  border: 1px solid var(--line2);
  color: var(--tx2);
  transition: background 0.15s var(--ease), color 0.15s var(--ease);
}

.nav-btn:hover {
  background: var(--s3);
  color: var(--tx);
}

.ic {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.75;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.slide {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: var(--s-3);
  padding: var(--s-5) var(--s-3) var(--s-2);
}

.badge-img {
  width: min(100%, 200px);
  aspect-ratio: 1;
  height: auto;
  border-radius: var(--r-lg);
  object-fit: cover;
  flex: none;
  border: 1px solid var(--line2);
}

.slide-body {
  min-width: 0;
  width: 100%;
}

.badge-name {
  font: 500 var(--t-md) / 1.25 var(--f-head);
  color: var(--tx);
}

.badge-content {
  margin-top: 6px;
  font-size: var(--t-sm);
  color: var(--tx2);
  overflow-wrap: anywhere;
}

.badge-contest {
  margin-top: 4px;
  font-size: var(--t-sm);
  color: var(--tx2);
  overflow-wrap: anywhere;
}

.badge-date {
  margin-top: 4px;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx3);
}

.dots {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: var(--s-2);
}

.dot-btn {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--s3);
  transition: background 0.15s var(--ease), transform 0.15s var(--ease);
}

.dot-btn.active {
  background: var(--ac);
  transform: scale(1.25);
}

.empty {
  padding-top: var(--s-4);
  font-size: var(--t-sm);
  color: var(--tx2);
}
</style>
