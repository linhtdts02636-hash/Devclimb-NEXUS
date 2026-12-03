import { ref } from 'vue'

// Thời gian hiển thị mặc định của toast (5 giây theo DOCS/DESIGN.md).
const TOAST_DURATION_MS = 5000

// Composable quản lý thông báo toast nổi ở cạnh dưới màn hình.
export function useToast() {
  const visible = ref(false)
  const message = ref('')
  const actionLabel = ref('')
  let actionHandler = null
  let dismissTimer = null

  function hideToast() {
    visible.value = false
    clearTimeout(dismissTimer)
    dismissTimer = null
  }

  function showToast(text, label = '', onAction = null) {
    message.value = text
    actionLabel.value = label
    actionHandler = typeof onAction === 'function' ? onAction : null
    visible.value = true

    clearTimeout(dismissTimer)
    dismissTimer = setTimeout(() => {
      visible.value = false
    }, TOAST_DURATION_MS)
  }

  function triggerAction() {
    const callback = actionHandler
    hideToast()
    if (callback) {
      callback()
    }
  }

  return {
    visible,
    message,
    actionLabel,
    showToast,
    hideToast,
    triggerAction,
  }
}
