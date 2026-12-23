<template>
    <div class="pm-console magic-driver-console">
        <div class="pm-toolbar">
            <magic-input v-model:value="query.keyword" :placeholder="$i('driver.placeholder.keyword')" width="150px" :onEnter="handleQuery"/>
            <magic-select :value="query.status" :options="statusOptions" width="105px" @update:value="onStatusChange"/>
            <magic-select :value="query.source" :options="sourceOptions" width="105px" @update:value="onSourceChange"/>
            <magic-button type="active" :value="$i('driver.action.search')" @onClick="handleQuery"/>
            <magic-button :value="$i('driver.action.reset')" @onClick="handleReset"/>
            <span class="pm-spacer"/>
            <magic-button :value="$i('driver.action.sync')" @onClick="handleSync"/>
            <magic-button :value="$i('driver.action.download')" @onClick="openDownload"/>
            <magic-button :value="$i('driver.action.upload')" @onClick="openUpload"/>
            <magic-button :value="$i('driver.action.batchDelete')" @onClick="handleBatchDelete"/>
        </div>
        <div class="pm-table-wrapper">
            <magic-loading :loading="loading" :style="{ minHeight: '80px' }">
                <magic-empty v-if="records.length === 0" :text="$i('driver.empty')"/>
                <table v-else class="pm-table">
                    <thead>
                        <tr>
                            <th class="pm-col-check"><magic-checkbox :value="allSelected" @update:value="toggleAll"/></th>
                            <th style="width: 100px;">{{ $i('driver.form.dbType') }}</th>
                            <th style="width: 130px;">{{ $i('driver.form.displayName') }}</th>
                            <th style="width: 80px;">{{ $i('driver.form.source') }}</th>
                            <th style="width: 90px;">{{ $i('driver.form.status') }}</th>
                            <th>{{ $i('driver.form.driverClass') }}</th>
                            <th style="width: 90px;">{{ $i('driver.form.driverVersion') }}</th>
                            <th class="pm-col-actions">{{ $i('driver.form.actions') }}</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="row in records" :key="row.id" :class="{ selected: selectedIds.includes(row.id) }">
                            <td class="pm-col-check">
                                <magic-checkbox :value="selectedIds.includes(row.id)" @update:value="checked => toggleRow(row, checked)"/>
                            </td>
                            <td :title="row.dbType">{{ row.dbType }}</td>
                            <td :title="row.displayName">{{ row.displayName || '-' }}</td>
                            <td>{{ sourceLabel(row.source) }}</td>
                            <td><span class="pm-status" :class="'pm-status-' + rowStatus(row)">{{ statusLabel(rowStatus(row)) }}</span></td>
                            <td :title="row.driverClass">{{ row.driverClass }}</td>
                            <td>{{ row.driverVersion || '-' }}</td>
                            <td class="pm-col-actions">
                                <magic-button type="link" :value="$i('driver.action.detail')" @onClick="openDetail(row)"/>
                                <magic-button v-if="needsDownload(row)" type="link" :value="rowDownloading === row.id ? $i('driver.action.downloading') : $i('driver.action.downloadDriver')" @onClick="openRowDownload(row)"/>
                                <magic-button type="link" :value="$i('driver.action.edit')" @onClick="openEdit(row)"/>
                                <magic-button type="link" :value="row.disabled ? $i('driver.action.enable') : $i('driver.action.disable')" @onClick="toggleEnable(row)"/>
                                <magic-button type="link" :value="$i('driver.action.delete')" @onClick="confirmDeleteOne(row)"/>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </magic-loading>
        </div>
        <div class="pm-pagination">
            <span class="pm-pagination-total">{{ pageTotalText }}</span>
            <magic-button :value="$i('driver.page.prev')" @onClick="prevPage"/>
            <span>{{ query.current }} / {{ totalPages }}</span>
            <magic-button :value="$i('driver.page.next')" @onClick="nextPage"/>
            <magic-select :value="query.size" :options="sizeOptions" width="65px" @update:value="onSizeChange"/>
        </div>
        <driver-detail-dialog v-model:visible="detailVisible" :driver-id="detailId"/>
        <driver-edit-dialog v-model:visible="editVisible" :driver-id="editId" @saved="load"/>
        <driver-download-dialog v-model:visible="downloadVisible" :prefill="downloadPrefill" @saved="load"/>
        <driver-upload-dialog v-model:visible="uploadVisible" @saved="load"/>
    </div>
