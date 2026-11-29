// Phải khớp PostAttachmentUploadService ở backend, nơi quyết định cuối cùng.
export const MAXIMUM_ATTACHMENTS = 10
export const MAXIMUM_IMAGE_BYTES = 5 * 1024 * 1024
export const MAXIMUM_FILE_BYTES = 20 * 1024 * 1024

const IMAGE_EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp', 'gif']
const FILE_EXTENSIONS = [
  'pdf', 'zip', '7z', 'txt', 'md', 'csv', 'json', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx',
  'java', 'py', 'js', 'ts', 'c', 'cpp', 'h', 'cs', 'go', 'rs', 'sql',
]

export const IMAGE_ACCEPT = IMAGE_EXTENSIONS.map((extension) => `.${extension}`).join(',')
export const ALL_ACCEPT = [...IMAGE_EXTENSIONS, ...FILE_EXTENSIONS].map((extension) => `.${extension}`).join(',')

function extensionOf(fileName) {
  const dotIndex = fileName.lastIndexOf('.')
  return dotIndex < 0 ? '' : fileName.slice(dotIndex + 1).toLowerCase()
}

export function isImageFile(file) {
  return IMAGE_EXTENSIONS.includes(extensionOf(file.name))
}

// Trả về thông báo lỗi tiếng Anh, hoặc chuỗi rỗng khi file hợp lệ.
export function describeAttachmentProblem(file, canAttachFiles) {
  const extension = extensionOf(file.name)
  const isImage = IMAGE_EXTENSIONS.includes(extension)
  if (!isImage && !FILE_EXTENSIONS.includes(extension)) {
    return `${file.name}: this file type is not allowed.`
  }
  if (!isImage && !canAttachFiles) {
    return `${file.name}: you can only attach images in this community.`
  }
  if (file.size <= 0) {
    return `${file.name}: the file is empty.`
  }
  if (isImage && file.size > MAXIMUM_IMAGE_BYTES) {
    return `${file.name}: images can be up to 5 MB.`
  }
  if (!isImage && file.size > MAXIMUM_FILE_BYTES) {
    return `${file.name}: files can be up to 20 MB.`
  }
  return ''
}
