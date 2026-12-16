<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import Image from '@tiptap/extension-image'
import Link from '@tiptap/extension-link'
import Placeholder from '@tiptap/extension-placeholder'
import TextAlign from '@tiptap/extension-text-align'
import Underline from '@tiptap/extension-underline'
import StarterKit from '@tiptap/starter-kit'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import { findActiveHashtag } from '../../features/post/hashtags'
import { fetchPostTags } from '../../features/post/postApi'
import { findActiveMention, formatMentionToken, suggestMentions } from '../../features/post/mentions'
import { HashtagNode } from '../../utils/hashtagNode'
import { MentionNode } from '../../utils/mentionNode'
import '../../styles/richText.css'

// Giới hạn độ dài mặc định theo từng loại nội dung dùng trình soạn thảo.
const CONTENT_LIMITS = {
  post: { title: 255, content: 2000 },
  puzzle: { title: 255, content: 5000 },
  announcement: { title: 255, content: 10000 },
  profile: { title: 255, content: 160 },
  comment: { title: 255, content: 5000 },
}

const props = defineProps({
  modelValue: {
    type: String,
    default: '',
  },
  placeholder: {
    type: String,
    default: 'Write something...',
  },
  disabled: {
    type: Boolean,
    default: false,
  },
  // Loại nội dung quyết định giới hạn ký tự: 'post' (255/2000), 'puzzle' (5000), 'announcement' (10000), 'profile' (160), 'comment' (5000).
  type: {
    type: String,
    default: 'post',
    validator: (value) => ['post', 'puzzle', 'announcement', 'profile', 'comment'].includes(value),
  },
  // Bật/tắt ô tiêu đề ở đầu vùng soạn thảo (ví dụ dùng cho bài viết thì bật, mô tả puzzle thì tắt).
  showTitle: {
    type: Boolean,
    default: false,
  },
  title: {
    type: String,
    default: '',
  },
  titlePlaceholder: {
    type: String,
    default: 'Title...',
  },
  // Cho phép thu gọn phần nội dung khi ở trạng thái chờ (chỉ hiện toolbar + 1 dòng tiêu đề).
  collapsible: {
    type: Boolean,
    default: false,
  },
  active: {
    type: Boolean,
    default: true,
  },
  // Chế độ mặc định: 'casual' (chỉ B/I/U/S) hoặc 'rich' (đầy đủ công cụ).
  defaultMode: {
    type: String,
    default: 'casual',
    validator: (value) => ['casual', 'rich'].includes(value),
  },
  // Dữ liệu gợi ý @mention khi dùng trong cộng đồng.
  mentionMembers: {
    type: Array,
    default: () => [],
  },
  mentionRoles: {
    type: Array,
    default: () => [],
  },
  canMentionEveryone: {
    type: Boolean,
    default: false,
  },
  currentUserId: {
    type: Number,
    default: null,
  },
  enablePostTags: {
    type: Boolean,
    default: true,
  },
})

const emit = defineEmits(['update:modelValue', 'update:title', 'update:active'])

const mode = ref(props.defaultMode)
const isExpanded = ref(props.collapsible ? props.active : true)
const titleInputRef = ref(null)
// Trạng thái thanh nhập URL nội tuyến cho Link và Image (tránh dùng window.prompt).
const activeUrlPrompt = ref(null) // 'link' | 'image' | null
const urlInput = ref('')
function resizeTitleInput() {
  const el = titleInputRef.value
  if (!el) return
  el.style.height = 'auto'
  if (el.scrollHeight > 0) {
    el.style.height = `${el.scrollHeight}px`
  }
}

function handleTitleInput(event) {
  emit('update:title', event.target.value)
  resizeTitleInput()
}

watch(
  () => props.title,
  () => nextTick(resizeTitleInput),
)

onMounted(() => {
  resizeTitleInput()
})
// Trạng thái gợi ý @mention và #tag đang gõ.
const bodyInnerRef = ref(null)
const activeMention = ref(null)
const mentionMenuPos = ref({ top: 8, left: 16 })
const activeHashtag = ref(null)
const hashtagSuggestions = ref([])
const hashtagMenuPos = ref({ top: 8, left: 16 })
const highlightedSuggestion = ref(0)
let hashtagRequestId = 0

