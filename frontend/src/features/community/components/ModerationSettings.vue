<script setup>
import { computed, onMounted, ref } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { describeApiError } from '../../../config/apiClient'
import { changeMaxWarns, fetchBannedMembers, fetchOverLimitMembers, unbanMember } from '../communityApi'

const props = defineProps({
  community: { type: Object, required: true },
})

const MINIMUM_MAX_WARNS = 1
const MAXIMUM_MAX_WARNS = 20

const dateFormat = new Intl.DateTimeFormat('en', { year: 'numeric', month: 'short', day: 'numeric' })

const maxWarns = ref(props.community.maxWarns)
const savedMaxWarns = ref(props.community.maxWarns)
const bannedMembers = ref([])
const isSaving = ref(false)
const busyUserId = ref(null)
const saveError = ref('')
const saveNotice = ref('')
const listError = ref('')

// Hộp thoại xác nhận khi hạ giới hạn làm có người vượt giới hạn mới.
const isConfirmOpen = ref(false)
const pendingLimit = ref(0)
const overLimitMembers = ref([])
const removedWarnIds = ref([])
const isAcknowledged = ref(false)
const confirmError = ref('')

async function loadBannedMembers() {
  try {
    bannedMembers.value = await fetchBannedMembers(props.community.name)
    listError.value = ''
  } catch (error) {
    listError.value = describeApiError(error).message
  }
}

onMounted(loadBannedMembers)

function parseLimit() {
  const value = Number(maxWarns.value)
  if (!Number.isInteger(value) || value < MINIMUM_MAX_WARNS || value > MAXIMUM_MAX_WARNS) {
    saveError.value = `Enter a whole number from ${MINIMUM_MAX_WARNS} to ${MAXIMUM_MAX_WARNS}.`
    return null
  }
  return value
}

async function saveMaxWarns() {
  const value = parseLimit()
  if (value === null) return
  isSaving.value = true
  saveError.value = ''
  saveNotice.value = ''
  try {
    // Chỉ hạ giới hạn mới có thể làm ai đó vượt mức; tăng giới hạn thì lưu thẳng.
    const overLimit = value < savedMaxWarns.value ? await fetchOverLimitMembers(props.community.name, value) : []
    if (overLimit.length === 0) {
      await applyLimit(value, [])
      return
    }
    pendingLimit.value = value
    overLimitMembers.value = overLimit
    removedWarnIds.value = []
    isAcknowledged.value = false
    confirmError.value = ''
    isConfirmOpen.value = true
  } catch (error) {
    saveError.value = describeApiError(error).message
  } finally {
    isSaving.value = false
  }
}

async function applyLimit(value, endedWarnIds) {
  const result = await changeMaxWarns(props.community.name, { maxWarns: value, endedWarnIds })
  savedMaxWarns.value = result.maxWarns
  maxWarns.value = result.maxWarns
  saveNotice.value = result.bannedMembers.length
    ? `Saved. ${result.bannedMembers.length} member${result.bannedMembers.length === 1 ? ' was' : 's were'} banned for being over the new limit.`
    : 'Saved.'
  if (result.bannedMembers.length) await loadBannedMembers()
}

async function confirmLimitChange() {
  isSaving.value = true
  confirmError.value = ''
  try {
    await applyLimit(pendingLimit.value, removedWarnIds.value)
    isConfirmOpen.value = false
  } catch (error) {
    confirmError.value = describeApiError(error).message
  } finally {
    isSaving.value = false
  }
}

function cancelLimitChange() {
  isConfirmOpen.value = false
  maxWarns.value = savedMaxWarns.value
}

function remainingWarns(member) {
  return member.warnings.filter((warning) => !removedWarnIds.value.includes(warning.id)).length
}

const bannedAfterChange = computed(() => overLimitMembers.value.filter((member) => remainingWarns(member) > pendingLimit.value))

function toggleWarning(warningId) {
  removedWarnIds.value = removedWarnIds.value.includes(warningId)
    ? removedWarnIds.value.filter((id) => id !== warningId)
    : [...removedWarnIds.value, warningId]
}

function removeAllFor(member) {
  const memberWarningIds = member.warnings.map((warning) => warning.id)
  const allRemoved = memberWarningIds.every((id) => removedWarnIds.value.includes(id))
  removedWarnIds.value = allRemoved
    ? removedWarnIds.value.filter((id) => !memberWarningIds.includes(id))
    : [...new Set([...removedWarnIds.value, ...memberWarningIds])]
}

async function unban(member) {
  busyUserId.value = member.userId
  listError.value = ''
  try {
    await unbanMember(props.community.name, member.userId)
    bannedMembers.value = bannedMembers.value.filter((banned) => banned.userId !== member.userId)
  } catch (error) {
    listError.value = describeApiError(error).message
  } finally {
    busyUserId.value = null
  }
}
</script>

