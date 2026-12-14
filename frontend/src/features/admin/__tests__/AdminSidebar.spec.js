// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import AdminSidebar from '../components/AdminSidebar.vue'
import { adminAppealApi } from '../adminAppealApi'
import { adminReportApi } from '../adminReportApi'

vi.mock('../adminReportApi', () => ({ adminReportApi: { pendingCount: vi.fn() } }))
vi.mock('../adminAppealApi', () => ({ adminAppealApi: { pendingCount: vi.fn() } }))

beforeEach(() => {
  adminReportApi.pendingCount.mockResolvedValue(0)
  adminAppealApi.pendingCount.mockResolvedValue(0)
})

const COUNTS = {
  users: 8,
  communities: 11,
  posts: 52,
  puzzles: 27,
  submissions: 66,
}

const SECTION_PATHS = ['/admin', '/admin/users', '/admin/communities', '/admin/reports', '/admin/appeals']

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

describe('AdminSidebar', () => {
  it('links every listed section instead of disabling any', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.attributes('aria-label')).toBe('Admin sections')
    expect(wrapper.findAll('a')).toHaveLength(5)
    expect(wrapper.findAll('button:disabled')).toHaveLength(0)
    expect(wrapper.text()).not.toContain('Soon')
    expect(wrapper.findAll('a').map((link) => link.attributes('href'))).toEqual(SECTION_PATHS)
  })

  it('marks Overview as the current page on the statistics route', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.find('[aria-current="page"]').text()).toContain('Overview')
    expect(wrapper.findAll('[aria-current="page"]')).toHaveLength(1)
  })

  it('marks the matching section for each management route', async () => {
    const wrapper = await mountSidebar('/admin/communities')

    const current = wrapper.findAll('[aria-current="page"]')
    expect(current).toHaveLength(1)
    expect(current[0].text()).toContain('Communities')
  })

  it('shows real counts for the sections that have one', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.text()).toContain('Users')
    expect(wrapper.text()).toContain('8')
    expect(wrapper.text()).toContain('Communities')
    expect(wrapper.text()).toContain('11')
  })

  it('shortens large counts and keeps the full number in the title', async () => {
    const EmptyPage = { template: '<div />' }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: SECTION_PATHS.map((routePath) => ({ path: routePath, component: EmptyPage })),
    })
    await router.push('/admin')
    await router.isReady()
    const wrapper = mount(AdminSidebar, {
      props: { counts: { users: 9999, communities: 1234567 } },
      global: { plugins: [router] },
    })

    const counts = wrapper.findAll('.rail-count')
    expect(counts.map((item) => item.text())).toEqual(['9,999', '1.2M'])
    expect(counts[1].attributes('title')).toBe('1,234,567')
  })

  it('does not list sections that have no management page yet', async () => {
    const wrapper = await mountSidebar()

    expect(wrapper.text()).not.toContain('Posts')
    expect(wrapper.text()).not.toContain('Puzzles')
    expect(wrapper.text()).not.toContain('Submissions')
  })

  it('shows the pending report count only when there are pending reports', async () => {
    adminReportApi.pendingCount.mockResolvedValue(4)
    const wrapper = await mountSidebar()
    await vi.waitFor(() => expect(wrapper.find('.rail-pending').text()).toBe('4'))

    adminReportApi.pendingCount.mockResolvedValue(0)
    window.dispatchEvent(new CustomEvent('admin-reports-changed'))
    await vi.waitFor(() => expect(wrapper.find('.rail-pending').exists()).toBe(false))
  })

  it('hides the pending badge when the count cannot be loaded', async () => {
    adminReportApi.pendingCount.mockRejectedValue(new Error('offline'))
    const wrapper = await mountSidebar()
    await vi.waitFor(() => expect(adminReportApi.pendingCount).toHaveBeenCalled())

    expect(wrapper.find('.rail-pending').exists()).toBe(false)
  })

  it('falls back to zero when counts are not loaded yet', async () => {
    const EmptyPage = { template: '<div />' }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: SECTION_PATHS.map((routePath) => ({ path: routePath, component: EmptyPage })),
    })
    await router.push('/admin')
    await router.isReady()

    const wrapper = mount(AdminSidebar, { global: { plugins: [router] } })

    expect(wrapper.findAll('.rail-count').map((item) => item.text())).toEqual(['0', '0'])
  })
})