</template>
<script setup>
import { computed, inject, nextTick, onMounted, reactive, ref } from 'vue'
import api from '../service/driver-api.js'
import { context } from '../service/context.js'
import DriverDetailDialog from './driver-detail-dialog.vue'
import DriverEditDialog from './driver-edit-dialog.vue'
import DriverDownloadDialog from './driver-download-dialog.vue'
import DriverUploadDialog from './driver-upload-dialog.vue'

const $i = inject('i18n.format')
const bus = inject('bus')
const loading = ref(false)
const syncing = ref(false)
const records = ref([])
const total = ref(0)
const selectedIds = ref([])
const detailVisible = ref(false)
const detailId = ref('')
const editVisible = ref(false)
const editId = ref('')
const downloadVisible = ref(false)
const uploadVisible = ref(false)
const downloadPrefill = ref(null)
const rowDownloading = ref('')
const query = reactive({
    keyword: '',
    status: '',
    source: '',
    current: 1,
    size: 20
})
const statusOptions = computed(() => [
    { value: '', text: $i('driver.filter.allStatus') },
    { value: 'loaded', text: $i('driver.status.loaded') },
    { value: 'builtin', text: $i('driver.status.builtin') },
    { value: 'not_loaded', text: $i('driver.status.not_loaded') },
    { value: 'missing', text: $i('driver.status.missing') },
    { value: 'disabled', text: $i('driver.status.disabled') }
])
const sourceOptions = computed(() => [
    { value: '', text: $i('driver.filter.allSource') },
    { value: 0, text: $i('driver.source.builtin') },
    { value: 1, text: $i('driver.source.download') },
    { value: 2, text: $i('driver.source.upload') }
])
const sizeOptions = [
    { value: 10, text: '10' },
    { value: 20, text: '20' },
    { value: 50, text: '50' }
]
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / query.size)))
const pageTotalText = computed(() => $i('driver.page.total', total.value))
const allSelected = computed(() => records.value.length > 0 && records.value.every(it => selectedIds.value.includes(it.id)))
const rowStatus = row => {
    if (row.disabled) {
        return 'disabled'
    }
    if (row.loaded === true) {
        return 'loaded'
    }
    if (row.builtinOnClasspath === true) {
        return 'builtin'
    }
    if (row.filePath) {
        return row.jars && row.jars.length > 0 ? 'not_loaded' : 'missing'
    }
    return 'missing'
}
const statusLabel = status => $i('driver.status.' + status)
const sourceLabel = source => {
    if (source === 0) {
        return $i('driver.source.builtin')
    }
    if (source === 1) {
        return $i('driver.source.download')
    }
    if (source === 2) {
        return $i('driver.source.upload')
    }
    return '-'
}
const isNotLogin = e => !!e && (e.code === 401 || e.status === 401)
const showError = e => {
    if (isNotLogin(e)) {
        bus.$emit(context.Message.SHOW_LOGIN)
        return
    }
    context.modal.alert((e && e.message) || 'Request failed', $i('driver.title'))
}
const isLogined = () => !context.constants || context.constants.LOGINED === true
const load = () => {
    if (!isLogined()) {
        loading.value = false
        return Promise.resolve()
    }
    loading.value = true
    selectedIds.value = []
    const keyword = (query.keyword || '').trim()
    const params = {
        current: query.current,
        size: query.size
    }
    if (keyword) {
        params.keyword = keyword
    }
    if (query.status) {
        params.status = query.status
    }
    if (query.source !== '' && query.source !== undefined && query.source !== null) {
        params.source = query.source
    }
    return api.page(params).then(res => {
        records.value = (res && res.records) || []
        total.value = (res && res.total) || 0
        const maxPage = Math.max(1, Math.ceil(total.value / query.size))
        if (query.current > maxPage) {
            query.current = maxPage
            return load()
        }
    }).catch(showError).finally(() => {
        loading.value = false
    })
}
const handleQuery = () => {
    query.current = 1
    load()
}
const handleReset = () => {
    query.keyword = ''
    query.status = ''
    query.source = ''
    query.current = 1
    load()
}
const onStatusChange = value => {
    query.status = value
    handleQuery()
}
const onSourceChange = value => {
    query.source = value
    handleQuery()
}
const onSizeChange = value => {
    query.size = Number(value) || 20
    query.current = 1
    load()
}
const prevPage = () => {
    if (query.current > 1) {
        query.current -= 1
        load()
    }
}
const nextPage = () => {
    if (query.current < totalPages.value) {
        query.current += 1
        load()
    }
}
const toggleAll = checked => {
    selectedIds.value = checked ? records.value.map(it => it.id) : []
}
const toggleRow = (row, checked) => {
    if (checked) {
        if (!selectedIds.value.includes(row.id)) {
            selectedIds.value.push(row.id)
        }
    } else {
        selectedIds.value = selectedIds.value.filter(it => it !== row.id)
    }
}
const handleSync = () => {
    if (syncing.value) {
        return
    }
    syncing.value = true
    api.syncCatalog().then(() => {
        bus.status('driver.message.synced')
        load()
    }).catch(showError).finally(() => {
        syncing.value = false
    })
}
const openDetail = row => {
    detailId.value = row.id
    detailVisible.value = true
}
const openEdit = row => {
    editId.value = row.id
    editVisible.value = true
}
const openDownload = () => {
    downloadPrefill.value = null
    downloadVisible.value = true
}
const needsDownload = row => {
    const status = rowStatus(row)
    return status === 'missing' || status === 'not_loaded'
}
const openRowDownload = row => {
    if (rowDownloading.value) {
        return
    }
    if (!row.mavenCoord) {
        downloadPrefill.value = {
            dbType: row.dbType,
            displayName: row.displayName,
            driverClass: row.driverClass,
            urlTemplate: row.urlTemplate,
            defaultPort: row.defaultPort,
            identifierQuote: row.identifierQuote,
            validationQuery: row.validationQuery,
            systemSchemas: row.systemSchemas,
            dialect: row.dialect,
            remark: row.remark
        }
        downloadVisible.value = true
        return
    }
    context.modal.confirm($i('driver.confirm.downloadTitle'), $i('driver.confirm.downloadOne', row.displayName || row.dbType), () => {
        rowDownloading.value = row.id
        api.download({
            dbType: row.dbType,
            mavenCoord: row.mavenCoord,
            driverClass: row.driverClass,
            withDependencies: true
        }).then(() => {
            bus.status('driver.message.downloaded')
            load()
        }).catch(showError).finally(() => {
            rowDownloading.value = ''
        })
    })
}
const openUpload = () => {
    uploadVisible.value = true
}
const toggleEnable = row => {
    if (row.disabled) {
        api.enable(row.id).then(() => {
            bus.status('driver.message.enabled')
            load()
        }).catch(showError)
    } else {
        context.modal.confirm($i('driver.title'), $i('driver.confirm.disable', row.displayName || row.dbType), () => {
            api.disable(row.id).then(() => {
                bus.status('driver.message.disabled')
                load()
            }).catch(showError)
        })
    }
}
const remove = ids => {
    api.remove(ids, false).then(() => {
        bus.status('driver.message.deleted')
        load()
    }).catch(e => {
        const message = (e && e.message) || ''
        if (/引用|无法删除/.test(message)) {
            context.modal.confirm($i('driver.confirm.forceTitle'), $i('driver.confirm.forceDelete', message), () => {
                api.remove(ids, true).then(() => {
                    bus.status('driver.message.deleted')
                    load()
                }).catch(showError)
            })
        } else {
            showError(e)
        }
    })
}
const confirmDeleteOne = row => {
    context.modal.confirm($i('driver.confirm.deleteTitle'), $i('driver.confirm.deleteOne', row.displayName || row.dbType), () => remove([row.id]))
}
const handleBatchDelete = () => {
    if (selectedIds.value.length === 0) {
        return
    }
    context.modal.confirm($i('driver.confirm.deleteTitle'), $i('driver.confirm.deleteMulti', selectedIds.value.length), () => remove([...selectedIds.value]))
}
onMounted(() => {
    bus.$on(context.Message.LOGINED, () => nextTick(load))
    if (isLogined()) {
        load()
    }
})
</script>
