// @vitest-environment jsdom
import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import AdminDateField from '../components/AdminDateField.vue'

let wrapper

// Mount vào body để test được focus và listener toàn document.
function mountField(props = {}) {
  wrapper = mount(AdminDateField, {
    attachTo: document.body,
    props: {
      id: 'statistics-from',
      label: 'From',
      modelValue: '2026-11-04',
      ...props,
    },
  })
  return wrapper
}

// Mở qua trigger thật để test cả aria-expanded và logic đồng bộ tháng.
async function openCalendar(field) {
  await field.find('#statistics-from').trigger('click')
}

// Gỡ component khỏi DOM sau mỗi test để listener không rò sang test kế tiếp.
afterEach(() => {
  wrapper?.unmount()
  wrapper = null
})

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('AdminDateField', () => {
  // Ngày hiển thị luôn theo tiếng Anh, không phụ thuộc locale của trình duyệt.
  it('shows the selected date in English', () => {
    const field = mountField()

    expect(field.find('#statistics-from').text()).toContain('Nov 04, 2026')
  })

  // Mở lịch phải hiện tiêu đề/thứ tiếng Anh và đánh dấu đúng ngày đang chọn.
  it('opens an English calendar with the selected day marked', async () => {
    const field = mountField()

    await openCalendar(field)

    expect(field.text()).toContain('November 2026')
    expect(field.text()).toContain('Su')
    expect(field.text()).toContain('Sa')
    expect(field.find('[data-day="2026-11-04"]').attributes('aria-pressed')).toBe('true')
  })

  // Chọn ngày phải phát đúng ISO cho v-model và đóng popup.
  it('emits the ISO date when a day is chosen', async () => {
    const field = mountField()
    await openCalendar(field)

    await field.find('[data-day="2026-11-10"]').trigger('click')

    expect(field.emitted('update:modelValue')).toEqual([['2026-11-10']])
    expect(field.find('.date-popover').exists()).toBe(false)
  })

  // Nút điều hướng phải chuyển đúng tháng, kể cả khi qua năm mới.
  it('moves between months across a year boundary', async () => {
    const field = mountField({ modelValue: '2026-12-15' })
    await openCalendar(field)

    await field.find('button[aria-label="Next month"]').trigger('click')
    expect(field.text()).toContain('January 2027')

    await field.find('button[aria-label="Previous month"]').trigger('click')
    expect(field.text()).toContain('December 2026')
  })

  // Escape là đường thoát bàn phím, không được để popup mắc kẹt.
  it('closes on Escape', async () => {
    const field = mountField()
    await openCalendar(field)

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await field.vm.$nextTick()

    expect(field.find('.date-popover').exists()).toBe(false)
  })

  // Click ra ngoài phải đóng popup nhưng không ảnh hưởng ngày đang chọn.
  it('closes when clicking outside', async () => {
    const field = mountField()
    await openCalendar(field)

    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await field.vm.$nextTick()

    expect(field.find('.date-popover').exists()).toBe(false)
  })

  // Chưa có ngày thì hiển thị placeholder thay vì chuỗi rỗng.
  it('shows a placeholder when no date is set', () => {
    const field = mountField({ modelValue: '' })

    expect(field.find('#statistics-from').text()).toContain('Select date')
  })
})
