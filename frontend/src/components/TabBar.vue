<template>
  <nav class="tab-bar" aria-label="底部导航">
    <RouterLink v-for="{ path, meta } in tabs" :key="path" :to="path" class="tab-link">
      <img :src="`/static/tabbar/tab-${meta.tab}${$route.path === path ? '-active' : ''}.png`" alt="" />
      {{ meta.title }}
    </RouterLink>
  </nav>
</template>
<script setup>
import { tabs } from '../router'
</script>
<style scoped>
.tab-bar { display: none; }
@media (max-width: 767px) {
  .tab-bar {
    position: fixed; inset: auto 0 0; z-index: 40; display: flex;
    background: white; padding-bottom: env(safe-area-inset-bottom);
  }
  .tab-link {
    flex: 1; height: 50px; display: flex; flex-direction: column; gap: 3px;
    align-items: center; justify-content: center; text-decoration: none;
    font-size: 10px; line-height: normal; color: #607a91;
  }
  .tab-link img { width: 24px; height: 24px; }
  .router-link-active { color: var(--tf-cobalt-blue); }
}
</style>
