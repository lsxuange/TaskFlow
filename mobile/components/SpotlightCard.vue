<template>
  <view ref="target" class="spotlight-card tf-card"><slot /></view>
</template>

<script setup>
import { usePointerMotion } from '../utils/motion'

const target = usePointerMotion((style, x, y) => {
  style.setProperty('--tf-x', `${x}px`)
  style.setProperty('--tf-y', `${y}px`)
})
</script>

<style scoped>
.spotlight-card { position: relative; isolation: isolate; overflow: hidden; }
@media (hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference) {
  .spotlight-card::after {
    content: '';
    position: absolute;
    pointer-events: none;
    z-index: -1;
    width: 300px;
    height: 300px;
    left: -150px;
    top: -150px;
    background: radial-gradient(circle, rgba(3,141,236,.12), transparent 71%);
    transform: translate3d(var(--tf-x, -200px), var(--tf-y, -200px), 0);
    opacity: 0;
    transition: opacity var(--tf-motion-fast) ease;
  }
  .spotlight-card:hover::after { opacity: 1; }
}
</style>
