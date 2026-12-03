<script setup>
import { computed } from 'vue'
import { DIFFICULTY_LABELS } from '../../../sample/sampleHomeData'
import WhyThisBreakdown from './WhyThisBreakdown.vue'

// Thẻ hiển thị một mục trong feed (puzzle, bài viết, cuộc thi hoặc gợi ý người dùng).
const props = defineProps({
  item: { type: Object, required: true },
  isHidden: { type: Boolean, default: false },
  isWhyOpen: { type: Boolean, default: false },
  isSaved: { type: Boolean, default: false },
  isLiked: { type: Boolean, default: false },
  isRegistered: { type: Boolean, default: false },
  followedUsers: { type: Object, default: () => ({}) },
  countdownParts: { type: Array, default: () => [] },
})

const emit = defineEmits([
  'toggle-why',
  'toggle-save',
  'toggle-like',
  'toggle-register',
  'toggle-follow',
  'hide',
  'undo-hide',
])

const likeCount = computed(() => (props.item.likes || 0) + (props.isLiked ? 1 : 0))
const registeredCount = computed(() => (props.item.reg || 0) + (props.isRegistered ? 1 : 0))

const headerIcon = computed(() => {
  if (props.item.type === 'puzzle') return 'code'
  if (props.item.type === 'post') return 'chat'
  if (props.item.type === 'contest') return 'cup'
  return 'user'
})

const headerLabel = computed(() => {
  if (props.item.type === 'puzzle') return 'recommended puzzle'
  if (props.item.type === 'post') return `${props.item.comm} ${props.item.chan}`
  if (props.item.type === 'contest') return `contest · ${props.item.comm}`
  return 'people to follow'
})
</script>

