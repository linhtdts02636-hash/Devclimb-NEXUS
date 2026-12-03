<script setup>
import { computed, nextTick, ref } from 'vue'
import { ONBOARDING_LANGUAGES, ONBOARDING_LEVELS } from '../../../sample/sampleHomeData'

// Thẻ hướng dẫn 3 bước cho người dùng mới: chọn ngôn ngữ, tham gia cộng đồng, giải puzzle đầu tiên.
const props = defineProps({
  onboarding: { type: Object, required: true },
  completedCount: { type: Number, default: 0 },
  selectedLanguageLabels: { type: Array, default: () => [] },
  selectedLevelLabel: { type: String, default: 'just starting' },
  suggestedCommunities: { type: Array, default: () => [] },
  joinedCommunities: { type: Object, default: () => ({}) },
  joinedCommunityNames: { type: Array, default: () => [] },
})

const emit = defineEmits([
  'toggle-language',
  'set-level',
  'complete-step',
  'edit-step',
  'toggle-join',
  'skip',
])

const stepTitleRefs = ref({})

function setStepTitleRef(stepNum, el) {
  if (el) {
    stepTitleRefs.value[stepNum] = el
  }
}

async function focusStep(stepNum) {
  await nextTick()
  stepTitleRefs.value[stepNum]?.focus()
}

function handleNext(stepNum) {
  emit('complete-step', stepNum)
  if (stepNum < 3) {
    focusStep(stepNum + 1)
  }
}

function handleEdit(stepNum) {
  emit('edit-step', stepNum)
  focusStep(stepNum)
}

const step1Summary = computed(() =>
  props.selectedLanguageLabels.length
    ? `${props.selectedLanguageLabels.join(', ')} · ${props.selectedLevelLabel}`
    : '',
)

const step2Summary = computed(() => {
  if (props.joinedCommunityNames.length) return props.joinedCommunityNames.join(', ')
  return props.onboarding.d2 ? 'Skipped for now' : 'Optional'
})
</script>

