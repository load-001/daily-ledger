import { createApp } from 'vue'
import 'bootstrap/dist/css/bootstrap.min.css'
import 'bootstrap-icons/font/bootstrap-icons.css'
import './style.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)
app.use(router)
// 等路由解析完初始路径再挂载，避免在 /login 首次加载时误调 /api/auth/me 产生 401
router.isReady().then(() => app.mount('#app'))
