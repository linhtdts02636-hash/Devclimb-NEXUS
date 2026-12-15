// Bộ lọc HTML an toàn cho nội dung bài viết từ trình soạn thảo văn bản đa dạng thức (Tiptap).

const RICH_HTML_TAG_PATTERN = /<\/?(p|h[1-6]|strong|em|u|s|blockquote|ul|ol|li|pre|code|a|img|hr|br|span)\b[^>]*>/i
const MENTION_TOKEN_EXACT = /^@\[([^\]]{1,100})\]\((u|r|e):(\d+)\)$/
const MENTION_TOKEN_GLOBAL = /@\[([^\]]{1,100})\]\((u|r|e):(\d+)\)/g
const HASHTAG_NAME_EXACT = /^[a-zA-Z0-9_-]{1,50}$/
const HASHTAG_TOKEN_GLOBAL = /(^|\s)#([a-zA-Z0-9_-]{1,50})(?=$|[\s.,!?;:)\]}"'])/g

const ALLOWED_TAGS = new Set([
  'P',
  'H1',
  'H2',
  'H3',
  'H4',
  'H5',
  'H6',
  'STRONG',
  'B',
  'EM',
  'I',
  'U',
  'S',
  'DEL',
  'BLOCKQUOTE',
  'UL',
  'OL',
  'LI',
  'PRE',
  'CODE',
  'A',
  'IMG',
  'HR',
  'BR',
])

const BLOCKED_TAGS = new Set(['SCRIPT', 'STYLE', 'IFRAME', 'OBJECT', 'EMBED', 'SVG', 'MATH'])
const ALLOWED_ALIGNMENTS = new Set(['left', 'center', 'right', 'justify'])

export function isRichHtml(content) {
  return typeof content === 'string' && RICH_HTML_TAG_PATTERN.test(content)
}

function isSafeUrl(url, allowDataImage = false) {
  if (typeof url !== 'string') return false
  const trimmed = url.trim()
  if (!trimmed) return false
  if (trimmed.startsWith('/') || trimmed.startsWith('#')) return true
  if (allowDataImage && /^data:image\/(png|jpeg|jpg|webp|gif);base64,/i.test(trimmed)) return true
  try {
    const parsed = new URL(trimmed)
    return parsed.protocol === 'http:' || parsed.protocol === 'https:' || parsed.protocol === 'mailto:'
  } catch {
    return false
  }
}

function createMentionElement(doc, name, kind, id) {
  if (kind === 'u') {
    const link = doc.createElement('a')
    link.className = 'mention'
    link.setAttribute('href', `/user/${id}`)
    link.textContent = `@${name}`
    return link
  }
  const span = doc.createElement('span')
  span.className = 'mention'
  span.textContent = `@${name}`
  return span
}

function createHashtagElement(doc, name) {
  const span = doc.createElement('span')
  span.className = 'hashtag'
  span.textContent = `#${name}`
  return span
}

function sanitizeAttributes(element) {
  const tag = element.tagName
  const align = element.style?.textAlign
  const attrs = [...element.attributes]

  for (const attr of attrs) {
    element.removeAttribute(attr.name)
  }

  if (align && ALLOWED_ALIGNMENTS.has(align)) {
    element.style.textAlign = align
  }

  if (tag === 'A') {
    const href = attrs.find((attr) => attr.name.toLowerCase() === 'href')?.value
    if (isSafeUrl(href, false)) {
      element.setAttribute('href', href.trim())
      element.setAttribute('target', '_blank')
      element.setAttribute('rel', 'noopener noreferrer')
    }
  } else if (tag === 'IMG') {
    const src = attrs.find((attr) => attr.name.toLowerCase() === 'src')?.value
    const alt = attrs.find((attr) => attr.name.toLowerCase() === 'alt')?.value
    if (isSafeUrl(src, true)) {
      element.setAttribute('src', src.trim())
      if (alt) element.setAttribute('alt', alt)
    } else {
      element.remove()
    }
  }
}

