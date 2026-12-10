// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import AdminSidebar from '../components/AdminSidebar.vue'

const COUNTS = {
  users: 8,
  communities: 11,
  posts: 52,
  puzzles: 27,
  submissions: 66,
}

const SECTION_PATHS = [
  '/admin',
  '/admin/users',
  '/admin/communities',
  '/admin/posts',
  '/admin/puzzles',
  '/admin/submissions',
]

// Router thật để RouterLink tự gắn aria-current và class active đúng như trong app.
async function mountSidebar(path = '/admin') {
  const EmptyPage = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: SECTION_PATHS.map((routePath) => ({ path: routePath, component: EmptyPage })),
  })
  await router.push(path)
  await router.isReady()

  return mount(AdminSidebar, {
    props: { counts: COUNTS },
    global: { plugins: [router] },
  })
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('AdminSidebar', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('links every section instead of disabling the ones without a page', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.attributes('aria-label')).toBe('Admin sections')
    expect(wrapper.findAll('a')).toHaveLength(6)
    expect(wrapper.findAll('button:disabled')).toHaveLength(0)
    expect(wrapper.text()).not.toContain('Soon')
    expect(wrapper.findAll('a').map((link) => link.attributes('href'))).toEqual(SECTION_PATHS)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('marks Overview as the current page on the statistics route', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.find('[aria-current="page"]').text()).toContain('Overview')
    expect(wrapper.findAll('[aria-current="page"]')).toHaveLength(1)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('marks the matching section for each management route', async () => {
    const wrapper = await mountSidebar('/admin/puzzles')

    const current = wrapper.findAll('[aria-current="page"]')
    expect(current).toHaveLength(1)
    expect(current[0].text()).toContain('Puzzles')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('shows real counts for every section', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.text()).toContain('Users')
    expect(wrapper.text()).toContain('8')
    expect(wrapper.text()).toContain('Communities')
    expect(wrapper.text()).toContain('11')
    expect(wrapper.text()).toContain('Posts')
    expect(wrapper.text()).toContain('52')
    expect(wrapper.text()).toContain('Puzzles')
    expect(wrapper.text()).toContain('27')
    expect(wrapper.text()).toContain('Submissions')
    expect(wrapper.text()).toContain('66')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('falls back to zero when counts are not loaded yet', async () => {
    const EmptyPage = { template: '<div />' }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: SECTION_PATHS.map((routePath) => ({ path: routePath, component: EmptyPage })),
    })
    await router.push('/admin')
    await router.isReady()

    const wrapper = mount(AdminSidebar, { global: { plugins: [router] } })

    expect(wrapper.findAll('.rail-count').map((item) => item.text())).toEqual([
      '0',
      '0',
      '0',
      '0',
      '0',
    ])
  })
})
