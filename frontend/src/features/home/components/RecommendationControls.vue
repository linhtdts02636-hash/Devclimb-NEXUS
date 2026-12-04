<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  profiles: { type: Array, default: () => [] },
  profileId: { type: String, required: true },
  seed: { type: String, required: true },
  requestNumber: { type: Number, default: 0 },
  exhausted: { type: Boolean, default: false },
  inspectorOpen: { type: Boolean, default: false },
})

const emit = defineEmits(['profile-change', 'seed-change', 'new-session', 'next-batch', 'toggle-inspector'])

const seedDraft = ref(props.seed)

watch(
  () => props.seed,
  (seed) => {
    seedDraft.value = seed
  },
)

function applySeed() {
  emit('seed-change', seedDraft.value)
}
</script>

<template>
  <div class="rec-controls" role="group" aria-label="Recommendation prototype controls">
    <div class="rec-controls__row">
      <label class="rec-controls__field">
        <span>profile</span>
        <select :value="profileId" @change="emit('profile-change', $event.target.value)">
          <option v-for="profile in profiles" :key="profile.id" :value="profile.id">
            {{ profile.name }}
          </option>
        </select>
      </label>

      <label class="rec-controls__field rec-controls__seed">
        <span>seed</span>
        <input
          v-model="seedDraft"
          type="text"
          spellcheck="false"
          autocomplete="off"
          @keydown.enter.prevent="applySeed"
        />
      </label>

      <button class="rec-controls__button" type="button" @click="applySeed">Apply seed</button>
      <button class="rec-controls__button" type="button" @click="emit('new-session')">
        New session
      </button>
      <button
        class="rec-controls__button rec-controls__button--primary"
        type="button"
        :disabled="exhausted"
        @click="emit('next-batch')"
      >
        Next batch
      </button>
      <button
        class="rec-controls__button"
        type="button"
        :aria-pressed="inspectorOpen"
        @click="emit('toggle-inspector')"
      >
        Clear glass
      </button>
    </div>

    <div class="rec-controls__meta">
      <span>request {{ requestNumber }}</span>
      <span v-if="exhausted">session exhausted</span>
      <span v-else>weighted sample · no replacement</span>
    </div>
  </div>
</template>

<style scoped>
.rec-controls {
  position: fixed;
  left: var(--s-4);
  bottom: var(--s-4);
  z-index: 45;
  display: grid;
  gap: 6px;
  width: min(900px, calc(100vw - 32px));
  padding: 8px;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 14px;
  box-shadow: var(--sh-pop);
  font: 400 var(--t-xs) var(--f-mono);
}

.rec-controls__row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: flex-end;
}

.rec-controls__field {
  display: grid;
  gap: 2px;
  min-width: 0;
  color: var(--tx2);
}

.rec-controls__field span {
  padding-left: 2px;
  font-size: 10px;
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.rec-controls__field select,
.rec-controls__field input {
  height: 28px;
  min-width: 150px;
  padding: 0 8px;
  color: var(--tx);
  font: 400 var(--t-xs) var(--f-mono);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 7px;
}

.rec-controls__seed input {
  width: 170px;
}

.rec-controls__field select:focus-visible,
.rec-controls__field input:focus-visible,
.rec-controls__button:focus-visible {
  outline: 2px solid var(--ac);
  outline-offset: 1px;
}

.rec-controls__button {
  height: 28px;
  padding: 0 10px;
  color: var(--tx2);
  font: 500 var(--t-xs) var(--f-head);
  background: var(--s2);
  border: 1px solid transparent;
  border-radius: 7px;
}

.rec-controls__button:hover:not(:disabled) {
  color: var(--tx);
  background: var(--s3);
}

.rec-controls__button--primary {
  color: var(--ac-ink);
  background: var(--ac);
}

.rec-controls__button--primary:hover:not(:disabled) {
  color: var(--ac-ink);
  background: var(--ac);
  filter: brightness(1.07);
}

.rec-controls__button[aria-pressed='true'] {
  color: var(--ac);
  background: var(--ac-soft);
}

.rec-controls__button:disabled {
  opacity: 0.45;
}

.rec-controls__meta {
  display: flex;
  gap: 12px;
  justify-content: space-between;
  padding: 0 2px;
  color: var(--tx2);
  font-size: 10px;
}

@media (max-width: 600px) {
  .rec-controls {
    left: 8px;
    bottom: 8px;
    width: calc(100vw - 16px);
  }

  .rec-controls__field,
  .rec-controls__seed input {
    flex: 1;
    min-width: 120px;
    width: auto;
  }
}
</style>