<template>
  <section class="onb" aria-label="Getting started">
    <div class="oh">
      <span class="lbl">Setup · step {{ onboarding.step }} of 3</span>
      <span class="prog" role="img" :aria-label="`${completedCount} of 3 steps done`">
        <i v-for="n in 3" :key="n" :class="{ on: onboarding[`d${n}`] }" />
      </span>
      <button class="btn ghost sm" type="button" @click="emit('skip')">Skip setup</button>
    </div>

    <h2 class="sr">Getting started</h2>

    <ol class="steps">
      <!-- Bước 1: Chọn ngôn ngữ và kinh nghiệm -->
      <li
        class="stp"
        :class="onboarding.step === 1 ? 'cur' : onboarding.d1 ? 'done' : 'todo'"
        :aria-current="onboarding.step === 1 ? 'step' : undefined"
      >
        <div class="h">
          <span class="no">
            <svg v-if="onboarding.d1 && onboarding.step !== 1" class="i" viewBox="0 0 24 24" aria-hidden="true">
              <path d="m5 12 5 5 9-11" />
            </svg>
            <template v-else>1</template>
          </span>
          <div>
            <div :ref="(el) => setStepTitleRef(1, el)" class="t" tabindex="-1">
              Pick your languages
            </div>
            <div v-if="onboarding.step !== 1 && step1Summary" class="s">{{ step1Summary }}</div>
          </div>
          <button
            v-if="onboarding.d1 && onboarding.step !== 1"
            class="btn ghost sm"
            type="button"
            aria-label="Edit step 1: Pick your languages"
            @click="handleEdit(1)"
          >
            Edit
          </button>
        </div>

        <div v-if="onboarding.step === 1" class="body">
          <p class="hint">Pick the ones you want to practice. You can change this any time.</p>
          <div class="chipsb" role="group" aria-label="Languages">
            <label v-for="lang in ONBOARDING_LANGUAGES" :key="lang.id" class="chipb">
              <input
                type="checkbox"
                name="lang"
                :value="lang.id"
                :checked="onboarding.langs.includes(lang.id)"
                @change="emit('toggle-language', lang.id)"
              />
              <span>{{ lang.label }}</span>
            </label>
          </div>

          <fieldset class="lvl">
            <legend>How much have you coded?</legend>
            <div class="opts">
              <label v-for="lvl in ONBOARDING_LEVELS" :key="lvl.id" class="seg">
                <input
                  type="radio"
                  name="lvl"
                  :value="lvl.id"
                  :checked="onboarding.level === lvl.id"
                  @change="emit('set-level', lvl.id)"
                />
                <span>{{ lvl.label }}</span>
              </label>
            </div>
          </fieldset>

          <div class="nav">
            <button
              class="btn p"
              type="button"
              aria-describedby="h1hint"
              :disabled="onboarding.langs.length === 0"
              @click="handleNext(1)"
            >
              Continue
            </button>
            <span id="h1hint" class="hint">
              {{ onboarding.langs.length ? '' : 'Pick at least one language to continue.' }}
            </span>
          </div>
        </div>
      </li>

      <!-- Bước 2: Tham gia cộng đồng -->
      <li
        class="stp"
        :class="onboarding.step === 2 ? 'cur' : onboarding.d2 ? 'done' : 'todo'"
        :aria-current="onboarding.step === 2 ? 'step' : undefined"
      >
        <div class="h">
          <span class="no">
            <svg v-if="onboarding.d2 && onboarding.step !== 2" class="i" viewBox="0 0 24 24" aria-hidden="true">
              <path d="m5 12 5 5 9-11" />
            </svg>
            <template v-else>2</template>
          </span>
          <div>
            <div :ref="(el) => setStepTitleRef(2, el)" class="t" tabindex="-1">
              Join a community
            </div>
            <div v-if="onboarding.step !== 2 && step2Summary" class="s">{{ step2Summary }}</div>
          </div>
          <button
            v-if="onboarding.d2 && onboarding.step !== 2"
            class="btn ghost sm"
            type="button"
            aria-label="Edit step 2: Join a community"
            @click="handleEdit(2)"
          >
            Edit
          </button>
        </div>

        <div v-if="onboarding.step === 2" class="body">
          <p class="hint">
            Communities have their own puzzles, contests and discussions. Join one and its posts show up here.
          </p>
          <ul class="list sugc">
            <li v-for="comm in suggestedCommunities" :key="comm.name">
              <span class="av sq">{{ comm.abbr }}</span>
              <div>
                <b>{{ comm.name }}</b>
                <small>{{ comm.meta }}</small>
              </div>
              <button
                class="btn sm"
                :class="{ p: !joinedCommunities[comm.name] }"
                type="button"
                :aria-pressed="Boolean(joinedCommunities[comm.name])"
                @click="emit('toggle-join', comm.name)"
              >
                {{ joinedCommunities[comm.name] ? 'Joined' : 'Join' }}
              </button>
            </li>
          </ul>
          <div class="nav">
            <button class="btn p" type="button" @click="handleNext(2)">
              {{ joinedCommunityNames.length ? 'Continue' : 'Skip this step' }}
            </button>
          </div>
        </div>
      </li>

      <!-- Bước 3: Giải puzzle đầu tiên -->
      <li
        class="stp"
        :class="onboarding.step === 3 ? 'cur' : onboarding.d3 ? 'done' : 'todo'"
        :aria-current="onboarding.step === 3 ? 'step' : undefined"
      >
        <div class="h">
          <span class="no">
            <svg v-if="onboarding.d3 && onboarding.step !== 3" class="i" viewBox="0 0 24 24" aria-hidden="true">
              <path d="m5 12 5 5 9-11" />
            </svg>
            <template v-else>3</template>
          </span>
          <div>
            <div :ref="(el) => setStepTitleRef(3, el)" class="t" tabindex="-1">
              Solve your first puzzle
            </div>
            <div v-if="onboarding.step !== 3" class="s">Valid Parentheses</div>
          </div>
        </div>

        <div v-if="onboarding.step === 3" class="body">
          <p class="hint">Start with an easy one. Most people finish in about 10 minutes.</p>
          <div class="starter">
            <div>
              <span class="badge easy">Easy</span>
              <h3>Valid Parentheses</h3>
              <p>Check that every bracket in a string closes in the right order.</p>
            </div>
            <RouterLink class="btn p" to="/puzzle/2" @click="emit('complete-step', 3)">
              Start puzzle
            </RouterLink>
          </div>
          <div class="nav">
            <button class="btn ghost" type="button" @click="emit('skip')">
              I will do this later
            </button>
          </div>
        </div>
      </li>
    </ol>
  </section>