const hasMentionSupport = computed(
  () => props.mentionMembers.length > 0 || props.mentionRoles.length > 0 || props.canMentionEveryone,
)
const hasHashtagSupport = computed(() => props.enablePostTags && props.type === 'post')
const limits = computed(() => CONTENT_LIMITS[props.type] ?? CONTENT_LIMITS.post)
const titleLength = computed(() => (props.title || '').length)
const contentLength = computed(() => (props.modelValue || '').length)
const isContentOverLimit = computed(() => contentLength.value > limits.value.content)

const mentionSuggestions = computed(() =>
  activeMention.value && hasMentionSupport.value
    ? suggestMentions({
        query: activeMention.value.query,
        members: props.mentionMembers,
        roles: props.mentionRoles,
        canMentionEveryone: props.canMentionEveryone,
        currentUserId: props.currentUserId,
      })
    : [],
)

const editor = useEditor({
  content: props.modelValue,
  editable: !props.disabled,
  extensions: [
    // Tắt link và underline trong StarterKit (Tiptap v3) để cấu hình riêng không bị trùng.
    StarterKit.configure({
      link: false,
      underline: false,
    }),
    Placeholder.configure({
      placeholder: props.placeholder,
    }),
    Underline,
    Link.configure({
      openOnClick: false,
      HTMLAttributes: {
        rel: 'noopener noreferrer',
        target: '_blank',
      },
    }),
    Image,
    MentionNode,
    HashtagNode,
    TextAlign.configure({
      types: ['heading', 'paragraph'],
    }),
  ],
  editorProps: {
    handleKeyDown: (_view, event) => handleAutocompleteKeydown(event),
    handleTextInput: (_view, from, to, text) => handleContentLimitInput(from, to, text),
    handlePaste: (_view, event) => handleContentLimitPaste(event),
  },
  onUpdate: ({ editor: instance }) => {
    emit('update:modelValue', instance.getHTML())
    updateAutocompleteState(instance)
  },
  onSelectionUpdate: ({ editor: instance }) => {
    updateAutocompleteState(instance)
  },
})

watch(
  () => props.modelValue,
  (nextValue) => {
    const instance = editor.value
    if (!instance) return
    if (instance.getHTML() === nextValue) return
    instance.commands.setContent(nextValue || '', { emitUpdate: false })
  },
)

watch(
  () => props.disabled,
  (nextDisabled) => {
    editor.value?.setEditable(!nextDisabled)
  },
)

watch(
  () => props.active,
  (nextActive) => {
    if (props.collapsible) {
      isExpanded.value = nextActive
    }
  },
)

function activateEditor() {
  if (!props.collapsible || isExpanded.value || props.disabled) return
  isExpanded.value = true
  emit('update:active', true)
}

function clearHashtagState() {
  hashtagRequestId += 1
  activeHashtag.value = null
  hashtagSuggestions.value = []
}

async function loadHashtagSuggestions(query) {
  const requestId = ++hashtagRequestId
  try {
    const items = await fetchPostTags(query)
    if (requestId !== hashtagRequestId) return
    const list = Array.isArray(items) ? items.slice(0, 10) : []
    const normalized = (query || '').trim().toLowerCase()
    const hasExactMatch = normalized && list.some((item) => item.name?.toLowerCase() === normalized)
    hashtagSuggestions.value =
      normalized && !hasExactMatch
        ? [...list.slice(0, 9), { id: `new-${normalized}`, name: normalized, postCount: 'new', isNew: true }]
        : list
    highlightedSuggestion.value = 0
  } catch {
    if (requestId === hashtagRequestId) {
      const normalized = (query || '').trim().toLowerCase()
      hashtagSuggestions.value = normalized
        ? [{ id: `new-${normalized}`, name: normalized, postCount: 'new', isNew: true }]
        : []
    }
  }
}

