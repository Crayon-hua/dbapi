import localZhCN from './i18n/zh-cn.js'
import localEn from './i18n/en.js'
import ProjectManager from './components/project-manager.vue'
import { initContext } from './service/context.js'
import './styles.css'

export default (opt) => {
    initContext(opt)
    opt.i18n.add('zh-cn', localZhCN)
    opt.i18n.add('en', localEn)
    return {
        headerActions: [{
            id: 'project-manager',
            title: 'project.title',
            icon: 'options',
            component: ProjectManager
        }]
    }
}
