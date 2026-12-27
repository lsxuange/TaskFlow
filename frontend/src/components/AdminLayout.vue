<template>
  <div class="admin-shell" :class="{ 'sidebar-collapsed': collapsed, 'mobile-nav-open': mobileOpen }">
    <aside id="admin-sidebar" class="admin-sidebar" aria-label="管理后台导航">
      <div class="sidebar-brand">
        <div class="brand-main">
          <div class="tf-brand-mark" aria-hidden="true" />
          <div class="brand-copy">
            <span class="brand-name">TaskFlow</span>
            <span class="brand-sub">管理后台</span>
          </div>
        </div>
        <TfAction class="icon-btn collapse-btn" :aria-label="collapsed ? '展开侧边栏' : '收起侧边栏'"
          :title="collapsed ? '展开侧边栏' : '收起侧边栏'" @click="collapsed = !collapsed">
          <TfIcon :type="collapsed ? 'expand' : 'fold'" size="18" color="currentColor" />
        </TfAction>
        <TfAction class="icon-btn drawer-close" aria-label="关闭管理导航" @click="mobileOpen = false">
          <TfIcon type="closeempty" size="18" color="currentColor" />
        </TfAction>
      </div>
      <nav class="sidebar-nav" aria-label="管理导航">
        <span class="nav-group-label">管理导航</span>
        <TfAction v-for="item in navItems" :key="item.path" class="nav-item" :class="{ active: route.path === item.path }"
          :aria-current="route.path === item.path ? 'page' : undefined" :title="collapsed ? item.label : undefined"
          @click="go(item.path)">
          <TfIcon :type="item.icon" size="18" color="currentColor" />
          <span class="nav-label">{{ item.label }}</span>
        </TfAction>
      </nav>
      <div class="sidebar-footer">
        <TfAction class="nav-item back-item" title="返回用户工作台" @click="go(workbenchPath)">
          <TfIcon type="house" size="18" color="currentColor" />
          <span class="nav-label">返回用户工作台</span>
        </TfAction>
      </div>
    </aside>
    <div v-if="mobileOpen" class="sidebar-mask" aria-hidden="true" @click="mobileOpen = false" />
    <div class="admin-main">
      <header class="admin-topbar">
        <TfAction class="icon-btn menu-toggle" aria-label="打开管理导航" aria-controls="admin-sidebar" :aria-expanded="mobileOpen" @click="mobileOpen = true">
          <TfIcon type="menu" size="20" color="currentColor" />
        </TfAction>
        <div class="topbar-title">
          <span class="topbar-brand">TaskFlow Admin</span>
          <span class="topbar-sep" aria-hidden="true">/</span>
          <span class="topbar-page">{{ route.meta.title || '管理后台' }}</span>
        </div>
        <div class="topbar-right">
          <TfAction class="topbar-back" title="返回用户工作台" @click="go(workbenchPath)">
            <TfIcon type="house" size="16" color="currentColor" />
            <span class="back-text">返回工作台</span>
          </TfAction>
          <div class="admin-user" :title="adminTitle">
            <img class="admin-avatar" :src="avatar" alt="" />
            <div class="admin-user-copy">
              <span class="admin-name">{{ adminName }}</span>
              <span class="admin-role">{{ adminRole }}</span>
            </div>
          </div>
        </div>
      </header>
      <main class="admin-content">
        <RouterView />
      </main>
    </div>
  </div>
</template>
<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const workbenchPath = '/pages/workbench/index'
const navItems = [
  { label: '管理总览', path: '/pages/admin/overview', icon: 'grid' },
  { label: '用户管理', path: '/pages/admin/users', icon: 'staff' },
  { label: '平台统计', path: '/pages/admin/statistics', icon: 'bars' }
]
const collapsed = ref(false)
const mobileOpen = ref(false)
const isAdmin = computed(() => userStore.isAdmin)
const adminName = computed(() => userStore.displayName || (isAdmin.value ? '管理员' : '用户'))
const username = computed(() => userStore.user?.username || '')
const adminRole = computed(() => {
  const role = isAdmin.value ? '管理员' : '普通用户'
  return username.value && username.value !== adminName.value ? `${role} · @${username.value}` : role
})
const adminTitle = computed(() => adminName.value + (username.value ? ` (@${username.value})` : ''))
const avatar = computed(() => userStore.user?.avatar || '/static/avatars/default.png')

