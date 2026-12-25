<template>
  <ElIcon class="tf-icon" :size="Number(size)" :color="color" aria-hidden="true">
    <component :is="icons[type] || InfoFilled" />
  </ElIcon>
</template>
<script setup>
import { ElIcon } from 'element-plus'
import {
  ArrowDown, ArrowLeft, ArrowRight, Bell, Check, CircleCheck, CircleCloseFilled, Close, Edit, Flag,
  Histogram, InfoFilled, List, Lock, Plus, RefreshRight, Search, Setting,
  User, UserFilled, View, Hide
} from '@element-plus/icons-vue'

defineProps({ type: String, size: { type: [String, Number], default: 16 }, color: String })
const icons = {
  right: ArrowRight, 'arrow-right': ArrowRight, 'arrow-left': ArrowLeft, 'arrow-down': ArrowDown,
  notification: Bell, checkmarkempty: Check, checkbox: CircleCheck, closeempty: Close, clear: CircleCloseFilled,
  compose: Edit, flag: Flag, 'flag-filled': Flag, bars: Histogram, info: InfoFilled,
  list: List, locked: Lock, plusempty: Plus, refreshempty: RefreshRight, search: Search,
  settings: Setting, person: User, staff: UserFilled, eye: View, 'eye-slash': Hide
}
</script>