function updateAutocompleteState(instance) {
  if (!instance?.state?.selection?.empty) {
    activeMention.value = null
    clearHashtagState()
    return
  }
  const { selection } = instance.state
  const { $from } = selection
  const textBefore = $from.parent.textBetween(0, $from.parentOffset, '\n', '\0')
  const to = selection.from

  if (hasMentionSupport.value) {
    const mentionMatch = findActiveMention(textBefore, textBefore.length)
    if (mentionMatch) {
      const from = to - (textBefore.length - mentionMatch.start)
      clearHashtagState()
      activeMention.value = { query: mentionMatch.query, from, to }
      highlightedSuggestion.value = 0
      mentionMenuPos.value = computeMenuPosition(instance, from, mentionMenuPos.value)
      return
    }
  }
  activeMention.value = null

  if (hasHashtagSupport.value) {
    const tagMatch = findActiveHashtag(textBefore, textBefore.length)
    if (tagMatch) {
      const from = to - (textBefore.length - tagMatch.start)
      const prevQuery = activeHashtag.value?.query
      activeHashtag.value = { query: tagMatch.query, from, to }
      hashtagMenuPos.value = computeMenuPosition(instance, from, hashtagMenuPos.value)
      if (prevQuery !== tagMatch.query) {
        loadHashtagSuggestions(tagMatch.query)
      }
      return
    }
  }
  clearHashtagState()
}

function computeMenuPosition(instance, pos, fallback) {
  const container = bodyInnerRef.value
  if (!container || typeof instance?.view?.coordsAtPos !== 'function') return fallback
  try {
    const coords = instance.view.coordsAtPos(pos)
    const rect = container.getBoundingClientRect()
    if (!rect.width && !rect.height) return fallback
    const left = Math.max(8, Math.min(coords.left - rect.left, Math.max(8, rect.width - 240)))
    const top = Math.max(4, coords.bottom - rect.top + 4)
    return { top, left }
  } catch {
    // Môi trường test jsdom không có layout thực thì giữ vị trí mặc định.
    return fallback
  }
}

function applyMentionSuggestion(candidate) {
  const instance = editor.value
  const mentionRange = activeMention.value
  if (!instance || !mentionRange || !candidate) return

  activeMention.value = null
  instance
    .chain()
    .focus()
    .insertContentAt(
      { from: mentionRange.from, to: mentionRange.to },
      [
        {
          type: 'mention',
          attrs: { token: formatMentionToken(candidate), label: candidate.name },
        },
        { type: 'text', text: ' ' },
      ],
    )
    .run()
}

function applyHashtagSuggestion(tag) {
  const instance = editor.value
  const tagRange = activeHashtag.value
  if (!instance || !tagRange || !tag?.name) return

  clearHashtagState()
  instance
    .chain()
    .focus()
    .insertContentAt(
      { from: tagRange.from, to: tagRange.to },
      [
        {
          type: 'hashtag',
          attrs: { name: tag.name },
        },
        { type: 'text', text: ' ' },
      ],
    )
    .run()
}

function handleContentLimitInput(from, to, text) {
  const instance = editor.value
  if (!instance) return false
  const replacedLength = Math.max(0, to - from)
  return instance.getHTML().length - replacedLength + text.length > limits.value.content
}

function handleContentLimitPaste(event) {
  const instance = editor.value
  if (!instance) return false
  const pasted = event?.clipboardData?.getData('text/plain') || ''
  const { from, to } = instance.state.selection
  const replacedLength = Math.max(0, to - from)
  return instance.getHTML().length - replacedLength + pasted.length > limits.value.content
}

function handleAutocompleteKeydown(event) {
  const isHashtag = !mentionSuggestions.value.length && hashtagSuggestions.value.length > 0
  const items = isHashtag ? hashtagSuggestions.value : mentionSuggestions.value
  if (!items.length) return false
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    const step = event.key === 'ArrowDown' ? 1 : -1
    highlightedSuggestion.value = (highlightedSuggestion.value + step + items.length) % items.length
    return true
  }
  if (event.key === 'Enter' || event.key === 'Tab') {
    event.preventDefault()
    if (isHashtag) {
      applyHashtagSuggestion(items[highlightedSuggestion.value])
    } else {
      applyMentionSuggestion(items[highlightedSuggestion.value])
    }
    return true
  }
  if (event.key === 'Escape') {
    event.preventDefault()
    if (isHashtag) {
      clearHashtagState()
    } else {
      activeMention.value = null
    }
    return true
  }
  return false
}

