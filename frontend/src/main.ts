import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus, { ElMessage } from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import App from './App.vue'
import router from './router'
import i18n from './i18n'
import './styles/index.css'
import './styles/themes.css'
import './styles/textures.css'
import './styles/mobile.css'
import { useThemeStore } from './stores/theme'
import { setThemeNotifier } from './theme'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
app.use(router)
app.use(i18n)
app.use(ElementPlus)
setThemeNotifier((message) => {
  ElMessage({ message, type: 'warning', duration: 2400, grouping: true })
})
useThemeStore(pinia).init()
app.mount('#app')
