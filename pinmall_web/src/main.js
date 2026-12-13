import { createApp } from 'vue'
import { createPinia } from 'pinia'
// 组件样式由按需插件自动引入，这里只补命令式调用的样式
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import './style.css'
import './styles/ios.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)

app.use(createPinia())
app.use(router)

app.mount('#app')
