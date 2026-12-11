<script setup>
import { computed } from 'vue'
import { splitMentions } from '../mentions'

const props = defineProps({
  content: { type: String, required: true },
})

const segments = computed(() => splitMentions(props.content))
</script>

<template>
  <template v-for="(segment, index) in segments" :key="index">
    <RouterLink v-if="segment.type === 'mention' && segment.kind === 'user'" class="mention" :to="`/user/${segment.id}`">@{{ segment.name }}</RouterLink>
    <span v-else-if="segment.type === 'mention'" class="mention">@{{ segment.name }}</span>
    <template v-else>{{ segment.text }}</template>
  </template>
</template>

<style scoped>
.mention {
  padding: 0 4px;
  border-radius: var(--r-sm);
  background: var(--ac-soft);
  color: var(--ac);
  font-weight: 500;
}

a.mention:hover {
  text-decoration: underline;
}
</style>
