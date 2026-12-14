// Nhãn và tông màu cho 8 loại announcement; backend dùng đúng các giá trị enum này.
export const ANNOUNCEMENT_TYPES = [
  { value: 'GENERAL', label: 'General', tone: 'neutral' },
  { value: 'MAINTENANCE', label: 'Maintenance', tone: 'warn' },
  { value: 'RELEASE', label: 'Release', tone: 'accent' },
  { value: 'FEATURE', label: 'Feature', tone: 'accent' },
  { value: 'BUG_FIX', label: 'Bug fix', tone: 'bad' },
  { value: 'SECURITY', label: 'Security', tone: 'bad' },
  { value: 'INCIDENT', label: 'Incident', tone: 'bad' },
  { value: 'EVENT', label: 'Event', tone: 'accent' },
]

const TYPE_BY_VALUE = new Map(ANNOUNCEMENT_TYPES.map((type) => [type.value, type]))

export function announcementType(value) {
  return TYPE_BY_VALUE.get(value) ?? { value, label: value || 'Update', tone: 'neutral' }
}