<template>
  <!-- Trạng thái đã ẩn thẻ kèm nút Undo -->
  <div v-if="isHidden" class="gone" :data-id="item.id">
    <span>Hidden. You will see less like this.</span>
    <button class="btn sm" type="button" @click="emit('undo-hide', item.id)">Undo</button>
  </div>

  <article v-else class="item" :data-id="item.id" :aria-labelledby="`h-${item.id}`">
    <!-- Dòng tiêu đề phân loại + nút Why this? -->
    <div class="k">
      <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
        <path v-if="headerIcon === 'code'" d="m8 8-4 4 4 4M16 8l4 4-4 4" />
        <path
          v-else-if="headerIcon === 'chat'"
          d="M21 12a8 8 0 0 1-12 7l-5 1 1-4a8 8 0 1 1 16-4z"
        />
        <path
          v-else-if="headerIcon === 'cup'"
          d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0zM7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3"
        />
        <template v-else>
          <circle cx="12" cy="8" r="4" />
          <path d="M4 21a8 8 0 0 1 16 0" />
        </template>
      </svg>
      <span>{{ headerLabel }}</span>
      <span class="why">
        <button
          class="whyb"
          type="button"
          :aria-expanded="isWhyOpen"
          :aria-controls="`sc-${item.id}`"
          @click="emit('toggle-why', item.id)"
        >
          Why this?
        </button>
      </span>
    </div>

    <WhyThisBreakdown
      v-if="isWhyOpen"
      :item-id="item.id"
      :score="item.score"
      :reason="item.reason"
    />

    <!-- Loại 1: Thẻ Puzzle -->
    <template v-if="item.type === 'puzzle'">
      <h3 :id="`h-${item.id}`">
        <RouterLink :to="`/puzzle/${item.puzzleId || 1}`">{{ item.title }}</RouterLink>
      </h3>
      <div class="row">
        <span class="badge" :class="item.diff">{{ DIFFICULTY_LABELS[item.diff] }}</span>
        <span v-for="tag in item.tags" :key="tag" class="badge">{{ tag }}</span>
        <span class="meta">{{ item.acc }} acceptance</span>
      </div>
      <div v-if="item.fcount" class="who">
        <span class="stack">
          <span v-for="friend in item.friends" :key="friend" class="av sm">{{ friend }}</span>
        </span>
        <span>{{ item.fcount }} people you follow solved this</span>
      </div>
      <div class="acts">
        <RouterLink class="btn sm p" :to="`/puzzle/${item.puzzleId || 1}`">Solve</RouterLink>
        <span class="sp" />
        <button
          class="btn ghost icon tog"
          type="button"
          :aria-pressed="isSaved"
          aria-label="Save"
          @click="emit('toggle-save', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 3h12v18l-6-4-6 4z" />
          </svg>
        </button>
        <button
          class="btn ghost icon"
          type="button"
          aria-label="Not interested"
          @click="emit('hide', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 6l12 12M18 6 6 18" />
          </svg>
        </button>
      </div>
    </template>

    <!-- Loại 2: Thẻ Bài viết cộng đồng -->
    <template v-else-if="item.type === 'post'">
      <div class="who">
        <span class="av sm">{{ item.author.slice(0, 2).toUpperCase() }}</span>
        <b>{{ item.author }}</b>
        <span>{{ item.ago }} ago</span>
      </div>
      <h3 :id="`h-${item.id}`">
        <RouterLink :to="`/community/${item.comm}`">{{ item.title }}</RouterLink>
      </h3>
      <p>{{ item.body }}</p>
      <div v-if="item.codeTokens" class="snip">
        <div v-for="(line, lineIdx) in item.codeTokens" :key="lineIdx">
          <template v-for="(tok, tokIdx) in line" :key="tokIdx">
            <span v-if="tok.kind" :class="tok.kind">{{ tok.text }}</span>
            <template v-else>{{ tok.text }}</template>
          </template>
        </div>
      </div>
      <div class="row">
        <span v-for="tag in item.tags" :key="tag" class="badge">{{ tag }}</span>
      </div>
      <div class="acts">
        <button
          class="btn ghost sm tog"
          type="button"
          :aria-pressed="isLiked"
          :aria-label="`Upvote, ${likeCount} votes`"
          @click="emit('toggle-like', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="m6 15 6-6 6 6" />
          </svg>
          <span class="c">{{ likeCount }}</span>
        </button>
        <RouterLink
          class="btn ghost sm"
          :to="`/community/${item.comm}`"
          :aria-label="`${item.comments} comments`"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M21 12a8 8 0 0 1-12 7l-5 1 1-4a8 8 0 1 1 16-4z" />
          </svg>
          <span class="c">{{ item.comments }}</span>
        </RouterLink>
        <span class="sp" />
        <button
          class="btn ghost icon tog"
          type="button"
          :aria-pressed="isSaved"
          aria-label="Save"
          @click="emit('toggle-save', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 3h12v18l-6-4-6 4z" />
          </svg>
        </button>
        <button
          class="btn ghost icon"
          type="button"
          aria-label="Not interested"
          @click="emit('hide', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 6l12 12M18 6 6 18" />
          </svg>
        </button>
      </div>
    </template>

    <!-- Loại 3: Thẻ Cuộc thi -->
    <template v-else-if="item.type === 'contest'">
      <h3 :id="`h-${item.id}`">{{ item.title }}</h3>
      <div class="cdown" role="timer" aria-label="Time until start">
        <div v-for="part in countdownParts" :key="part.label">
          <b>{{ part.value }}</b>
          <small>{{ part.label }}</small>
        </div>
      </div>
      <p class="meta">
        {{ item.dur }} · {{ item.puzzlesCount }} puzzles · {{ registeredCount }} registered
      </p>
      <div class="acts">
        <button
          class="btn sm"
          :class="{ p: !isRegistered }"
          type="button"
          :aria-pressed="isRegistered"
          @click="emit('toggle-register', item.id)"
        >
          <svg v-if="isRegistered" class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="m5 12 5 5 9-11" />
          </svg>
          {{ isRegistered ? 'Registered' : 'Register' }}
        </button>
        <span class="sp" />
        <button
          class="btn ghost icon tog"
          type="button"
          :aria-pressed="isSaved"
          aria-label="Save"
          @click="emit('toggle-save', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 3h12v18l-6-4-6 4z" />
          </svg>
        </button>
        <button
          class="btn ghost icon"
          type="button"
          aria-label="Not interested"
          @click="emit('hide', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 6l12 12M18 6 6 18" />
          </svg>
        </button>
      </div>
    </template>

    <!-- Loại 4: Thẻ Gợi ý người dùng -->
    <template v-else-if="item.type === 'people'">
      <h3 :id="`h-${item.id}`" class="sr">People to follow</h3>
      <div class="ppl">
        <div v-for="person in item.people" :key="person.handle">
          <span class="av">{{ person.initials }}</span>
          <b>{{ person.handle }}</b>
          <small>{{ person.meta }}</small>
          <button
            class="btn sm"
            :class="{ p: !followedUsers[person.handle] }"
            type="button"
            :aria-pressed="Boolean(followedUsers[person.handle])"
            @click="emit('toggle-follow', person.handle)"
          >
            {{ followedUsers[person.handle] ? 'Following' : 'Follow' }}
          </button>
        </div>
      </div>
      <div class="acts">
        <span class="sp" />
        <button
          class="btn ghost icon tog"
          type="button"
          :aria-pressed="isSaved"
          aria-label="Save"
          @click="emit('toggle-save', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 3h12v18l-6-4-6 4z" />
          </svg>
        </button>
        <button
          class="btn ghost icon"
          type="button"
          aria-label="Not interested"
          @click="emit('hide', item.id)"
        >
          <svg class="i" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 6l12 12M18 6 6 18" />
          </svg>
        </button>
      </div>
    </template>
  </article>
