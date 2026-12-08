<script setup>
import { computed, ref } from 'vue'

// 10 câu chào ngắn hiển thị ngẫu nhiên mỗi lần tải trang Home.
const DEFAULT_GREETING_MESSAGES = [
  'Pick up a puzzle and keep your momentum going.',
  'One clean solution at a time.',
  'Explore new puzzles and community discussions today.',
  'Sharpen your algorithms with a quick warm-up.',
  'See what your communities are solving right now.',
  'Small daily reps build lasting intuition.',
  'Ready for a fresh puzzle or a community read?',
  'Check out upcoming contests and trending tags.',
  'Every edge case caught makes the next one easier.',
  'Jump back in whenever you are ready.',
]

const props = defineProps({
  displayName: { type: String, default: 'Khoa' },
  messages: { type: Array, default: null },
})

const greetingLead = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return 'Good morning'
  if (hour < 18) return 'Good afternoon'
  return 'Good evening'
})

// Chọn ngẫu nhiên một thông điệp từ danh sách khi component được khởi tạo.
const messagePool = props.messages ?? DEFAULT_GREETING_MESSAGES
const selectedMessage = ref(
  messagePool.length
    ? messagePool[Math.floor(Math.random() * messagePool.length)]
    : '',
)
</script>

<template>
  <header class="hello">
    <h1>
      {{ greetingLead }}, <span>{{ displayName }}</span>
    </h1>
    <p v-if="selectedMessage">{{ selectedMessage }}</p>
  </header>
</template>

<style scoped>
.hello {
  margin-bottom: var(--s-4);
}

.hello h1 {
  margin: 0;
  font: 600 26px / 1.15 var(--f-head);
  letter-spacing: -0.025em;
}

.hello h1 span {
  color: var(--ac);
}

.hello p {
  margin: 4px 0 0;
  color: var(--tx2);
  font-size: var(--t-sm);
}
</style>
