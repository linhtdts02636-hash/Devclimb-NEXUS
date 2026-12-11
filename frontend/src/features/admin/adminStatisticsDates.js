// Backend và frontend phải thống nhất múi giờ để "hôm nay" không bị lệch một ngày.
export const STATISTICS_TIMEZONE = 'Asia/Ho_Chi_Minh'

const ISO_DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/
// Range mặc định gồm hôm nay và 29 ngày trước đó.
const DEFAULT_RANGE_DAYS = 30

// Dùng Intl để lấy đúng năm/tháng/ngày theo giờ Việt Nam, bất kể múi giờ của trình duyệt.
function datePartsInStatisticsTimeZone(date) {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: STATISTICS_TIMEZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(date)

  return Object.fromEntries(parts.map((part) => [part.type, part.value]))
}

function toIsoDate(year, month, day) {
  // month/day do Intl trả về đã có 2 chữ số nên không cần pad thêm.
  return `${year}-${month}-${day}`
}

export function todayInStatisticsTimeZone(now = new Date()) {
  const parts = datePartsInStatisticsTimeZone(now)
  return toIsoDate(parts.year, parts.month, parts.day)
}

// Dùng UTC khi cộng/trừ ngày để tránh ảnh hưởng của DST; chỉ thao tác trên chuỗi yyyy-MM-dd.
export function subtractDays(isoDate, days) {
  const [year, month, day] = isoDate.split('-').map(Number)
  const date = new Date(Date.UTC(year, month - 1, day))
  date.setUTCDate(date.getUTCDate() - days)
  return date.toISOString().slice(0, 10)
}

export function defaultStatisticsRange(now = new Date()) {
  const to = todayInStatisticsTimeZone(now)
  return { from: subtractDays(to, DEFAULT_RANGE_DAYS - 1), to }
}

// Chặn cả ngày không tồn tại như 2026-02-31 (JS Date sẽ tự roll sang tháng sau).
export function isValidIsoDate(value) {
  if (typeof value !== 'string' || !ISO_DATE_PATTERN.test(value)) return false

  const [year, month, day] = value.split('-').map(Number)
  const date = new Date(Date.UTC(year, month - 1, day))
  return date.getUTCFullYear() === year
    && date.getUTCMonth() === month - 1
    && date.getUTCDate() === day
}

// Trả về chuỗi lỗi để hiển thị; chuỗi rỗng nghĩa là range hợp lệ.
export function validateStatisticsRange({ from, to }) {
  if (!from && !to) return ''
  if (!from || !to) return 'Choose both a start date and an end date.'
  if (!isValidIsoDate(from) || !isValidIsoDate(to)) return 'Use dates in yyyy-MM-dd format.'
  if (from > to) return 'The start date must be on or before the end date.'
  // Cùng quy tắc với backend: to không được ở tương lai (theo giờ Việt Nam).
  if (to > todayInStatisticsTimeZone()) return 'The end date cannot be in the future.'
  return ''
}

// Format theo UTC để không bị lùi/tiến một ngày khi trình duyệt ở múi giờ khác.
export function formatStatisticsDate(isoDate) {
  if (!isValidIsoDate(isoDate)) return isoDate

  const [year, month, day] = isoDate.split('-').map(Number)
  return new Intl.DateTimeFormat('en-US', {
    timeZone: 'UTC',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(new Date(Date.UTC(year, month - 1, day)))
}

// Nhãn ngắn cho trục ngày của chart; tooltip vẫn dùng formatStatisticsDate đầy đủ.
export function formatShortStatisticsDate(isoDate) {
  if (!isValidIsoDate(isoDate)) return isoDate

  const [year, month, day] = isoDate.split('-').map(Number)
  return new Intl.DateTimeFormat('en-US', {
    timeZone: 'UTC',
    month: 'short',
    day: 'numeric',
  }).format(new Date(Date.UTC(year, month - 1, day)))
}

// Số ngày bao gồm cả from và to; dùng cho nhãn "vs previous N days".
export function statisticsRangeDays({ from, to }) {
  if (!isValidIsoDate(from) || !isValidIsoDate(to) || from > to) return 0

  const [fromYear, fromMonth, fromDay] = from.split('-').map(Number)
  const [toYear, toMonth, toDay] = to.split('-').map(Number)
  const start = Date.UTC(fromYear, fromMonth - 1, fromDay)
  const end = Date.UTC(toYear, toMonth - 1, toDay)
  return Math.round((end - start) / 86_400_000) + 1
}