function openUrlPrompt(kind) {
  if (props.disabled || !editor.value) return
  if (activeUrlPrompt.value === kind) {
    activeUrlPrompt.value = null
    urlInput.value = ''
    return
  }
  activeUrlPrompt.value = kind
  urlInput.value = kind === 'link' ? editor.value.getAttributes('link').href || '' : ''
}

function applyUrlPrompt() {
  const instance = editor.value
  const trimmed = urlInput.value.trim()
  const kind = activeUrlPrompt.value
  activeUrlPrompt.value = null
  urlInput.value = ''
  if (!instance || !kind) return

  if (kind === 'link') {
    if (!trimmed) {
      instance.chain().focus().extendMarkRange('link').unsetLink().run()
      return
    }
    instance.chain().focus().extendMarkRange('link').setLink({ href: trimmed }).run()
    return
  }

  if (trimmed) {
    instance.chain().focus().setImage({ src: trimmed }).run()
  }
}

function cancelUrlPrompt() {
  activeUrlPrompt.value = null
  urlInput.value = ''
}

function toggleMode() {
  if (props.disabled) return
  mode.value = mode.value === 'casual' ? 'rich' : 'casual'
  if (mode.value === 'casual') {
    cancelUrlPrompt()
  }
}

onBeforeUnmount(() => {
  editor.value?.destroy()
})
</script>

