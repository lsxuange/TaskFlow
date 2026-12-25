import { createApp } from 'vue'
import { createPinia } from 'pinia'
import 'element-plus/theme-chalk/base.css'
import 'element-plus/es/components/badge/style/css'
import 'element-plus/es/components/button/style/css'
import 'element-plus/es/components/date-picker/style/css'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/es/components/popover/style/css'
import 'element-plus/es/components/progress/style/css'
import 'element-plus/es/components/switch/style/css'
import './styles/theme.css'
import './styles/controls.css'
import App from './App.vue'
import AppHeader from './components/AppHeader.vue'
import TfAction from './components/TfAction.vue'
import TfIcon from './components/TfIcon.vue'
import { useUserStore } from './store/user'
import { onSessionExpired } from './utils/request'
import { toast } from './utils/ui'
import { TOKEN_KEY } from './utils/storage'
import router from './router'

const app = createApp(App)
app.use(createPinia())
app.component('AppHeader', AppHeader)
app.component('TfAction', TfAction)
app.component('TfIcon', TfIcon)

const user = useUserStore()
onSessionExpired(message => {
  if (!user.isLoggedIn) return
  user.clearLogin()
  toast(message)
  router.replace('/pages/login/index')
})
window.addEventListener('storage', event => {
  if (event.storageArea === localStorage && (event.key === TOKEN_KEY || event.key === null)) location.reload()
})
app.use(router)
app.mount('#app')
