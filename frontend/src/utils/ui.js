import { shallowRef } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

export function toast(message, type = 'info', duration = 2200) {
  ElMessage({ message: String(message).slice(0, 50), type, duration, grouping: true, customClass: 'tf-message' })
}

export async function confirmAction(title, content, confirmButtonText = '确定') {
  try {
    await ElMessageBox.confirm(content, title, {
      confirmButtonText, cancelButtonText: '取消', showClose: false,
      // A browser Back changes the hash before the route's unsaved-edits guard resolves.
      closeOnHashChange: false, center: true, customClass: 'tf-confirm',
      confirmButtonClass: confirmButtonText === '退出' ? 'is-danger' : ''
    })
    return true
  } catch { return false }
}

export const choices = shallowRef(null)
export function choose(items) {
  finishChoice(null)
  return new Promise(resolve => { choices.value = { items, resolve } })
}
export function finishChoice(index) {
  choices.value?.resolve(index)
  choices.value = null
}
