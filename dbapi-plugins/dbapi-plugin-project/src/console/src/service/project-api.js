import { context } from './context.js'

const parse = response => {
    const body = response && response.data
    if (body && body.code === 1) {
        return body.data
    }
    const error = new Error((body && body.message) || 'Request failed')
    error.code = body && body.code
    throw error
}

const jsonConfig = (method, url, data) => ({
    url,
    method,
    data: data === undefined ? undefined : JSON.stringify(data),
    headers: {
        'Content-Type': 'application/json'
    },
    transformRequest: []
})

const collectDatasourceNodes = (tree, result) => {
    if (!tree) {
        return
    }
    const items = Array.isArray(tree) ? tree : [tree]
    items.forEach(item => {
        if (!item) {
            return
        }
        const node = item.node || item
        if (node && node.key && node.parentId === undefined && !result.some(it => it.key === node.key)) {
            result.push({
                key: node.key,
                name: node.name || node.key
            })
        }
        if (item.children && item.children.length > 0) {
            collectDatasourceNodes(item.children, result)
        }
    })
}

export default {
    list() {
        return context.request.execute({
            url: '/project/list',
            method: 'get'
        }).then(parse)
    },
    detail(id) {
        return context.request.execute({
            url: '/project/detail',
            method: 'get',
            params: { id }
        }).then(parse)
    },
    save(payload) {
        return context.request.execute(jsonConfig('post', '/project/save', payload)).then(parse)
    },
    delete(id) {
        return context.request.execute(jsonConfig('post', '/project/delete', { id })).then(parse)
    },
    responseTemplate() {
        return context.request.execute({
            url: '/project/response/template',
            method: 'get'
        }).then(parse)
    },
    preview(payload) {
        return context.request.execute(jsonConfig('post', '/project/response/preview', payload)).then(parse)
    },
    datasources() {
        return context.request.execute({
            url: '/resource',
            method: 'post'
        }).then(response => {
            const body = response && response.data
            const data = body && body.code === 1 && body.data ? body.data : {}
            const result = []
            collectDatasourceNodes(data.datasource, result)
            result.sort((a, b) => (a.name + a.key).localeCompare(b.name + b.key))
            return result
        })
    }
}
