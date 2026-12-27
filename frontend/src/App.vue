<template>
  <ElConfigProvider :locale="zhCn">
    <div class="app-shell" :class="{ 'has-tabs': $route.meta.tab }">
      <div v-if="pullHint" class="refresh-hint" role="status">{{ pullHint }}</div>
      <RouterView v-slot="{ Component, route }">
        <KeepAlive v-if="user.isLoggedIn" :key="user.token">
          <component :is="Component" v-if="route.meta.tab" :key="route.path" />
        </KeepAlive>
        <component :is="Component" v-if="!route.meta.tab" :key="route.meta.admin ? '/pages/admin' : route.meta.consumeQuery ? route.path : route.fullPath" />
      </RouterView>
      <TabBar v-if="$route.meta.tab" />
    </div>
    <ElDialog :model-value="Boolean(choices)" title="选择操作" class="tf-popup tf-popup-bottom action-sheet"
      :show-close="false" align-center append-to-body transition="sheet-slide" @close="finishChoice(null)">
      <TfAction v-for="(label, i) in choices?.items" :key="label" @click="finishChoice(i)">{{ label }}</TfAction>
      <TfAction class="cancel" @click="finishChoice(null)">取消</TfAction>
    </ElDialog>
  </ElConfigProvider>
</template>
<script setup>
import { ElConfigProvider, ElDialog } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import TabBar from './components/TabBar.vue'
import { choices, finishChoice } from './utils/ui'
import { pullHint } from './composables/pageScroll'
import { useUserStore } from './store/user'

const user = useUserStore()
</script>
