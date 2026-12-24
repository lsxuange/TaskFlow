import { createSSRApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import AppHeader from './components/AppHeader.vue'
import TfAction from './components/TfAction.vue'

export function createApp() {
  const app = createSSRApp(App)
  app.use(createPinia())
  app.component('AppHeader', AppHeader)
  app.component('TfAction', TfAction)
  return { app }
}
