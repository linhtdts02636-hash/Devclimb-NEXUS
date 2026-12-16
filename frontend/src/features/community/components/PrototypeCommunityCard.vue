<script setup>
import { computed } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'

const props = defineProps({
  name: { type: String, required: true },
  imageUrl: { type: String, default: '' },
  abbr: { type: String, default: '' },
  meta: { type: String, default: '' },
  memberCount: { type: Number, default: null },
  isJoined: { type: Boolean, default: false },
  isOwner: { type: Boolean, default: false },
  isPublic: { type: Boolean, default: true },
  showJoin: { type: Boolean, default: true },
})

const emit = defineEmits(['toggle-join'])

const memberLabel = computed(() => {
  if (props.meta) return props.meta
  if (props.memberCount == null) return ''
  return `${props.memberCount} ${props.memberCount === 1 ? 'member' : 'members'}`
})
</script>

<template>
  <article class="community-card">
    <RouterLink class="community-card__main" :to="`/community/${name}`">
      <Avatar
        :src="imageUrl"
        :name="abbr || name"
        :size="44"
        :show-name="false"
        :clickable="false"
      />
      <span class="community-card__info">
        <b>{{ name }}</b>
        <small>{{ memberLabel }}</small>
      </span>
    </RouterLink>

    <div class="community-card__foot">
      <span v-if="isOwner" class="community-card__badge">owner</span>
      <span v-if="!isPublic" class="community-card__badge">private</span>
      <button
        v-if="showJoin"
        class="community-card__join"
        :class="{ 'is-joined': isJoined }"
        type="button"
        :aria-pressed="isJoined"
        @click="emit('toggle-join', name)"
      >
        {{ isJoined ? 'Joined' : 'Join' }}
      </button>
    </div>
  </article>
</template>

<style scoped>
.community-card {
  display: flex;
  flex-direction: column;
  gap: var(--s-3);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  transition: border-color 0.15s var(--ease);
}

.community-card:hover {
  border-color: var(--tx2);
}

.community-card__main {
  display: flex;
  gap: var(--s-3);
  align-items: center;
  min-width: 0;
}

.community-card__info {
  display: grid;
  min-width: 0;
}

.community-card__info b {
  overflow: hidden;
  font: 500 var(--t-sm) var(--f-head);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.community-card__info small {
  overflow: hidden;
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.community-card__foot {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  justify-content: flex-end;
  padding-top: var(--s-2);
  border-top: 1px solid var(--line);
}

.community-card__badge {
  margin-right: auto;
  padding: 1px var(--s-2);
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
  background: var(--s2);
  border-radius: 999px;
}

.community-card__join {
  height: 28px;
  padding: 0 var(--s-3);
  color: var(--ac-ink);
  font: 500 var(--t-xs) var(--f-head);
  background: var(--ac);
  border-radius: 999px;
  transition: filter 0.15s var(--ease);
}

.community-card__join:hover {
  filter: brightness(1.07);
}

.community-card__join.is-joined {
  color: var(--tx2);
  background: var(--s2);
}
</style>
