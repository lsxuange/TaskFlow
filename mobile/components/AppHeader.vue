<template>
  <view class="tf-web-header">
    <!-- #ifdef H5 -->
    <view class="header-inner">
      <TfAction class="brand" aria-label="TaskFlow 工作台" @click="go(home)">
        <view class="tf-brand-mark" aria-hidden="true" />TaskFlow
      </TfAction>
      <nav class="nav-links" aria-label="主导航">
        <TfAction v-for="item in items" :key="item.path" class="nav-link"
          :class="{ active: activePath === item.path }" :aria-current="activePath === item.path ? 'page' : undefined"
          @click="go(item.path)">{{ item.label }}</TfAction>
      </nav>
      <view class="header-actions">
        <TfAction class="notification-action" :class="{ active: currentPath === notifications }"
          :aria-label="unread ? `通知中心，${unread} 条未读` : '通知中心'" title="通知中心" @click="go(notifications)">
          <uni-icons type="notification" size="22" color="currentColor" />
          <view v-if="unread" class="indicator" />
        </TfAction>
        <TfAction class="user-chip" :class="{ active: currentPath === profile }" aria-label="个人中心" @click="go(profile)">
          <image class="header-avatar" :src="avatar" mode="aspectFill" />
          <text class="nickname">{{ userStore.displayName || '我的' }}</text>
          <uni-icons type="right" size="13" color="currentColor" />
        </TfAction>
      </view>
    </view>
    <!-- #endif -->
  </view>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useUserStore } from '../store/user'

defineProps({ unread: { type: Number, default: 0 } })
const userStore = useUserStore()
const home = '/pages/workbench/index'
const profile = '/pages/user/index'
const notifications = '/pages/notification/list'
const items = [
  { label: '工作台', path: home },
  { label: '任务', path: '/pages/task/list' },
  { label: '需求池', path: '/pages/demand-pool/index' },
  { label: '日程', path: '/pages/schedule/index' },
  { label: '复盘', path: '/pages/review/list' },
  { label: '统计', path: '/pages/statistics/index', secondary: true }
]
const tabPages = new Set(['/pages/workbench/index', '/pages/task/list', '/pages/schedule/index', '/pages/review/list', profile])
const currentPath = ref('')
// Each cached page owns its header; read its route after UniApp has registered the page.
onMounted(() => {
  const pages = getCurrentPages()
  currentPath.value = `/${pages[pages.length - 1]?.route || ''}`
})
const activePath = computed(() => currentPath.value.replace(/\/(task|review)\/(edit|detail)$/, '/$1/list'))
const avatar = computed(() => userStore.user?.avatar || '/static/avatars/default.png')
function go(path) {
  if (path === currentPath.value) return
  if (tabPages.has(path)) uni.switchTab({ url: path })
  else uni.navigateTo({ url: path })
}
</script>

<style scoped>
.tf-web-header { display: none; }
/* #ifdef H5 */
@media screen and (min-width: 768px) {
  .tf-web-header {
    display: block;
    position: sticky;
    top: 0;
    z-index: 30;
    padding: 0 28px;
    background: rgba(238,248,255,.91);
    backdrop-filter: blur(16px);
    border-bottom: 1px solid rgba(156,196,227,.38);
  }
  .header-inner {
    display: grid;
    grid-template-columns: minmax(0,1fr) auto minmax(0,1fr);
    align-items: center;
    max-width: 1280px;
    margin: auto;
    height: calc(var(--tf-header-height) - 1px);
  }
  .header-inner .brand { justify-self: start; gap: 10px; color: #083b67; font-size: 21px; font-weight: 800; letter-spacing: -.7px; }
  .nav-links, .header-actions { display: flex; align-items: center; gap: 6px; }
  .nav-links .nav-link { padding: 10px 18px; border-radius: 999px; color: #415f78; font-size: 15px; font-weight: 500; }
  .nav-links .nav-link.active, .header-actions .active { background: var(--tf-mist-blue); color: #004f87; font-weight: 700; }
  .header-actions { justify-self: end; min-width: 0; gap: 14px; }
  .header-actions .notification-action { position: relative; flex-shrink: 0; width: 40px; height: 40px; border-radius: 50%; }
  .indicator { position: absolute; top: 6px; right: 7px; width: 10px; height: 10px; border: 2px solid white; border-radius: 50%; background: var(--tf-amber); }
  .header-actions .user-chip { min-width: 0; gap: 9px; padding: 4px 10px 4px 4px; border-radius: 24px; border: 1px solid #d2e6f5; background: rgba(255,255,255,.8); font-size: 14px; }
  .header-actions .user-chip.active { border-color: var(--tf-cobalt-blue); }
  .nickname { max-width: 105px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .header-avatar { flex: none; width: 32px; height: 32px; border-radius: 50%; }
}
@media (min-width: 768px) and (max-width: 1020px) {
  .nav-links .nav-link { padding: 10px 12px; }
  .header-actions { gap: 6px; }
  .header-actions .user-chip { padding: 4px; }
  .nickname, .user-chip :deep(.uni-icons) { display: none; }
}
@media (hover: hover) and (pointer: fine) {
  .nav-link:not(.active):hover, .header-actions .tf-action:not(.active):hover { background: #e0f0fe; color: #005d9c; }
}
/* #endif */
</style>
