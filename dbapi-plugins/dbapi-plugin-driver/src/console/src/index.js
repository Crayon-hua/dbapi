import localZhCN from './i18n/zh-cn.js'
import localEn from './i18n/en.js'
import DriverManager from './components/driver-manager.vue'
import { initContext } from './service/context.js'
import './styles.css'

export default (opt) => {
    initContext(opt)
    opt.i18n.add('zh-cn', localZhCN)
    opt.i18n.add('en', localEn)
    return {
        toolbars: [{
            id: 'driver-manager',
            title: 'driver.title',
            icon: 'options',
            component: DriverManager
        }]
    }
}