<template>
  <div class="rte" :class="{ 'is-disabled': disabled, 'is-collapsed': collapsible && !isExpanded }" @click="activateEditor">
    <div v-if="editor" class="rte-toolbar" role="toolbar" aria-label="Formatting options">
      <div class="rte-group">
        <button
          type="button"
          class="rte-btn rte-btn-icon"
          :class="{ active: editor.isActive('bold') }"
          :aria-pressed="editor.isActive('bold')"
          aria-label="Bold"
          :disabled="disabled"
          title="Bold"
          @click="editor.chain().focus().toggleBold().run()"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M7 5h6a3.5 3.5 0 0 1 0 7H7zM7 12h7a3.5 3.5 0 0 1 0 7H7z" />
          </svg>
        </button>
        <button
          type="button"
          class="rte-btn rte-btn-icon"
          :class="{ active: editor.isActive('underline') }"
          :aria-pressed="editor.isActive('underline')"
          aria-label="Underline"
          :disabled="disabled"
          title="Underline"
          @click="editor.chain().focus().toggleUnderline().run()"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M7 5v6a5 5 0 0 0 10 0V5M5 19h14" />
          </svg>
        </button>
        <button
          type="button"
          class="rte-btn rte-btn-icon"
          :class="{ active: editor.isActive('italic') }"
          :aria-pressed="editor.isActive('italic')"
          aria-label="Italic"
          :disabled="disabled"
          title="Italic"
          @click="editor.chain().focus().toggleItalic().run()"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M11 5h6M7 19h6M14 5l-4 14" />
          </svg>
        </button>
        <button
          type="button"
          class="rte-btn rte-btn-icon"
          :class="{ active: editor.isActive('strike') }"
          :aria-pressed="editor.isActive('strike')"
          aria-label="Strikethrough"
          :disabled="disabled"
          title="Strikethrough"
          @click="editor.chain().focus().toggleStrike().run()"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 12h16M16 7.5c-.6-1.5-2-2.5-4-2.5-2.2 0-3.8 1.2-3.8 3 0 1.3.7 2.2 2.2 2.8M8 16.5c.6 1.5 2.1 2.5 4.2 2.5 2.3 0 4-1.2 4-3 0-.8-.3-1.4-.8-1.9" />
          </svg>
        </button>
      </div>

      <div class="rte-rich-drawer" :class="{ open: mode === 'rich' }" :aria-hidden="mode !== 'rich'">
        <div class="rte-rich-inner">
          <div class="rte-group">
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('heading', { level: 1 }) }"
              :aria-pressed="editor.isActive('heading', { level: 1 })"
              aria-label="Heading 1"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Heading 1"
              @click="editor.chain().focus().toggleHeading({ level: 1 }).run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 6v12M12 6v12M4 12h8M17 9l2-1v9M17 17h4" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('heading', { level: 2 }) }"
              :aria-pressed="editor.isActive('heading', { level: 2 })"
              aria-label="Heading 2"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Heading 2"
              @click="editor.chain().focus().toggleHeading({ level: 2 }).run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 6v12M12 6v12M4 12h8M16 10.5c.4-1 1.3-1.5 2.3-1.5 1.4 0 2.3.9 2.3 2.1 0 1-.5 1.7-1.6 2.6L16 17h4.8" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('heading', { level: 3 }) }"
              :aria-pressed="editor.isActive('heading', { level: 3 })"
              aria-label="Heading 3"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Heading 3"
              @click="editor.chain().focus().toggleHeading({ level: 3 }).run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 6v12M12 6v12M4 12h8M16 9.5c.5-.4 1.2-.5 1.9-.5 1.3 0 2.2.7 2.2 1.8 0 .9-.6 1.5-1.5 1.8 1 .2 1.7.9 1.7 1.9 0 1.2-1 2-2.4 2-.8 0-1.5-.2-2-.6" />
              </svg>
            </button>
          </div>

          <div class="rte-group">
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive({ textAlign: 'left' }) }"
              :aria-pressed="editor.isActive({ textAlign: 'left' })"
              aria-label="Align left"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Align left"
              @click="editor.chain().focus().setTextAlign('left').run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 6h16M4 12h10M4 18h14" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive({ textAlign: 'center' }) }"
              :aria-pressed="editor.isActive({ textAlign: 'center' })"
              aria-label="Align center"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Align center"
              @click="editor.chain().focus().setTextAlign('center').run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 6h16M7 12h10M5 18h14" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive({ textAlign: 'right' }) }"
              :aria-pressed="editor.isActive({ textAlign: 'right' })"
              aria-label="Align right"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Align right"
              @click="editor.chain().focus().setTextAlign('right').run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 6h16M10 12h10M6 18h14" />
              </svg>
            </button>
          </div>

          <div class="rte-group">
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('bulletList') }"
              :aria-pressed="editor.isActive('bulletList')"
              aria-label="Bullet list"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Bullet list"
              @click="editor.chain().focus().toggleBulletList().run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('orderedList') }"
              :aria-pressed="editor.isActive('orderedList')"
              aria-label="Ordered list"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Ordered list"
              @click="editor.chain().focus().toggleOrderedList().run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M10 6h10M10 12h10M10 18h10M4 6h1.5v3M4 9h3M4 13.5c0-.8.7-1.5 1.5-1.5S7 12.6 7 13.4c0 .7-.5 1.2-1.4 1.9L4 17h3" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('blockquote') }"
              :aria-pressed="editor.isActive('blockquote')"
              aria-label="Blockquote"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Blockquote"
              @click="editor.chain().focus().toggleBlockquote().run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M6 7h4v5H7a2 2 0 0 0 2 3M14 7h4v5h-3a2 2 0 0 0 2 3" />
              </svg>
            </button>
          </div>

          <div class="rte-group">
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('code') }"
              :aria-pressed="editor.isActive('code')"
              aria-label="Inline code"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Inline code"
              @click="editor.chain().focus().toggleCode().run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="m8 8-4 4 4 4M16 8l4 4-4 4" />
              </svg>
            </button>
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('codeBlock') }"
              :aria-pressed="editor.isActive('codeBlock')"
              aria-label="Code block"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Code block"
              @click="editor.chain().focus().toggleCodeBlock().run()"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <rect x="3" y="4" width="18" height="16" rx="2" />
                <path d="m9 9-3 3 3 3M15 9l3 3-3 3" />
              </svg>
            </button>
          </div>

          <div class="rte-group">
            <button
              type="button"
              class="rte-btn rte-btn-icon"
              :class="{ active: editor.isActive('link') || activeUrlPrompt === 'link' }"
              :aria-pressed="editor.isActive('link')"
              aria-label="Insert link"
              :disabled="disabled"
              :tabindex="mode === 'rich' ? 0 : -1"
              title="Insert link"
              @click="openUrlPrompt('link')"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M10 13a5 5 0 0 0 7.5.5l2-2a5 5 0 0 0-7-7l-1.2 1.2M14 11a5 5 0 0 0-7.5-.5l-2 2a5 5 0 0 0 7 7l1.2-1.2" />
              </svg>
            </button>
          </div>
        </div>
      </div>

      <button
        type="button"
        class="rte-btn rte-btn-icon rte-mode-btn"
        :class="{ active: mode === 'rich' }"
        :aria-pressed="mode === 'rich'"
        :aria-label="mode === 'rich' ? 'Collapse rich formatting' : 'Expand rich formatting'"
        :disabled="disabled"
        data-test="mode-toggle-btn"
        :title="mode === 'rich' ? 'Collapse rich formatting' : 'Expand rich formatting'"
        @click="toggleMode"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="m9 6 6 6-6 6" />
        </svg>
      </button>
    </div>

    <form v-if="activeUrlPrompt" class="rte-url-bar" data-test="url-prompt" @submit.prevent="applyUrlPrompt">
      <input
        v-model="urlInput"
        type="url"
        :placeholder="activeUrlPrompt === 'link' ? 'https://example.com (leave empty to remove)' : 'https://example.com/image.png'"
        aria-label="URL"
      />
      <button type="submit" class="btn sm p">Apply</button>
      <button type="button" class="btn sm" @click="cancelUrlPrompt">Cancel</button>
    </form>

    <div v-if="showTitle" class="rte-title-row">
      <textarea
        ref="titleInputRef"
        :value="title"
        rows="1"
        class="rte-title-input"
        data-test="rte-title-input"
        :maxlength="limits.title"
        :placeholder="titlePlaceholder"
        :disabled="disabled"
        aria-label="Title"
        @focus="activateEditor"
        @keydown.enter.prevent
        @input="handleTitleInput"
      ></textarea>
      <span class="rte-counter rte-title-counter" data-test="rte-title-counter">{{ titleLength }} / {{ limits.title }}</span>
    </div>

    <div class="rte-body-drawer" :class="{ open: !collapsible || isExpanded }" :aria-hidden="collapsible && !isExpanded">
      <div ref="bodyInnerRef" class="rte-body-inner">
        <EditorContent v-if="editor" :editor="editor" class="rte-surface" />
        <div class="rte-meta-row">
          <span class="rte-counter" :class="{ over: isContentOverLimit }" data-test="rte-content-counter">
            {{ contentLength }} / {{ limits.content }}
          </span>
        </div>
        <div
          v-if="mentionSuggestions.length"
          class="rte-mention-menu"
          role="listbox"
          aria-label="Mention suggestions"
          data-test="rte-mention-menu"
          :style="{ top: `${mentionMenuPos.top}px`, left: `${mentionMenuPos.left}px` }"
        >
          <button
            v-for="(candidate, index) in mentionSuggestions"
            :key="`${candidate.kind}-${candidate.id}`"
            type="button"
            role="option"
            class="rte-mention-item"
            :class="{ active: index === highlightedSuggestion }"
            :aria-selected="index === highlightedSuggestion"
            @mousedown.prevent="applyMentionSuggestion(candidate)"
          >
            <span class="rte-mention-name">@{{ candidate.name }}</span>
            <span v-if="candidate.kind !== 'user'" class="rte-mention-kind">{{ candidate.kind }}</span>
          </button>
        </div>
        <div
          v-else-if="hashtagSuggestions.length"
          class="rte-mention-menu"
          role="listbox"
          aria-label="Tag suggestions"
          data-test="rte-hashtag-menu"
          :style="{ top: `${hashtagMenuPos.top}px`, left: `${hashtagMenuPos.left}px` }"
        >
          <button
            v-for="(tag, index) in hashtagSuggestions"
            :key="tag.id ?? tag.name"
            type="button"
            role="option"
            class="rte-mention-item"
            :class="{ active: index === highlightedSuggestion }"
            :aria-selected="index === highlightedSuggestion"
            @mousedown.prevent="applyHashtagSuggestion(tag)"
          >
            <span class="rte-mention-name">#{{ tag.name }}</span>
            <span class="rte-mention-kind">{{ tag.postCount }}</span>
          </button>
        </div>
        <slot name="footer" />
      </div>
    </div>
  </div>
