import { Node } from '@tiptap/vue-3'

// Node hashtag nguyên khối trong Tiptap: hiển thị gọn dạng "#tag" giống @mention.
export const HashtagNode = Node.create({
  name: 'hashtag',
  group: 'inline',
  inline: true,
  atom: true,
  selectable: false,

  addAttributes() {
    return {
      name: {
        default: '',
        parseHTML: (element) =>
          element.getAttribute('data-hashtag') || element.textContent?.replace(/^#/, '') || '',
        renderHTML: (attributes) => (attributes.name ? { 'data-hashtag': attributes.name } : {}),
      },
    }
  },

  parseHTML() {
    return [{ tag: 'span[data-hashtag]' }]
  },

  renderHTML({ node, HTMLAttributes }) {
    return [
      'span',
      { ...HTMLAttributes, class: 'hashtag' },
      `#${node.attrs.name || ''}`,
    ]
  },

  renderText({ node }) {
    return `#${node.attrs.name || ''}`
  },
})
