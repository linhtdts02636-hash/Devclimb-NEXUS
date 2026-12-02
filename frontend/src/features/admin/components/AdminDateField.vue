<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  formatStatisticsDate,
  isValidIsoDate,
  todayInStatisticsTimeZone,
} from '../adminStatisticsDates'

const props = defineProps({
  id: { type: String, required: true },
  label: { type: String, required: true },
  modelValue: { type: String, default: '' },
  describedby: { type: String, default: '' },
  invalid: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue'])

// Lịch luôn dùng tiếng Anh, không phụ thuộc ngôn ngữ của trình duyệt.
const WEEKDAY_LABELS = ['Su', 'Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa']
// 6 tuần × 7 ngày: giữ chiều cao popup ổn định khi chuyển tháng.
const CALENDAR_CELL_COUNT = 42
const MONTH_FORMATTER = new Intl.DateTimeFormat('en-US', {
  timeZone: 'UTC',
  month: 'long',
  year: 'numeric',
})
const DAY_LABEL_FORMATTER = new Intl.DateTimeFormat('en-US', {
  timeZone: 'UTC',
  weekday: 'long',
  month: 'long',
  day: 'numeric',
  year: 'numeric',
})

const root = ref(null)
const trigger = ref(null)
const isOpen = ref(false)

const popoverId = computed(() => `${props.id}-calendar`)
const hasValue = computed(() => isValidIsoDate(props.modelValue))
const displayValue = computed(() => (hasValue.value ? formatStatisticsDate(props.modelValue) : 'Select date'))
const todayIso = computed(() => todayInStatisticsTimeZone())

// Chỉ là giá trị khởi tạo; mỗi lần mở lịch sẽ đồng bộ lại theo ngày đang chọn.
const initialView = parseIsoDate(todayIso.value)
const viewYear = ref(initialView.year)
const viewMonth = ref(initialView.month)

// Tách chuỗi ISO thành các phần ngày; tháng trả về 0-based giống Date.
function parseIsoDate(value) {
  if (!isValidIsoDate(value)) return null
  const [year, month, day] = value.split('-').map(Number)
  return { year, month: month - 1, day }
}

// Ghép các phần ngày thành chuỗi ISO có pad 2 chữ số để gửi API và so sánh chuỗi.
function toIsoDate(year, monthIndex, day) {
  return `${year}-${String(monthIndex + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`
}

// Dùng UTC cho mọi phép tính lịch để không bị lệch ngày do timezone/DST.
function utcDate(year, monthIndex, day) {
  return new Date(Date.UTC(year, monthIndex, day))
}

// Cập nhật tháng đang xem qua một chỗ để tránh lệch year/month ở nhiều nhánh.
function setViewMonth(year, month) {
  viewYear.value = year
  viewMonth.value = month
}

// Mở lịch ở tháng của ngày đang chọn; chưa có ngày hợp lệ thì mở tháng hiện tại.
function syncViewToSelectedDate() {
  const selected = parseIsoDate(props.modelValue) ?? parseIsoDate(todayIso.value)
  setViewMonth(selected.year, selected.month)
}

const monthLabel = computed(() =>
  MONTH_FORMATTER.format(utcDate(viewYear.value, viewMonth.value, 1)),
)

const calendarDays = computed(() => {
  const firstWeekday = utcDate(viewYear.value, viewMonth.value, 1).getUTCDay()
  const daysInMonth = utcDate(viewYear.value, viewMonth.value + 1, 0).getUTCDate()
  const days = []

  // Ô trống đầu tháng để ngày 1 rơi đúng cột thứ.
  for (let index = 0; index < firstWeekday; index += 1) {
    days.push(null)
  }
  for (let day = 1; day <= daysInMonth; day += 1) {
    days.push({ day, iso: toIsoDate(viewYear.value, viewMonth.value, day) })
  }
  while (days.length < CALENDAR_CELL_COUNT) {
    days.push(null)
  }

  return days
})

// Screen reader đọc ngày đầy đủ bằng tiếng Anh thay vì chỉ số ngày.
function dayAriaLabel(day) {
  return DAY_LABEL_FORMATTER.format(
    utcDate(viewYear.value, viewMonth.value, day),
  )
}

// Đưa focus vào ngày đang chọn, hoặc ngày đầu tiên nếu chưa chọn.
function focusCalendar() {
  nextTick(() => {
    const selected = root.value?.querySelector('[data-day][aria-pressed="true"]')
    const firstDay = root.value?.querySelector('[data-day]')
    const focusTarget = selected || firstDay
    focusTarget?.focus()
  })
}

function openCalendar() {
  syncViewToSelectedDate()
  isOpen.value = true
  focusCalendar()
}

// Chỉ trả focus về trigger khi đóng bằng bàn phím hoặc sau khi chọn ngày.
function closeCalendar({ focusTrigger = false } = {}) {
  if (!isOpen.value) return
  isOpen.value = false
  if (focusTrigger) {
    nextTick(() => trigger.value?.focus())
  }
}

// Bấm trigger lần nữa thì đóng, ngược lại mở lịch.
function toggleCalendar() {
  if (isOpen.value) closeCalendar()
  else openCalendar()
}

// Chuyển tháng bằng UTC để tránh tràn ngày khi tháng đích không đủ ngày.
function moveMonth(offset) {
  const date = utcDate(viewYear.value, viewMonth.value + offset, 1)
  setViewMonth(date.getUTCFullYear(), date.getUTCMonth())
}

// Phát ngày đã chọn cho v-model rồi đóng lịch và trả focus về trigger.
function selectDay(day) {
  emit('update:modelValue', day.iso)
  closeCalendar({ focusTrigger: true })
}

// Click ra ngoài đóng lịch; click trong trigger/popup thì giữ nguyên.
function handleDocumentMouseDown(event) {
  if (!isOpen.value || root.value?.contains(event.target)) return
  closeCalendar()
}

// Escape đóng lịch và trả focus về trigger để không làm mất vị trí bàn phím.
function handleDocumentKeydown(event) {
  if (event.key !== 'Escape' || !isOpen.value) return
  event.stopPropagation()
  closeCalendar({ focusTrigger: true })
}

// Nếu ngày thay đổi từ bên ngoài khi lịch đang mở, nhảy tới đúng tháng.
watch(
  () => props.modelValue,
  () => {
    if (isOpen.value) syncViewToSelectedDate()
  },
)

onMounted(() => {
  // Lắng nghe toàn document để đóng lịch khi click ra ngoài hoặc nhấn Escape.
  document.addEventListener('mousedown', handleDocumentMouseDown)
  document.addEventListener('keydown', handleDocumentKeydown)
})

onBeforeUnmount(() => {
  // Gỡ listener khi component bị huỷ để tránh giữ tham chiếu và rò rỉ bộ nhớ.
  document.removeEventListener('mousedown', handleDocumentMouseDown)
  document.removeEventListener('keydown', handleDocumentKeydown)
})
</script>

<template>
  <div ref="root" class="date-field" :class="{ invalid }">
    <label :for="id">{{ label }}</label>
    <button
      ref="trigger"
      :id="id"
      type="button"
      class="date-trigger"
      :aria-expanded="isOpen"
      :aria-invalid="invalid ? 'true' : undefined"
      :aria-describedby="describedby || undefined"
      aria-haspopup="dialog"
      :aria-controls="popoverId"
      @click="toggleCalendar"
    >
      <span :class="{ placeholder: !hasValue }">{{ displayValue }}</span>
      <svg class="date-icon" viewBox="0 0 20 20" aria-hidden="true" focusable="false">
        <rect x="3" y="4.5" width="14" height="12" rx="2" fill="none" stroke="currentColor" stroke-width="1.5" />
        <path d="M3 8h14M7 3v3M13 3v3" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" />
      </svg>
    </button>

    <div
      v-if="isOpen"
      :id="popoverId"
      class="date-popover"
      role="dialog"
      :aria-label="`Choose ${label.toLowerCase()} date`"
    >
      <div class="calendar-head">
        <button type="button" class="calendar-nav" aria-label="Previous month" @click="moveMonth(-1)">
          &lsaquo;
        </button>
        <p class="month-title" aria-live="polite">{{ monthLabel }}</p>
        <button type="button" class="calendar-nav" aria-label="Next month" @click="moveMonth(1)">
          &rsaquo;
        </button>
      </div>

      <div class="weekdays" aria-hidden="true">
        <span v-for="weekday in WEEKDAY_LABELS" :key="weekday">{{ weekday }}</span>
      </div>

      <div class="days">
        <template v-for="(day, index) in calendarDays" :key="index">
          <span v-if="!day" class="day-empty"></span>
          <button
            v-else
            type="button"
            class="day"
            :data-day="day.iso"
            :class="{ selected: day.iso === modelValue, today: day.iso === todayIso }"
            :aria-pressed="day.iso === modelValue ? 'true' : 'false'"
            :aria-label="dayAriaLabel(day.day)"
            @click="selectDay(day)"
          >
            {{ day.day }}
          </button>
        </template>
      </div>
    </div>
  </div>
</template>

<style scoped>
.date-field {
  position: relative;
  display: grid;
  min-width: 170px;
  gap: var(--s-1);
}

.date-field label {
  font: 500 var(--t-xs) var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.date-trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  height: 38px;
  gap: var(--s-2);
  padding: 0 var(--s-3);
  font: 400 var(--t-sm) var(--f-mono);
  font-variant-numeric: tabular-nums;
  text-align: left;
  color: var(--tx);
  background: var(--bg);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  cursor: pointer;
}

.date-trigger:hover {
  border-color: var(--tx2);
}

.date-trigger:focus-visible {
  outline: 2px solid var(--ac);
  outline-offset: 2px;
}

.date-field.invalid .date-trigger {
  border-color: var(--bad);
}

.placeholder {
  color: var(--tx2);
}

.date-icon {
  flex: none;
  width: 15px;
  height: 15px;
  color: var(--tx2);
}

.date-popover {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  z-index: 30;
  width: 272px;
  padding: var(--s-3);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: 0 12px 32px rgb(0 0 0 / 18%);
}

.calendar-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  margin-bottom: var(--s-2);
}

.month-title {
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx);
}

.calendar-nav {
  display: grid;
  flex: none;
  width: 28px;
  height: 28px;
  place-items: center;
  padding: 0;
  font: 400 18px / 1 var(--f-mono);
  color: var(--tx2);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--r-sm);
  cursor: pointer;
}

.calendar-nav:hover {
  color: var(--tx);
  background: var(--s2);
}

.calendar-nav:focus-visible,
.day:focus-visible {
  outline: 2px solid var(--ac);
  outline-offset: -2px;
}

.weekdays,
.days {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 2px;
}

.weekdays span {
  padding: 2px 0 4px;
  font: 400 var(--t-xs) var(--f-mono);
  text-align: center;
  color: var(--tx2);
}

.day,
.day-empty {
  height: 32px;
}

.day {
  display: grid;
  padding: 0;
  font: 400 var(--t-sm) var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx);
  background: transparent;
  border: 0;
  border-radius: var(--r-sm);
  place-items: center;
  cursor: pointer;
}

.day:hover {
  background: var(--s2);
}

.day.today {
  box-shadow: inset 0 0 0 1px var(--line2);
}

.day.selected {
  color: var(--ac-ink);
  background: var(--ac);
}
</style>