function go(path) {
  mobileOpen.value = false
  if (path !== route.path) router.push(path)
}
function onKeydown(event) {
  if (event.key === 'Escape' && mobileOpen.value) mobileOpen.value = false
}
watch(() => route.fullPath, () => { mobileOpen.value = false })
onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>
<style scoped>
.admin-shell {
  --admin-sidebar-width: 248px;
  min-height: 100vh;
  display: flex;
  background: #f3f7fb;
  color: #17324d;
  font-size: 14px;
  line-height: 1.5;
}
.admin-shell.sidebar-collapsed { --admin-sidebar-width: 76px; }
.admin-sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 60;
  width: var(--admin-sidebar-width);
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #102a43 0%, #0f2237 100%);
  color: #c4d7e8;
  box-shadow: 4px 0 22px rgba(9, 30, 52, .12);
  transition: width .2s var(--tf-ease), transform .22s var(--tf-ease), visibility .22s;
}
.admin-main {
  flex: 1;
  min-width: 0;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  margin-left: var(--admin-sidebar-width);
  transition: margin-left .2s var(--tf-ease);
}
.sidebar-brand { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 20px 14px 16px 16px; }
.brand-main { display: flex; align-items: center; gap: 11px; min-width: 0; }
.brand-copy { display: flex; flex-direction: column; min-width: 0; line-height: 1.2; }
.brand-name { color: #fff; font-size: 17px; font-weight: 800; letter-spacing: -.02em; }
.brand-sub { margin-top: 4px; color: #8fb0cb; font-size: 11px; letter-spacing: .04em; }
.icon-btn { display: inline-flex; align-items: center; justify-content: center; flex: none; width: 34px; height: 34px; border-radius: 9px; color: #9fbcd5; }
.icon-btn:hover { background: rgba(255, 255, 255, .1); color: #fff; }
.drawer-close, .menu-toggle, .sidebar-mask { display: none; }
.sidebar-nav { flex: 1; min-height: 0; overflow-y: auto; padding: 6px 14px 14px; display: flex; flex-direction: column; gap: 5px; }
.nav-group-label { padding: 4px 10px 8px; color: #7e9ab3; font-size: 11px; font-weight: 600; letter-spacing: .08em; }
.nav-item {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  height: 44px;
  padding: 0 13px;
  border-radius: 10px;
  color: #b9cee0;
  font-size: 14px;
  font-weight: 500;
  text-align: left;
  transition: background .15s ease, color .15s ease;
}
.nav-item:hover { background: rgba(255, 255, 255, .07); color: #fff; }
.nav-item.active {
  color: #fff;
  font-weight: 650;
  background: linear-gradient(90deg, rgba(56, 169, 255, .26), rgba(56, 169, 255, .08));
  box-shadow: inset 3px 0 0 #38a9ff;
}
.nav-label { min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.sidebar-footer { flex: none; padding: 12px 14px 18px; border-top: 1px solid rgba(255, 255, 255, .08); }
.back-item { color: #a9c3d9; }
.sidebar-collapsed .sidebar-brand { flex-direction: column; justify-content: center; gap: 12px; padding: 18px 10px 14px; }
.sidebar-collapsed .brand-copy, .sidebar-collapsed .nav-group-label, .sidebar-collapsed .nav-label { display: none; }
.sidebar-collapsed .sidebar-nav { padding: 8px 12px 12px; }
.sidebar-collapsed .sidebar-footer { padding: 12px 12px 18px; }
.sidebar-collapsed .nav-item { justify-content: center; padding: 0; }

.admin-topbar {
  position: sticky;
  top: 0;
  z-index: 40;
  display: flex;
  align-items: center;
  gap: 16px;
  height: 68px;
  padding: 0 28px;
  background: rgba(255, 255, 255, .93);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #e0e9f2;
}
.topbar-title { display: flex; align-items: center; gap: 10px; min-width: 0; }
.topbar-brand { flex: none; color: #0f2f4d; font-size: 15px; font-weight: 750; letter-spacing: -.01em; }
.topbar-sep { color: #b3c4d5; }
.topbar-page { min-width: 0; color: #51697f; font-size: 14px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.topbar-right { margin-left: auto; display: flex; align-items: center; gap: 14px; min-width: 0; }
.topbar-back {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex: none;
  height: 36px;
  padding: 0 12px;
  border: 1px solid #dce8f2;
  border-radius: 10px;
  background: #fff;
  color: #37556f;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}
.topbar-back:hover { background: #f2f9ff; color: #0065ad; border-color: #b9d8ef; }
.admin-user { display: flex; align-items: center; gap: 10px; min-width: 0; padding: 4px 12px 4px 4px; border: 1px solid #e1ebf3; border-radius: 999px; background: #f8fbfe; }
.admin-avatar { flex: none; width: 34px; height: 34px; border-radius: 50%; background: #dcebf7; }
.admin-user-copy { display: flex; flex-direction: column; min-width: 0; line-height: 1.25; }
.admin-name { max-width: 140px; color: #17324d; font-size: 13px; font-weight: 650; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.admin-role { max-width: 170px; color: #6c8499; font-size: 11px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.admin-content { flex: 1; min-width: 0; padding: 26px 28px 44px; }

@media (max-width: 960px) {
  .admin-shell, .admin-shell.sidebar-collapsed { --admin-sidebar-width: 0px; }
  .admin-sidebar, .admin-shell.sidebar-collapsed .admin-sidebar {
    width: 268px;
    transform: translateX(-100%);
    visibility: hidden;
    box-shadow: 12px 0 36px rgba(9, 30, 52, .24);
  }
  .mobile-nav-open .admin-sidebar { transform: translateX(0); visibility: visible; }
  .mobile-nav-open .sidebar-mask { display: block; position: fixed; inset: 0; z-index: 55; background: rgba(9, 24, 40, .45); }
  .collapse-btn { display: none; }
  .drawer-close, .menu-toggle { display: inline-flex; }
  .menu-toggle { color: #35556f; }
  .menu-toggle:hover { background: #eef6fd; color: #0065ad; }
  .admin-shell.sidebar-collapsed .sidebar-brand { flex-direction: row; justify-content: space-between; gap: 10px; padding: 20px 14px 16px 16px; }
  .admin-shell.sidebar-collapsed .brand-copy { display: flex; }
  .admin-shell.sidebar-collapsed .nav-group-label { display: block; }
  .admin-shell.sidebar-collapsed .nav-label { display: inline; }
  .admin-shell.sidebar-collapsed .sidebar-nav { padding: 6px 14px 14px; }
  .admin-shell.sidebar-collapsed .sidebar-footer { padding: 12px 14px 18px; }
  .admin-shell.sidebar-collapsed .nav-item { justify-content: flex-start; padding: 0 13px; }
}
@media (max-width: 720px) {
  .admin-topbar { height: 60px; padding: 0 14px; gap: 10px; }
  .topbar-sep, .topbar-page { display: none; }
  .topbar-right { gap: 8px; }
  .topbar-back { width: 36px; padding: 0; }
  .back-text { display: none; }
  .admin-user { gap: 7px; padding-right: 9px; }
  .admin-name { max-width: 96px; }
  .admin-role { max-width: 112px; }
  .admin-content { padding: 16px 14px 32px; }
}
</style>
