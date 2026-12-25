import { onMounted, onActivated, onDeactivated, onBeforeUnmount, ref } from 'vue'

export const pullHint = ref('')
const threshold = 72

export function nearBottom(element) {
  return element.scrollHeight - element.clientHeight - element.scrollTop <= 50
}

// A cached tab must not react to scroll/touch events from another route.
export function usePageScroll(refresh, loadMore) {
  let start, distance = 0, refreshing = false, attached = false
  function onScroll() {
    if (!refreshing && nearBottom(document.documentElement)) loadMore()
  }
  function begin(event) {
    cancel()
    if (refreshing || window.scrollY > 0 || event.touches.length !== 1) return
    if (event.target.closest('input, textarea, select, .el-overlay, .el-popper, .scroll-y')) return
    start = event.touches[0]
  }
  function drag(event) {
    if (!start) return
    const touch = event.touches[0]
    const dy = touch.clientY - start.clientY
    if (event.touches.length !== 1 || window.scrollY > 0 || dy < 0 || Math.abs(touch.clientX - start.clientX) > dy) {
      cancel()
      return
    }
    if (event.cancelable) event.preventDefault()
    distance = dy
    pullHint.value = dy >= threshold ? '松开刷新' : '下拉刷新'
  }
  function cancel() {
    start = null
    distance = 0
    if (!refreshing) pullHint.value = ''
  }
  async function release() {
    if (!start || refreshing) return
    const trigger = distance >= threshold
    cancel()
    if (!trigger) return
    refreshing = true
    pullHint.value = '正在刷新…'
    try { await refresh() } finally {
      refreshing = false
      if (attached) pullHint.value = ''
    }
  }
  function attach() {
    if (attached) return
    attached = true
    if (loadMore) window.addEventListener('scroll', onScroll, { passive: true })
    window.addEventListener('touchstart', begin, { passive: true })
    window.addEventListener('touchmove', drag, { passive: false })
    window.addEventListener('touchend', release)
    window.addEventListener('touchcancel', cancel)
  }
  function detach() {
    if (!attached) return
    attached = false
    window.removeEventListener('scroll', onScroll)
    window.removeEventListener('touchstart', begin)
    window.removeEventListener('touchmove', drag)
    window.removeEventListener('touchend', release)
    window.removeEventListener('touchcancel', cancel)
    cancel()
    pullHint.value = ''
  }
  onMounted(attach)
  onActivated(attach)
  onDeactivated(detach)
  onBeforeUnmount(detach)
}
