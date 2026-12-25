import { onBeforeUnmount, onMounted, ref } from 'vue'

export function usePointerMotion(update) {
  const target = ref(null)
  let element, enabled, frame = null
  function cancel() {
    if (frame !== null) window.cancelAnimationFrame(frame)
    frame = null
  }
  function leave() {
    cancel()
    element.style.removeProperty('--tf-x')
    element.style.removeProperty('--tf-y')
  }
  function move({ pointerType, clientX, clientY }) {
    if (!enabled.matches || pointerType !== 'mouse') return
    cancel()
    frame = window.requestAnimationFrame(() => {
      frame = null
      if (!element.isConnected || !enabled.matches) return
      const rect = element.getBoundingClientRect()
      update(element.style, clientX - rect.left, clientY - rect.top, rect)
    })
  }
  onMounted(() => {
    if (typeof window === 'undefined' || !window.requestAnimationFrame || !window.cancelAnimationFrame || !window.matchMedia) return
    element = target.value.$el ?? target.value
    enabled = window.matchMedia('(hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)')
    element.addEventListener('pointermove', move, { passive: true })
    element.addEventListener('pointerleave', leave)
    element.addEventListener('pointercancel', leave)
    element.addEventListener('blur', leave)
    enabled.addEventListener?.('change', leave)
  })
  onBeforeUnmount(() => {
    if (!element) return
    cancel()
    element.removeEventListener('pointermove', move)
    element.removeEventListener('pointerleave', leave)
    element.removeEventListener('pointercancel', leave)
    element.removeEventListener('blur', leave)
    enabled.removeEventListener?.('change', leave)
  })
  return target
}
