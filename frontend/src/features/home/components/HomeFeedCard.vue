<script setup>
import PostCard from '../../../components/common/PostCard.vue'
import PrototypeCommunityCard from '../../community/components/PrototypeCommunityCard.vue'
import ContestCard from '../../contest/components/ContestCard.vue'
import PuzzleCard from '../../puzzle/components/PuzzleCard.vue'
import {
  toHomeCommunityCard,
  toHomeContestCard,
  toHomePostCard,
  toHomePuzzleCard,
} from '../homeCardMappers'

const props = defineProps({
  item: { type: Object, required: true },
  now: { type: Number, default: () => Date.now() },
  isJoined: { type: Boolean, default: false },
  followedUsers: { type: Object, default: () => ({}) },
})

const emit = defineEmits(['toggle-follow', 'toggle-join', 'comment'])

const puzzleProps = () => toHomePuzzleCard(props.item)
const postProps = () => toHomePostCard(props.item)
const contestProps = () => toHomeContestCard(props.item, props.now)
const communityProps = () => toHomeCommunityCard(props.item, props.isJoined)
</script>

<template>
  <PuzzleCard v-if="item.type === 'puzzle'" v-bind="puzzleProps()" />
  <PostCard
    v-else-if="item.type === 'post'"
    :post="postProps()"
    :community-name="item.communityName || item.comm || ''"
    :comment-count="Number(item.commentCount || postProps().commentCount || 0)"
    @comment="emit('comment', { ...postProps(), communityName: item.communityName || item.comm || '' })"
  />
  <ContestCard v-else-if="item.type === 'contest'" v-bind="contestProps()" />
  <PrototypeCommunityCard
    v-else-if="item.type === 'community'"
    v-bind="communityProps()"
    @toggle-join="emit('toggle-join', item.name)"
  />
  <article v-else-if="item.type === 'people'" class="people-card">
    <p class="people-card__label">people to follow</p>
    <ul class="people-card__list">
      <li v-for="person in item.people" :key="person.handle">
        <span class="people-card__avatar">{{ person.initials }}</span>
        <span class="people-card__who">
          <b>{{ person.handle }}</b>
          <small>{{ person.meta }}</small>
        </span>
        <button
          class="people-card__follow"
          :class="{ 'is-following': followedUsers[person.handle] }"
          type="button"
          :aria-pressed="Boolean(followedUsers[person.handle])"
          @click="emit('toggle-follow', person.handle)"
        >
          {{ followedUsers[person.handle] ? 'Following' : 'Follow' }}
        </button>
      </li>
    </ul>
  </article>
</template>

<style scoped>
.people-card {
  display: grid;
  gap: var(--s-3);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.people-card__label {
  font: 400 11px var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.people-card__list {
  display: grid;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.people-card__list li {
  display: flex;
  gap: var(--s-3);
  align-items: center;
  padding: var(--s-2) 0;
}

.people-card__list li + li {
  border-top: 1px solid var(--line);
}

.people-card__avatar {
  display: grid;
  flex: none;
  place-items: center;
  width: 32px;
  height: 32px;
  color: var(--tx);
  font: 500 11px var(--f-head);
  background: var(--s3);
  border-radius: 50%;
}

.people-card__who {
  display: grid;
  min-width: 0;
}

.people-card__who b {
  font: 500 var(--t-sm) var(--f-head);
}

.people-card__who small {
  overflow: hidden;
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.people-card__follow {
  height: 28px;
  margin-left: auto;
  padding: 0 var(--s-3);
  color: var(--ac-ink);
  font: 500 var(--t-xs) var(--f-head);
  background: var(--ac);
  border-radius: 999px;
}

.people-card__follow.is-following {
  color: var(--tx2);
  background: var(--s2);
}
</style>
