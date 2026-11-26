<script setup>
import { onMounted, ref, watch } from 'vue'
import { fetchMyWarnings } from '../communityApi'
import { formatFullDate } from '../../../composables/useRelativeTime'

const props = defineProps({
  communityName: { type: String, required: true },
})

const warnings = ref([])

// Lỗi tải chỉ làm khối này ẩn đi, không đáng chặn cả trang cộng đồng.
async function load() {
  try {
    warnings.value = await fetchMyWarnings(props.communityName)
  } catch {
    warnings.value = []
  }
}

onMounted(load)
watch(() => props.communityName, load)
</script>

<template>
  <section v-if="warnings.length" class="my-warnings" aria-labelledby="my-warnings-heading">
    <h2 id="my-warnings-heading">Your warnings in this community</h2>
    <ul>
      <li v-for="warning in warnings" :key="warning.id">
        <p class="my-warnings__reason">{{ warning.content }}</p>
        <p class="my-warnings__meta">
          Warned by <strong>{{ warning.warnerName || 'a moderator' }}</strong>
          <template v-if="warning.postTitle"> for the post <q>{{ warning.postTitle }}</q></template>
          · expires {{ formatFullDate(warning.endDate) }}
        </p>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.my-warnings {
  margin-bottom: var(--s-4);
  padding: var(--s-4);
  border: 1px solid var(--bad);
  border-radius: var(--r);
  background: var(--s1);
}

.my-warnings h2 {
  margin-bottom: var(--s-3);
  font: 600 var(--t-md) var(--f-head);
  color: var(--bad);
}

.my-warnings ul {
  display: grid;
  gap: var(--s-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.my-warnings__reason {
  overflow-wrap: anywhere;
}

.my-warnings__meta {
  margin-top: 2px;
  font-size: var(--t-sm);
  color: var(--tx2);
  overflow-wrap: anywhere;
}
</style>