</template>

<style scoped>
.rte {
  position: relative;
  min-width: 0;
  max-width: 100%;
  border: 1px solid var(--line2);
  border-radius: var(--r);
  background: var(--s1);
}

.rte.is-disabled {
  opacity: 0.65;
}

.rte-toolbar {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: var(--s-2);
  padding: var(--s-2) var(--s-3);
  overflow-x: auto;
  background: var(--s2);
  border-bottom: 1px solid var(--line);
  border-radius: var(--r) var(--r) 0 0;
}

.rte-rich-drawer {
  display: grid;
  grid-template-columns: 0fr;
  flex: 0 0 auto;
  opacity: 0;
  overflow: hidden;
  transform: translateX(-8px);
  transform-origin: left center;
  pointer-events: none;
  transition:
    grid-template-columns 240ms var(--ease),
    opacity 180ms var(--ease),
    transform 240ms var(--ease);
}

.rte-rich-drawer.open {
  grid-template-columns: 1fr;
  opacity: 1;
  transform: translateX(0);
  pointer-events: auto;
}

.rte-rich-inner {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: var(--s-2);
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
}

.rte-mode-btn svg {
  transition: transform 220ms var(--ease);
}

.rte-mode-btn.active svg {
  transform: rotate(180deg);
}

@media (prefers-reduced-motion: reduce) {
  .rte-rich-drawer,
  .rte-mode-btn svg {
    transition: none;
  }
}

