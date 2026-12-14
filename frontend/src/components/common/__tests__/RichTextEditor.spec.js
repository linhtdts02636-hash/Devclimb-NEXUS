// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import RichTextEditor from '../RichTextEditor.vue'
import { fetchPostTags } from '../../../features/post/postApi'

vi.mock('../../../features/post/postApi', () => ({
  fetchPostTags: vi.fn().mockResolvedValue([]),
}))

// Kiểm thử RichTextEditor: khởi tạo Tiptap, 2 chế độ Casual/Rich, thanh công cụ và phát update:modelValue.
describe('RichTextEditor', () => {
  it('mặc định ở chế độ Casual (chỉ B/I/U/S) và chuyển mượt sang Rich khi bấm nút đổi chế độ', async () => {
    const wrapper = mount(RichTextEditor, {
      props: {
        modelValue: '<p>Initial text</p>',
        placeholder: 'Write here...',
      },
    })
    await flushPromises()

    expect(wrapper.find('.rte-toolbar').exists()).toBe(true)
    expect(wrapper.find('.tiptap').text()).toContain('Initial text')
    expect(wrapper.find('button[title="Bold"]').exists()).toBe(true)
    expect(wrapper.find('button[title="Underline"]').exists()).toBe(true)
    expect(wrapper.find('button[title="Italic"]').exists()).toBe(true)
    expect(wrapper.find('button[title="Strikethrough"]').exists()).toBe(true)
    expect(wrapper.find('.rte-rich-drawer').classes()).not.toContain('open')
    expect(wrapper.find('[data-test="mode-toggle-btn"]').attributes('aria-pressed')).toBe('false')

    await wrapper.find('[data-test="mode-toggle-btn"]').trigger('click')
    expect(wrapper.find('.rte-rich-drawer').classes()).toContain('open')
    expect(wrapper.find('[data-test="mode-toggle-btn"]').attributes('aria-pressed')).toBe('true')
    wrapper.unmount()
  })

  it('bật codeblock và phát update:modelValue khi ở chế độ Rich', async () => {
    const wrapper = mount(RichTextEditor, {
      props: { modelValue: '<p>const x = 1</p>', defaultMode: 'rich' },
    })
    await flushPromises()

    await wrapper.find('button[title="Code block"]').trigger('click')
    await flushPromises()

    const emitted = wrapper.emitted('update:modelValue')
    expect(emitted).toBeTruthy()
    expect(emitted.at(-1)[0]).toContain('<pre><code>')
    wrapper.unmount()
  })

  it('mở thanh nhập URL khi bấm Link và đóng thanh nhập nếu chuyển về Casual', async () => {
    const wrapper = mount(RichTextEditor, {
      props: { modelValue: '<p>Visit site</p>', defaultMode: 'rich' },
    })
    await flushPromises()

    await wrapper.find('button[title="Insert link"]').trigger('click')
    expect(wrapper.find('[data-test="url-prompt"]').exists()).toBe(true)

    await wrapper.find('[data-test="mode-toggle-btn"]').trigger('click')
    expect(wrapper.find('[data-test="url-prompt"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('ẩn ô tiêu đề mặc định và phát update:title khi bật showTitle', async () => {
    const withoutTitle = mount(RichTextEditor, {
      props: { modelValue: '<p>Puzzle description</p>' },
    })
    await flushPromises()
    expect(withoutTitle.find('[data-test="rte-title-input"]').exists()).toBe(false)
    withoutTitle.unmount()

    const withTitle = mount(RichTextEditor, {
      props: {
        showTitle: true,
        title: 'Initial Title',
        titlePlaceholder: 'Post title...',
        modelValue: '<p>Post body</p>',
      },
    })
    await flushPromises()

    const titleInput = withTitle.find('[data-test="rte-title-input"]')
    expect(titleInput.exists()).toBe(true)
    expect(titleInput.element.value).toBe('Initial Title')

    await titleInput.setValue('Updated Title')
    expect(withTitle.emitted('update:title')).toEqual([['Updated Title']])
    withTitle.unmount()
  })

  it('thu gọn phần nội dung ở chế độ idle và mở xuống khi bấm vào trình soạn thảo', async () => {
    const wrapper = mount(RichTextEditor, {
      props: {
        showTitle: true,
        collapsible: true,
        active: false,
        modelValue: '',
      },
    })
    await flushPromises()

    expect(wrapper.find('.rte-body-drawer').classes()).not.toContain('open')
    expect(wrapper.find('[data-test="rte-title-input"]').exists()).toBe(true)
    expect(wrapper.find('.rte-toolbar').exists()).toBe(true)

    await wrapper.find('[data-test="rte-title-input"]').trigger('focus')
    expect(wrapper.find('.rte-body-drawer').classes()).toContain('open')
    expect(wrapper.emitted('update:active')).toEqual([[true]])
    wrapper.unmount()
  })

  it('gợi ý @mention khi gõ @ và chèn node mention nguyên khối vào HTML', async () => {
    const wrapper = mount(RichTextEditor, {
      props: {
        modelValue: '<p>Hello </p>',
        mentionMembers: [
          { userId: 7, name: 'Alex Thorne' },
          { userId: 12, name: 'Linh Tran' },
        ],
        canMentionEveryone: true,
        currentUserId: 12,
      },
    })
    await flushPromises()

    const editor = wrapper.vm.$.setupState.editor
    editor.commands.insertContent('@al')
    await flushPromises()

    const menu = wrapper.find('[data-test="rte-mention-menu"]')
    expect(menu.exists()).toBe(true)
    expect(menu.text()).toContain('@Alex Thorne')

    await menu.find('button[role="option"]').trigger('mousedown')
    await flushPromises()

    const emitted = wrapper.emitted('update:modelValue')
    expect(emitted.at(-1)[0]).toContain('data-mention="@[Alex Thorne](u:7)"')
    expect(wrapper.find('[data-test="rte-mention-menu"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('hiển thị đúng giới hạn ký tự theo loại post, puzzle và announcement', async () => {
    const postEditor = mount(RichTextEditor, {
      props: { type: 'post', showTitle: true, title: 'Hi', modelValue: '<p>abc</p>' },
    })
    await flushPromises()
    expect(postEditor.find('[data-test="rte-title-counter"]').text()).toBe('2 / 255')
    expect(postEditor.find('[data-test="rte-content-counter"]').text()).toBe('10 / 2000')
    expect(postEditor.find('[data-test="rte-title-input"]').attributes('maxlength')).toBe('255')
    postEditor.unmount()

    const puzzleEditor = mount(RichTextEditor, {
      props: { type: 'puzzle', modelValue: '<p>desc</p>' },
    })
    await flushPromises()
    expect(puzzleEditor.find('[data-test="rte-content-counter"]').text()).toBe('11 / 5000')
    puzzleEditor.unmount()

    const announcementEditor = mount(RichTextEditor, {
      props: { type: 'announcement', modelValue: `<p>${'x'.repeat(10001)}</p>` },
    })
    await flushPromises()
    expect(announcementEditor.find('[data-test="rte-content-counter"]').text()).toBe('10008 / 10000')
    expect(announcementEditor.find('[data-test="rte-content-counter"]').classes()).toContain('over')
    announcementEditor.unmount()

    const profileEditor = mount(RichTextEditor, {
      props: { type: 'profile', modelValue: '<p>bio</p>' },
    })
    await flushPromises()
    expect(profileEditor.find('[data-test="rte-content-counter"]').text()).toBe('10 / 160')
    profileEditor.unmount()
  })

  it('chặn nhập thêm ký tự khi nội dung chạm giới hạn', async () => {
    const wrapper = mount(RichTextEditor, {
      props: { type: 'post', modelValue: `<p>${'a'.repeat(1993)}</p>` },
    })
    await flushPromises()

    const editor = wrapper.vm.$.setupState.editor
    expect(editor.getHTML().length).toBe(2000)

    const blocked = editor.view.someProp('handleTextInput', (fn) => fn(editor.view, 1996, 1996, 'b'))
    expect(blocked).toBe(true)
    wrapper.unmount()
  })

  it('gợi ý tối đa 10 #tag kèm số lượt dùng và chèn thẻ khi chọn', async () => {
    const sampleTags = Array.from({ length: 12 }, (_, idx) => ({
      id: idx + 1,
      name: `dp-${idx + 1}`,
      postCount: 20 - idx,
    }))
    fetchPostTags.mockResolvedValueOnce(sampleTags)

    const wrapper = mount(RichTextEditor, {
      props: { type: 'post', modelValue: '<p>Solving </p>' },
    })
    await flushPromises()

    const editor = wrapper.vm.$.setupState.editor
    editor.commands.insertContentAt(9, '#dp')
    await flushPromises()
    await wrapper.vm.$nextTick()

    expect(fetchPostTags).toHaveBeenCalledWith('dp')
    const menu = wrapper.find('[data-test="rte-hashtag-menu"]')
    expect(menu.exists()).toBe(true)
    const options = menu.findAll('[role="option"]')
    expect(options).toHaveLength(10)
    expect(options[0].text()).toContain('#dp-1')
    expect(options[0].text()).toContain('20')

    await options[0].trigger('mousedown')
    await flushPromises()

    expect(wrapper.find('[data-test="rte-hashtag-menu"]').exists()).toBe(false)
    expect(editor.getHTML()).toContain('data-hashtag="dp-1"')
    expect(editor.getHTML()).toContain('class="hashtag"')
    expect(editor.getText()).toContain('#dp-1 ')
    wrapper.unmount()
  })

  it('cho phép tạo #tag mới khi không có thẻ trùng khớp', async () => {
    fetchPostTags.mockResolvedValueOnce([])

    const wrapper = mount(RichTextEditor, {
      props: { type: 'post', modelValue: '<p>Topic </p>' },
    })
    await flushPromises()

    const editor = wrapper.vm.$.setupState.editor
    editor.commands.insertContentAt(7, '#NewTag')
    await flushPromises()
    await wrapper.vm.$nextTick()

    const menu = wrapper.find('[data-test="rte-hashtag-menu"]')
    expect(menu.exists()).toBe(true)
    const option = menu.find('[role="option"]')
    expect(option.text()).toContain('#newtag')
    expect(option.text()).toContain('new')

    await option.trigger('mousedown')
    await flushPromises()
    expect(editor.getHTML()).toContain('data-hashtag="newtag"')
    expect(editor.getText()).toContain('#newtag ')
    wrapper.unmount()
  })

  it('có nút Heading 1 và không còn nút chèn ảnh trên thanh công cụ Rich', async () => {
    const wrapper = mount(RichTextEditor, {
      props: { modelValue: '<p>Title</p>', defaultMode: 'rich' },
    })
    await flushPromises()

    expect(wrapper.find('button[title="Insert image URL"]').exists()).toBe(false)
    const h1Btn = wrapper.find('button[title="Heading 1"]')
    expect(h1Btn.exists()).toBe(true)

    await h1Btn.trigger('click')
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toContain('<h1>')
    wrapper.unmount()
  })
})
