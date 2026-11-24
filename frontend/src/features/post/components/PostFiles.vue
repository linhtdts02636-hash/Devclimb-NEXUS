<script setup>
import { formatFileSize } from '../fileSize'

defineProps({
  // Phần tử dạng { url, name, size, contentType } lấy từ PostDTO.files.
  files: {
    type: Array,
    default: () => [],
  },
})

// Thuộc tính `download` bị trình duyệt bỏ qua với link khác origin (R2), nên file .txt/.pdf sẽ mở ra tab thay vì tải về.
// Tải nội dung về dạng blob rồi lưu với đúng tên gốc; nếu fetch bị chặn thì để link tự mở như bình thường.
async function downloadFile(event, file) {
  if (event.ctrlKey || event.metaKey || event.shiftKey || event.button === 1) return
  event.preventDefault()
  try {
    const response = await fetch(file.url)
    if (!response.ok) throw new Error(`Download failed with status ${response.status}.`)
    const objectUrl = URL.createObjectURL(await response.blob())
    const temporaryLink = document.createElement('a')
    temporaryLink.href = objectUrl
    temporaryLink.download = file.name
    document.body.appendChild(temporaryLink)
    temporaryLink.click()
    temporaryLink.remove()
    URL.revokeObjectURL(objectUrl)
  } catch {
    window.open(file.url, '_blank', 'noopener,noreferrer')
  }
}
</script>

<template>
  <div v-if="files.length" class="post-files" role="group" aria-label="Attached files">
    <a
      v-for="file in files"
      :key="file.url"
      class="post-file"
      :href="file.url"
      target="_blank"
      rel="noopener noreferrer"
      :download="file.name"
      @click="downloadFile($event, file)"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z" /><path d="M14 3v5h5" /></svg>
      <span class="post-file__name">{{ file.name }}</span>
      <small class="post-file__size">{{ formatFileSize(file.size) }}</small>
    </a>
  </div>
</template>

<style scoped>
.post-files {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  margin-top: var(--s-3);
}

.post-file {
  display: inline-flex;
  align-items: baseline;
  gap: var(--s-2);
  max-width: 100%;
  padding: 6px 10px;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--bg);
  color: var(--tx);
  font-size: var(--t-sm);
  text-decoration: none;
}

.post-file:hover {
  border-color: var(--ac);
}

.post-file svg {
  flex: none;
  align-self: center;
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
  color: var(--tx2);
}

.post-file__name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post-file__size {
  flex: none;
  line-height: inherit;
  color: var(--tx2);
  font-family: var(--f-mono);
  font-size: 11px;
}
</style>