.rte-group {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding-right: var(--s-2);
  border-right: 1px solid var(--line);
}

.rte-group:last-child {
  padding-right: 0;
  border-right: 0;
}

.rte-btn {
  height: 28px;
  padding: 0 var(--s-2);
  font: 500 var(--t-xs) / 1 var(--f-head);
  color: var(--tx2);
  border-radius: var(--r-sm);
  transition: background 0.15s var(--ease), color 0.15s var(--ease);
}

.rte-btn.mono {
  font-family: var(--f-mono);
}

.rte-btn-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  padding: 0;
}

.rte-btn-icon svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
}

.rte-btn:hover:not(:disabled) {
  color: var(--tx);
  background: var(--s3);
}

.rte-btn.active {
  color: var(--ac);
  background: var(--ac-soft);
}

.rte-url-bar {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  padding: var(--s-2) var(--s-3);
  background: var(--bg);
  border-bottom: 1px solid var(--line);
}

.rte-url-bar input {
  flex: 1;
  min-width: 0;
  height: 30px;
  padding: 0 var(--s-2);
  font: 400 var(--t-xs) / 1.4 var(--f-mono);
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.rte-url-bar input:focus {
  outline: none;
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.btn.sm {
  height: 30px;
  padding: 0 var(--s-3);
  border-radius: var(--r-sm);
}

.rte-title-row {
  position: relative;
  border-bottom: 1px solid var(--line);
}

.rte-title-input {
  display: block;
  width: 100%;
  padding: var(--s-3) var(--s-4) var(--s-5);
  font: 600 18px / 1.3 var(--f-head);
  letter-spacing: -0.02em;
  color: var(--tx);
  background: transparent;
  border: 0;
  outline: none;
  resize: none;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.rte-title-counter {
  position: absolute;
  right: var(--s-4);
  bottom: var(--s-2);
  pointer-events: none;
}

.rte-title-input::placeholder {
  font-weight: 500;
  color: var(--tx2);
}

.rte-title-input:focus-visible {
  outline: none;
}

.rte.is-collapsed .rte-title-row {
  border-bottom-color: transparent;
}

.rte-meta-row {
  display: flex;
  justify-content: flex-end;
  padding: 0 var(--s-4) var(--s-2);
}

.rte-counter {
  font: 500 11px / 1 var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx2);
  white-space: nowrap;
}

.rte-counter.over {
  color: var(--bad);
}

.rte-body-drawer {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  grid-template-rows: 0fr;
  min-width: 0;
  opacity: 0;
  overflow: hidden;
  transition:
    grid-template-rows 240ms var(--ease),
    opacity 180ms var(--ease);
}

.rte-body-drawer.open {
  grid-template-rows: 1fr;
  opacity: 1;
  overflow: visible;
}

.rte-body-inner {
  position: relative;
  min-width: 0;
  max-width: 100%;
  min-height: 0;
}

.rte-surface {
  min-width: 0;
  max-width: 100%;
}

@media (prefers-reduced-motion: reduce) {
  .rte-body-drawer {
    transition: none;
  }
}

.rte-surface :deep(.tiptap) {
  min-height: 180px;
  padding: var(--s-4);
  outline: none;
}

.rte-surface :deep(.tiptap p.is-editor-empty:first-child::before) {
  content: attr(data-placeholder);
  float: left;
  height: 0;
  color: var(--tx2);
  pointer-events: none;
}

.rte-surface :deep(.tiptap) {
  /* Áp dụng rich-content trực tiếp cho vùng soạn thảo ProseMirror. */
  min-width: 0;
  max-width: 100%;
  font: 400 var(--t-sm) / 1.65 var(--f-head);
  color: var(--tx);
  overflow-wrap: anywhere;
}

.rte-surface :deep(.tiptap > *:first-child) {
  margin-top: 0;
}

.rte-surface :deep(.tiptap > *:last-child) {
  margin-bottom: 0;
}

.rte-surface :deep(.tiptap p) {
  margin: 0 0 var(--s-3);
}

.rte-surface :deep(.tiptap h1),
.rte-surface :deep(.tiptap h2),
.rte-surface :deep(.tiptap h3) {
  margin: var(--s-4) 0 var(--s-2);
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.3;
}

.rte-surface :deep(.tiptap h1) {
  font-size: 22px;
}

.rte-surface :deep(.tiptap h2) {
  font-size: 18px;
}

.rte-surface :deep(.tiptap h3) {
  font-size: 16px;
}

.rte-surface :deep(.tiptap ul),
.rte-surface :deep(.tiptap ol) {
  margin: 0 0 var(--s-3);
  padding-left: var(--s-5);
}

.rte-surface :deep(.tiptap blockquote) {
  margin: var(--s-3) 0;
  padding: var(--s-2) var(--s-4);
  border-left: 2px solid var(--ac);
  background: var(--s2);
  border-radius: 0 var(--r-sm) var(--r-sm) 0;
  color: var(--tx2);
}

.rte-surface :deep(.tiptap a) {
  color: var(--ac);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.rte-surface :deep(.tiptap img) {
  display: block;
  max-width: 100%;
  height: auto;
  margin: var(--s-3) 0;
  border-radius: var(--r-sm);
  border: 1px solid var(--line2);
}

.rte-surface :deep(.tiptap code) {
  padding: 2px 6px;
  font: 500 12.5px / 1.4 var(--f-mono);
  background: var(--s2);
  border: 1px solid var(--line);
  border-radius: var(--r-sm);
  overflow-wrap: anywhere;
  word-break: break-word;
}

.rte-surface :deep(.tiptap pre) {
  max-width: 100%;
  margin: var(--s-3) 0;
  padding: var(--s-3) var(--s-4);
  overflow-x: auto;
  background: var(--editor-bg);
  color: var(--editor-tx);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  font: 400 13px / 1.55 var(--f-mono);
  font-variant-numeric: tabular-nums;
}

.rte-surface :deep(.tiptap pre code) {
  display: block;
  padding: 0;
  background: transparent;
  color: inherit;
  border: 0;
  border-radius: 0;
  font-size: inherit;
  line-height: inherit;
  white-space: pre;
}

.rte-surface :deep(.tiptap .mention),
.rte-surface :deep(.tiptap .hashtag) {
  padding: 0 4px;
  border-radius: var(--r-sm);
  background: var(--ac-soft);
  color: var(--ac);
  font-weight: 500;
}

.rte-mention-menu {
  position: absolute;
  z-index: 20;
  display: grid;
  gap: 2px;
  min-width: 220px;
  max-width: 320px;
  padding: var(--s-1);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  box-shadow: var(--sh-card);
}

.rte-mention-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  padding: 6px var(--s-2);
  font-size: var(--t-xs);
  color: var(--tx);
  border-radius: var(--r-sm);
  text-align: left;
}

.rte-mention-item:hover,
.rte-mention-item.active {
  background: var(--ac-soft);
  color: var(--ac);
}

.rte-mention-name {
  font-weight: 500;
}

.rte-mention-kind {
  font-family: var(--f-mono);
  font-size: 11px;
  color: var(--tx2);
}
</style>
