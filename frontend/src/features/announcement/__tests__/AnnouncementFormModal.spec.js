// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import AnnouncementFormModal from '../components/AnnouncementFormModal.vue'

// Stub BaseModal để tránh <dialog> và kiểm tra form độc lập với modal shell.
vi.mock('../../../components/common/BaseModal.vue', () => ({
  default: {
    props: ['open', 'title', 'size', 'closeDisabled'],
    emits: ['update:open', 'close'],
    template: `
      <div v-if="open" class="modal-stub">
        <h2>{{ title }}</h2>
        <slot />
        <footer class="modal-footer"><slot name="footer" /></footer>
      </div>
    `,
  },
}))

// Trình soạn thảo Tiptap cần layout thật; thay bằng textarea để kiểm tra form nhận và gửi HTML đúng.
vi.mock('../../../components/common/RichTextEditor.vue', () => ({
  default: {
    props: ['modelValue'],
    emits: ['update:modelValue'],
    template: `<textarea id="announcement-content" :value="modelValue" @input="$emit('update:modelValue', $event.target.value)" />`,
  },
}))

const EDITING = {
  id: 9,
  title: 'Launch night',
  content: 'Scoring is live.',
  type: 'RELEASE',
}

function mountForm(props = {}) {
  return mount(AnnouncementFormModal, {
    props: { open: true, announcement: null, saving: false, error: '', ...props },
  })
}

function buttonByText(wrapper, text) {
  return wrapper.findAll('button').find((button) => button.text().includes(text))
}

describe('AnnouncementFormModal', () => {
  it('validates required fields before submitting', async () => {
    const wrapper = mountForm()

    await buttonByText(wrapper, 'Publish announcement').trigger('click')

    expect(wrapper.text()).toContain('Title is required.')
    expect(wrapper.text()).toContain('Write the announcement content.')
    expect(wrapper.emitted('submit')).toBeUndefined()
  })

  it('submits trimmed content and the selected type', async () => {
    const wrapper = mountForm()

    await wrapper.find('#announcement-title').setValue('  Launch night  ')
    await wrapper.find('#announcement-content').setValue('  <p>Scoring is live.</p>  ')
    await wrapper.find('#announcement-type').setValue('SECURITY')
    await buttonByText(wrapper, 'Publish announcement').trigger('click')

    expect(wrapper.emitted('submit')[0]).toEqual([
      { title: 'Launch night', content: '<p>Scoring is live.</p>', type: 'SECURITY', published: true },
    ])
  })

  it('can save an unpublished draft', async () => {
    const wrapper = mountForm()

    await wrapper.find('#announcement-title').setValue('Draft title')
    await wrapper.find('#announcement-content').setValue('<p>Hidden details</p>')
    await wrapper.find('#announcement-published').setValue(false)
    await buttonByText(wrapper, 'Save draft').trigger('click')

    expect(wrapper.emitted('submit')[0]).toEqual([
      { title: 'Draft title', content: '<p>Hidden details</p>', type: 'GENERAL', published: false },
    ])
  })

  it('prefills the publish state of an existing draft', () => {
    const wrapper = mountForm({ announcement: { ...EDITING, published: false } })

    expect(wrapper.find('#announcement-published').element.checked).toBe(false)
    expect(buttonByText(wrapper, 'Save changes')).toBeDefined()
  })

  it('prefills the form when editing an announcement', () => {
    const wrapper = mountForm({ announcement: EDITING })

    expect(wrapper.find('#announcement-title').element.value).toBe('Launch night')
    expect(wrapper.find('#announcement-content').element.value).toBe('<p>Scoring is live.</p>')
    expect(wrapper.find('#announcement-type').element.value).toBe('RELEASE')
    expect(wrapper.text()).toContain('Edit announcement')
    expect(buttonByText(wrapper, 'Save changes')).toBeDefined()
    expect(wrapper.text()).toContain('Editing resets the 7-day ribbon window.')
  })

  it('emits close when cancelling', async () => {
    const wrapper = mountForm()

    await buttonByText(wrapper, 'Cancel').trigger('click')

    expect(wrapper.emitted('close')).toHaveLength(1)
  })

  it('shows the API error returned by the server', () => {
    const wrapper = mountForm({ error: 'Only a platform admin can manage announcements.' })

    expect(wrapper.text()).toContain('Only a platform admin can manage announcements.')
  })

  it('blocks submit while saving', async () => {
    const wrapper = mountForm({ saving: true })

    await buttonByText(wrapper, 'Saving').trigger('click')

    expect(wrapper.emitted('submit')).toBeUndefined()
  })
})