</template>

<style scoped>
.item {
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  padding: var(--s-4) var(--s-5);
  display: grid;
  gap: var(--s-3);
}

.item .k {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  min-width: 0;
}

.item .k svg {
  width: 14px;
  height: 14px;
}

.item .k .why {
  margin-left: auto;
}

.item h3 {
  font: 500 var(--t-lg) / 1.35 var(--f-head);
  letter-spacing: -0.01em;
}

.item h3 a:hover {
  color: var(--ac);
}

.item p {
  color: var(--tx2);
  font-size: var(--t-sm);
  max-width: 64ch;
}

.item .row {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  flex-wrap: wrap;
}

.item .meta {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.item .acts {
  display: flex;
  align-items: center;
  gap: 2px;
  margin: 0 calc(-1 * var(--s-2)) calc(-1 * var(--s-1)) 0;
}

.item .acts .sp {
  flex: 1;
}

.item .acts .btn .c {
  font: 400 var(--t-xs) var(--f-mono);
  font-variant-numeric: tabular-nums;
}

.who {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  font-size: var(--t-sm);
  min-width: 0;
}

.who b {
  font-weight: 500;
}

.who span {
  color: var(--tx2);
}

.stack {
  display: flex;
}

.stack .av {
  margin-left: -6px;
  box-shadow: 0 0 0 2px var(--s1);
}

.stack .av:first-child {
  margin-left: 0;
}

.snip {
  background: var(--code-bg);
  color: var(--code-tx);
  border-radius: var(--r-sm);
  padding: var(--s-3) var(--s-4);
  font: 400 12px / 1.7 var(--f-mono);
  overflow-x: auto;
  white-space: pre;
}

.snip .k {
  color: var(--syn-k);
  display: inline;
  font: inherit;
}

.snip .c {
  color: var(--syn-c);
}

.cdown {
  display: flex;
  gap: var(--s-2);
}

.cdown div {
  background: var(--s2);
  border-radius: var(--r-sm);
  padding: var(--s-2) var(--s-3);
  min-width: 56px;
  text-align: center;
}

.cdown b {
  display: block;
  font: 500 var(--t-xl) / 1.1 var(--f-mono);
  font-variant-numeric: tabular-nums;
}

.cdown small {
  font: 400 11px var(--f-mono);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.whyb {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  padding: 2px var(--s-2);
  border-radius: 999px;
  border: 1px solid var(--line2);
  transition: color 0.15s, border-color 0.15s;
}

.whyb:hover {
  color: var(--tx);
  border-color: var(--tx3);
}

.whyb[aria-expanded='true'] {
  color: var(--ac);
  border-color: var(--ac);
}

.ppl {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--s-2);
}

.ppl > div {
  border: 1px solid var(--line);
  border-radius: var(--r-sm);
  padding: var(--s-3);
  display: grid;
  justify-items: center;
  gap: 6px;
  text-align: center;
}

.ppl .av {
  width: 36px;
  height: 36px;
}

.ppl b {
  font-weight: 500;
  font-size: var(--t-sm);
}

.ppl small {
  font: 400 11px var(--f-mono);
  color: var(--tx2);
}

.gone {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: var(--s-3) var(--s-5);
  border: 1px dashed var(--line2);
  border-radius: var(--r);
  font-size: var(--t-sm);
  color: var(--tx2);
}

@media (max-width: 820px) {
  .ppl {
    grid-template-columns: 1fr 1fr;
  }
  .ppl > div:nth-child(3) {
    display: none;
  }
}

@media (max-width: 600px) {
  .item {
    padding: var(--s-4);
  }
}
</style>