function replaceInlineTokensInTextNode(textNode, doc) {
  const text = textNode.nodeValue || ''
  if (!text.includes('@[') && !text.includes('#')) return

  const mentionMatches = text.includes('@[') ? [...text.matchAll(MENTION_TOKEN_GLOBAL)] : []
  if (mentionMatches.length) {
    const fragment = doc.createDocumentFragment()
    let lastIndex = 0
    for (const match of mentionMatches) {
      if (match.index > lastIndex) {
        appendTextWithHashtags(fragment, doc, text.slice(lastIndex, match.index))
      }
      fragment.appendChild(createMentionElement(doc, match[1], match[2], match[3]))
      lastIndex = match.index + match[0].length
    }
    if (lastIndex < text.length) {
      appendTextWithHashtags(fragment, doc, text.slice(lastIndex))
    }
    textNode.replaceWith(fragment)
    return
  }

  const hashtagMatches = [...text.matchAll(HASHTAG_TOKEN_GLOBAL)]
  if (!hashtagMatches.length) return
  const fragment = doc.createDocumentFragment()
  appendTextWithHashtags(fragment, doc, text)
  textNode.replaceWith(fragment)
}

function appendTextWithHashtags(fragment, doc, segment) {
  if (!segment) return
  const matches = [...segment.matchAll(HASHTAG_TOKEN_GLOBAL)]
  if (!matches.length) {
    fragment.appendChild(doc.createTextNode(segment))
    return
  }
  let lastIndex = 0
  for (const match of matches) {
    const hashStart = match.index + match[1].length
    if (hashStart > lastIndex) {
      fragment.appendChild(doc.createTextNode(segment.slice(lastIndex, hashStart)))
    }
    fragment.appendChild(createHashtagElement(doc, match[2]))
    lastIndex = hashStart + 1 + match[2].length
  }
  if (lastIndex < segment.length) {
    fragment.appendChild(doc.createTextNode(segment.slice(lastIndex)))
  }
}

function sanitizeNode(node, doc, insideCode = false) {
  for (const child of [...node.childNodes]) {
    if (child.nodeType === 3) {
      if (!insideCode) replaceInlineTokensInTextNode(child, doc)
      continue
    }
    if (child.nodeType !== 1) continue

    const tag = child.tagName.toUpperCase()
    if (BLOCKED_TAGS.has(tag)) {
      child.remove()
      continue
    }

    // Chuyển <span data-mention="@[Tên](u:ID)"> thành chip/link mention an toàn.
    if (tag === 'SPAN' && child.hasAttribute('data-mention')) {
      const match = MENTION_TOKEN_EXACT.exec(child.getAttribute('data-mention') || '')
      if (match) {
        child.replaceWith(createMentionElement(doc, match[1], match[2], match[3]))
        continue
      }
    }

    // Chuyển <span data-hashtag="tag"> thành chip #tag an toàn giống mention.
    if (tag === 'SPAN' && child.hasAttribute('data-hashtag')) {
      const tagName = (child.getAttribute('data-hashtag') || '').trim()
      if (HASHTAG_NAME_EXACT.test(tagName)) {
        child.replaceWith(createHashtagElement(doc, tagName))
        continue
      }
    }

    const childInsideCode = insideCode || tag === 'CODE' || tag === 'PRE'
    sanitizeNode(child, doc, childInsideCode)

    if (!ALLOWED_TAGS.has(tag)) {
      const fragment = doc.createDocumentFragment()
      while (child.firstChild) {
        fragment.appendChild(child.firstChild)
      }
      child.replaceWith(fragment)
      continue
    }

    sanitizeAttributes(child)
  }
}

export function sanitizeRichHtml(html) {
  if (typeof html !== 'string' || !html.trim()) return ''
  if (typeof DOMParser === 'undefined') return html

  const doc = new DOMParser().parseFromString(html, 'text/html')
  sanitizeNode(doc.body, doc)
  return doc.body.innerHTML
}
