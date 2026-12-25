<template>
  <TfPopup ref="popup" title="修改昵称" background="#FFFFFF" radius="20px 20px 0 0" :dismissible="!saving">
    <div class="profile-sheet">
      <span class="sheet-title">修改昵称</span><span class="hint">昵称为 1～50 个字符</span>
      <input v-model="nickname" :disabled="saving" :maxlength="50" class="nickname-input" placeholder="请输入昵称" enterkeyhint="done" @keyup.enter="save" @input="error = ''" />
      <span v-if="error" class="field-error">{{ error }}</span>
      <div class="actions"><TfAction class="tf-btn tf-btn-plain" :disabled="saving" @click="popup.close()">取消</TfAction><TfAction class="tf-btn tf-btn-primary" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存' }}</TfAction></div>
    </div>
  </TfPopup>
</template>
<script setup>
import TfPopup from './TfPopup.vue'
import { toast } from '../utils/ui'
import { ref } from 'vue'
import { updateProfile } from '../api/user'
import { useUserStore } from '../store/user'
const userStore = useUserStore()
const popup = ref(null), nickname = ref(''), saving = ref(false), error = ref('')
let original = '', openVersion = 0
function open() {
  if (saving.value) return
  ++openVersion
  original = userStore.user?.nickname || ''
  nickname.value = original; error.value = ''; popup.value.open()
}
defineExpose({ open })
async function save() {
  if (saving.value) return
  if (!nickname.value.trim() || nickname.value.length > 50) { error.value = '昵称不能为空且长度需为 1～50 个字符'; return }
  if (nickname.value === original) { popup.value.close(); return }
  const version = openVersion, token = userStore.token
  saving.value = true; error.value = ''
  try {
    const profile = await updateProfile({ nickname: nickname.value })
    if (token !== userStore.token || version !== openVersion) return
    userStore.setUser(profile); popup.value.close()
    toast('昵称已更新', 'success')
  } catch (failure) { if (token === userStore.token && !failure.staleSession) error.value = failure.message || '保存失败，请重试' }
  finally { saving.value = false }
}
</script>
<style scoped>
.profile-sheet { max-width: 560px; padding: 24px 18px; margin: 0 auto; }
.sheet-title { font-size: 18px; font-weight: 700; }
.hint { display: block; margin: 8px 0 14px; font-size: 13px; color: var(--tf-muted); }
.nickname-input { height: 46px; border-radius: 10px; padding: 0 12px; background: #f6fbff; border: 1px solid var(--tf-line); font-size: 15px; }
.nickname-input:focus-within { border-color: var(--tf-cobalt-blue); }
.actions { display: flex; gap: 12px; margin-top: 18px; }
.actions .tf-btn { flex: 1; }
</style>
