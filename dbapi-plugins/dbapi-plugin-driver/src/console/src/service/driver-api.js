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

const jsonConfig = (method, url, data, params) => ({
    url,
    method,
    params,
    data: data === undefined ? undefined : JSON.stringify(data),
    headers: {
        'Content-Type': 'application/json'
    },
    transformRequest: []
})

export default {
    page(params) {
        return context.request.execute({
            url: '/driver/page',
            method: 'get',
            params
        }).then(parse)
    },
    detail(id) {
        return context.request.execute({
            url: '/driver/detail',
            method: 'get',
            params: { id }
        }).then(parse)
    },
    list() {
        return context.request.execute({
            url: '/driver/list',
            method: 'get'
        }).then(parse)
    },
    syncCatalog() {
        return context.request.execute({
            url: '/driver/sync-catalog',
            method: 'post'
        }).then(parse)
    },
    download(payload) {
        return context.request.execute(jsonConfig('post', '/driver/download', payload)).then(parse)
    },
    update(payload) {
        return context.request.execute(jsonConfig('put', '/driver/update', payload)).then(parse)
    },
    enable(id) {
        return context.request.execute({
            url: `/driver/${encodeURIComponent(id)}/enable`,
            method: 'post'
        }).then(parse)
    },
    disable(id) {
        return context.request.execute({
            url: `/driver/${encodeURIComponent(id)}/disable`,
            method: 'post'
        }).then(parse)
    },
    remove(ids, force) {
        return context.request.execute({
            url: '/driver',
            method: 'delete',
            params: force ? { force: true } : undefined,
            data: JSON.stringify(ids),
            headers: {
                'Content-Type': 'application/json'
            },
            transformRequest: []
        }).then(parse)
    },
    upload(info, file) {
        const formData = new FormData()
        formData.append('info', JSON.stringify(info))
        formData.append('file', file, file.name)
        return context.request.execute({
            url: '/driver/upload',
            method: 'post',
            data: formData,
            headers: {
                'Content-Type': 'multipart/form-data'
            }
        }).then(parse)
    }
}