</template>

<style scoped>
.onb {
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
  overflow: hidden;
}

.onb .oh {
  display: flex;
  align-items: center;
  gap: var(--s-4);
  padding: var(--s-3) var(--s-5);
  border-bottom: 1px solid var(--line);
}

.onb .oh .lbl {
  margin-right: auto;
}

.prog {
  display: inline-flex;
  gap: 4px;
}

.prog i {
  width: 28px;
  height: 4px;
  border-radius: 2px;
  background: var(--s3);
}

.prog i.on {
  background: var(--ac);
}

.steps {
  list-style: none;
  margin: 0;
  padding: 0;
}

.stp + .stp {
  border-top: 1px solid var(--line);
}

.stp .h {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  padding: var(--s-4) var(--s-5);
}

.stp .no {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 1px solid var(--line2);
  display: grid;
  place-items: center;
  font: 500 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  flex: none;
}

.stp .t {
  font: 500 var(--t-lg) var(--f-head);
  color: var(--tx2);
}

.stp .t:focus {
  outline: none;
}

.stp .s {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.stp .h .btn {
  margin-left: auto;
}

.stp.cur .no {
  border-color: var(--ac);
  background: var(--ac-soft);
  color: var(--ac);
}

.stp.cur .t,
.stp.done .t {
  color: var(--tx);
}

.stp.done .no {
  background: var(--ok);
  border-color: var(--ok);
  color: var(--bg);
}

.stp .body {
  padding: 0 var(--s-5) var(--s-5) calc(var(--s-5) + 26px + var(--s-3));
  display: grid;
  gap: var(--s-4);
}

.hint {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.chipsb,
fieldset.lvl .opts {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
}

.chipb,
.seg {
  position: relative;
}

.chipb input,
.seg input {
  position: absolute;
  opacity: 0;
  width: 1px;
  height: 1px;
}

.chipb span,
.seg span {
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 var(--s-4);
  border: 1px solid var(--line2);
  border-radius: 999px;
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx2);
  cursor: pointer;
  background: var(--s1);
  transition: color 0.15s, border-color 0.15s, background 0.15s;
}

.chipb span:hover,
.seg span:hover {
  color: var(--tx);
  border-color: var(--tx3);
}

.chipb input:checked + span,
.seg input:checked + span {
  color: var(--ac);
  border-color: var(--ac);
  background: var(--ac-soft);
}

.chipb input:focus-visible + span,
.seg input:focus-visible + span {
  outline: 2px solid var(--ac);
  outline-offset: 2px;
}

fieldset.lvl {
  border: 0;
  margin: 0;
  padding: 0;
  display: grid;
  gap: var(--s-2);
}

fieldset.lvl legend {
  font-size: var(--t-sm);
  color: var(--tx2);
  margin-bottom: var(--s-2);
}

.nav {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  flex-wrap: wrap;
}

.starter {
  display: flex;
  align-items: center;
  gap: var(--s-4);
  justify-content: space-between;
  border: 1px solid var(--line2);
  border-radius: var(--r);
  padding: var(--s-4);
}

.starter h3 {
  font: 500 var(--t-lg) var(--f-head);
  margin: var(--s-1) 0;
}

.starter p {
  color: var(--tx2);
  font-size: var(--t-sm);
  max-width: 44ch;
}

.list {
  display: grid;
  list-style: none;
  margin: 0;
  padding: 0;
  border: 1px solid var(--line2);
  border-radius: var(--r);
  background: var(--s1);
  overflow: hidden;
}

.list > li + li {
  border-top: 1px solid var(--line);
}

.sugc li {
  display: grid;
  grid-template-columns: 32px 1fr auto;
  gap: var(--s-3);
  align-items: center;
  padding: var(--s-3) var(--s-4);
}

.sugc b {
  display: block;
  font-weight: 500;
  font-size: var(--t-sm);
}

.sugc small {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

@media (max-width: 600px) {
  .starter {
    flex-direction: column;
    align-items: flex-start;
  }
  .stp .body {
    padding-left: var(--s-5);
  }
}
</style>