<template>
  <section class="panel" aria-labelledby="moderation-heading">
    <header>
      <h2 id="moderation-heading">Moderation</h2>
      <p>Warnings expire on their own. Only active warnings count towards the limit.</p>
    </header>

    <div class="card">
      <form class="limit" @submit.prevent="saveMaxWarns">
        <label for="max-warns">Warnings before ban</label>
        <div class="limit-row">
          <input id="max-warns" v-model="maxWarns" type="number" :min="MINIMUM_MAX_WARNS" :max="MAXIMUM_MAX_WARNS" :disabled="isSaving" />
          <button type="submit" class="btn" :disabled="isSaving || Number(maxWarns) === savedMaxWarns">Save</button>
        </div>
        <p class="hint">A member is banned on warning number {{ Number(maxWarns) + 1 || '…' }}.</p>
        <p v-if="saveError" class="error" role="alert">{{ saveError }}</p>
        <p v-if="saveNotice" class="notice" role="status">{{ saveNotice }}</p>
      </form>
    </div>

    <div class="card">
      <h3>Banned members</h3>
      <p v-if="listError" class="error" role="alert">{{ listError }}</p>
      <ul v-if="bannedMembers.length" class="people">
        <li v-for="member in bannedMembers" :key="member.userId">
          <Avatar :src="member.imageUrl" :name="member.name" :size="32" :round="true" :show-name="false" />
          <span class="person">{{ member.name }}</span>
          <button type="button" class="btn" :disabled="busyUserId === member.userId" @click="unban(member)">Unban</button>
        </li>
      </ul>
      <p v-else-if="!listError" class="hint">No one is banned.</p>
    </div>

    <BaseModal
      :open="isConfirmOpen"
      title="Lower the warning limit?"
      size="lg"
      :close-on-backdrop="!isSaving"
      @update:open="(open) => { if (!open) cancelLimitChange() }"
    >
      <p class="confirm-lead">
        The new limit is <strong>{{ pendingLimit }}</strong>. These members already have more active warnings than that.
        Remove warnings to bring them down to {{ pendingLimit }} or fewer, or leave them and they are banned the moment you confirm.
      </p>

      <ul class="over-list">
        <li v-for="member in overLimitMembers" :key="member.userId" class="over-member">
          <div class="over-head">
            <Avatar :src="member.imageUrl" :name="member.name" :size="28" :round="true" :show-name="false" />
            <strong class="person">{{ member.name }}</strong>
            <span class="count" :class="{ 'count--ban': remainingWarns(member) > pendingLimit }">
              {{ remainingWarns(member) }} of {{ pendingLimit }} allowed ·
              {{ remainingWarns(member) > pendingLimit ? 'will be banned' : 'stays' }}
            </span>
            <button type="button" class="link" :disabled="isSaving" @click="removeAllFor(member)">
              {{ member.warnings.every((warning) => removedWarnIds.includes(warning.id)) ? 'Keep all' : 'Remove all' }}
            </button>
          </div>
          <ul class="warn-list">
            <li v-for="warning in member.warnings" :key="warning.id">
              <label>
                <input type="checkbox" :checked="removedWarnIds.includes(warning.id)" :disabled="isSaving" @change="toggleWarning(warning.id)" />
                <span class="warn-text" :class="{ 'warn-text--removed': removedWarnIds.includes(warning.id) }">{{ warning.content }}</span>
                <small>{{ dateFormat.format(new Date(warning.startDate)) }}</small>
              </label>
            </li>
          </ul>
        </li>
      </ul>
      <p class="hint">Ticked warnings stop counting right away. They stay in the record.</p>

      <label class="acknowledge">
        <input v-model="isAcknowledged" type="checkbox" :disabled="isSaving" />
        <span>
          I understand that
          <strong>{{ bannedAfterChange.length }} member{{ bannedAfterChange.length === 1 ? '' : 's' }}</strong>
          will be banned immediately.
        </span>
      </label>
      <p v-if="confirmError" class="error" role="alert">{{ confirmError }}</p>

      <template #footer>
        <button type="button" class="btn" :disabled="isSaving" @click="cancelLimitChange">Cancel</button>
        <button type="button" class="btn btn--danger" :disabled="isSaving || !isAcknowledged" @click="confirmLimitChange">
          {{ isSaving ? 'Saving…' : `Set limit to ${pendingLimit}` }}
        </button>
      </template>
    </BaseModal>
  </section>
</template>

<style scoped>
.panel {
  display: grid;
  gap: var(--s-4);
}

h2 {
  font-size: var(--t-lg);
}

header p,
.hint {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.card {
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

h3 {
  margin-bottom: var(--s-3);
  font-size: var(--t-md, 1rem);
}

.limit {
  display: grid;
  gap: var(--s-2);
}

.limit-row {
  display: flex;
  gap: var(--s-2);
}

input[type='number'] {
  width: 96px;
  padding: 8px 10px;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--bg);
  color: var(--tx);
}

.people {
  display: grid;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.people li {
  display: flex;
  gap: var(--s-3);
  align-items: center;
}

.person {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}

.error {
  color: var(--bad);
  font-size: var(--t-sm);
}

.notice {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.confirm-lead {
  margin-bottom: var(--s-3);
  line-height: 1.5;
}

.over-list,
.warn-list {
  display: grid;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.over-list {
  max-height: 46vh;
  margin-bottom: var(--s-3);
  overflow-y: auto;
}

.over-member {
  padding: var(--s-3);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.over-head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  align-items: center;
  margin-bottom: var(--s-2);
}

.count {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.count--ban {
  color: var(--bad);
}

.link {
  border: 0;
  background: none;
  color: var(--ac);
  font-size: var(--t-sm);
  cursor: pointer;
}

.warn-list label,
.acknowledge {
  display: flex;
  gap: var(--s-2);
  align-items: baseline;
  font-size: var(--t-sm);
}

.warn-text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}

.warn-text--removed {
  color: var(--tx2);
  text-decoration: line-through;
}

.warn-list small {
  color: var(--tx2);
  font-family: var(--f-head);
  font-size: 11px;
}

.acknowledge {
  margin-top: var(--s-3);
  padding: var(--s-3);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}
</style>
