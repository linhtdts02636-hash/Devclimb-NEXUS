import { Node } from '@tiptap/vue-3'

// Node mention nguyên khối trong Tiptap: hiển thị gọn dạng "@Tên" và lưu token đầy đủ ở data-mention cho backend.
export const MentionNode = Node.create({
  name: 'mention',
  group: 'inline',
  inline: true,
  atom: true,
  selectable: false,

  addAttributes() {
    return {
      token: {
        default: '',
        parseHTML: (element) => element.getAttribute('data-mention') || '',
        renderHTML: (attributes) => (attributes.token ? { 'data-mention': attributes.token } : {}),
      },
      label: {
        default: '',
        parseHTML: (element) => element.textContent?.replace(/^@/, '') || '',
        renderHTML: () => ({}),
      },
    }
  },

  parseHTML() {
    return [{ tag: 'span[data-mention]' }]
  },

  renderHTML({ node, HTMLAttributes }) {
    return [
      'span',
      { ...HTMLAttributes, class: 'mention' },
      `@${node.attrs.label || ''}`,
    ]
  },

  renderText({ node }) {
    return node.attrs.token || `@${node.attrs.label || ''}`
  },
})
