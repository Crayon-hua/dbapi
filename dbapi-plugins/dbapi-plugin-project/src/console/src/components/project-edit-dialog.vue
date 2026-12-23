<template>
    <magic-dialog v-model:value="dialogVisible" :title="dialogTitle" width="900px" maxHeight="82vh" overflow="auto" padding="10px 12px">
        <magic-loading :loading="loading" :style="{ minHeight: '200px' }">
            <div v-if="form" class="pm-form-single">
                <div class="pm-form-grid">
                    <div class="pm-form-row">
                        <label>{{ $i('project.form.name') }}</label>
                        <magic-input v-model:value="form.name" :placeholder="$i('project.placeholder.name')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('project.form.path') }}</label>
                        <magic-input v-model:value="form.path" :readonly="isEdit" :placeholder="$i('project.placeholder.path')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('project.form.basePath') }}</label>
                        <magic-input v-model:value="form.basePath" :placeholder="$i('project.placeholder.basePath')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('project.form.status') }}</label>
                        <magic-select v-model:value="form.status" :options="statusOptions" width="100%"/>
                    </div>
                    <div class="pm-form-row pm-form-row-wide">
                        <label>{{ $i('project.form.defaultDataSourceKey') }}</label>
                        <magic-select v-model:value="form.defaultDataSourceKey" :options="defaultDataSourceOptions" width="100%"/>
                    </div>
                    <div class="pm-form-row pm-form-row-wide">
                        <label>{{ $i('project.form.dataSourceKeys') }}</label>
                        <div class="pm-check-row">
                            <template v-if="datasourceSelections.length > 0">
                                <span v-for="ds in datasourceSelections" :key="ds.key" class="pm-check-item">
                                    <magic-checkbox :value="isDataSourceChecked(ds.key)" @update:value="checked => toggleDataSource(ds.key, checked)"/>
                                    <span>{{ ds.name && ds.name !== ds.key ? ds.name + ' (' + ds.key + ')' : ds.key }}</span>
                                </span>
                            </template>
                            <span v-else class="pm-hint">{{ $i('project.hint.noDataSource') }}</span>
                        </div>
                    </div>
                    <div class="pm-form-row pm-form-row-wide">
                        <label>{{ $i('project.form.description') }}</label>
                        <magic-input v-model:value="form.description" :placeholder="$i('project.placeholder.description')"/>
                    </div>
                </div>
                <p class="pm-hint">{{ $i('project.hint.path') }} · {{ $i('project.hint.basePath') }} · {{ $i('project.hint.defaultDataSourceKey') }}</p>
                <p class="pm-hint">{{ $i('project.hint.dataSourceKeys') }}</p>
                <project-response-config :config="form.responseConfig" :project-code="form.path" :template-info="templateInfo"/>
                <p v-if="error" class="pm-error">{{ error }}</p>
                <div class="pm-dialog-footer">
                    <magic-button :value="$i('project.action.cancel')" @onClick="dialogVisible = false"/>
                    <magic-button type="active" :value="$i('project.action.save')" @onClick="handleSave"/>
                </div>
            </div>
            <p v-else-if="error" class="pm-error">{{ error }}</p>
        </magic-loading>
    </magic-dialog>
</template>
<script setup>
import { computed, inject, ref, watch } from 'vue'
import api from '../service/project-api.js'
import { context } from '../service/context.js'
import { createEditor, fromEditor, toEditor, validateEditor } from '../service/response-config.js'
import ProjectResponseConfig from './project-response-config.vue'

const props = defineProps({
    visible: Boolean,
    projectId: String
})
const emit = defineEmits(['update:visible', 'saved'])
const $i = inject('i18n.format')
const bus = inject('bus')
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const form = ref(null)
const templateInfo = ref(null)
const datasourceOptions = ref([])
let loadToken = 0
const dialogVisible = computed({
    get: () => props.visible,
    set: value => emit('update:visible', value)
})
const isEdit = computed(() => !!(props.projectId || (form.value && form.value.id)))
const dialogTitle = computed(() => isEdit.value ? $i('project.dialog.editTitle') : $i('project.dialog.addTitle'))
const statusOptions = computed(() => [
    { value: 1, text: $i('project.status.enabled') },
    { value: 0, text: $i('project.status.disabled') }
])
const datasourceSelections = computed(() => {
    const list = [...datasourceOptions.value]
    if (form.value) {
        form.value.dataSourceKeys.forEach(key => {
            if (key && !list.some(it => it.key === key)) {
                list.push({ key, name: key })
            }
        })
    }
    return list
})
const defaultDataSourceOptions = computed(() => {
    const options = [{ value: '', text: $i('project.option.globalDefault') }]
    const seen = {}
    datasourceSelections.value.forEach(item => {
        if (!item.key || seen[item.key]) {
            return
        }
        seen[item.key] = true
        const label = item.name && item.name !== item.key ? `${item.name} (${item.key})` : item.key
        options.push({ value: item.key, text: label })
    })
    const current = form.value && form.value.defaultDataSourceKey
    if (current && !seen[current]) {
        options.push({ value: current, text: current })
    }
    return options
})
const isDataSourceChecked = key => !!form.value && form.value.dataSourceKeys.includes(key)
const toggleDataSource = (key, checked) => {
    if (!form.value) {
        return
    }
    if (checked) {
        if (!form.value.dataSourceKeys.includes(key)) {
            form.value.dataSourceKeys.push(key)
        }
    } else {
        form.value.dataSourceKeys = form.value.dataSourceKeys.filter(it => it !== key)
    }
}
const newForm = meta => ({
    id: undefined,
    groupId: 'project:0',
    name: '',
    path: '',
    basePath: '',
    defaultDataSourceKey: '',
    dataSourceKeys: [],
    status: 1,
    description: '',
    responseConfig: createEditor(meta || {})
})
const open = () => {
    const token = ++loadToken
    error.value = ''
    form.value = null
    loading.value = true
    const detailPromise = props.projectId ? api.detail(props.projectId) : Promise.resolve(null)
    const metaPromise = api.responseTemplate().catch(() => ({}))
    const datasourcePromise = api.datasources().catch(() => [])
    Promise.all([detailPromise, metaPromise, datasourcePromise]).then(([detail, meta, datasources]) => {
        if (token !== loadToken) {
            return
        }
        templateInfo.value = meta || {}
        datasourceOptions.value = datasources || []
        if (props.projectId) {
            if (!detail) {
                throw new Error('Project not found')
            }
            form.value = {
                id: detail.id,
                groupId: detail.groupId || 'project:0',
                name: detail.name || '',
                path: detail.path || '',
                basePath: detail.basePath || '',
                defaultDataSourceKey: detail.defaultDataSourceKey || '',
                dataSourceKeys: Array.isArray(detail.dataSourceKeys) ? [...detail.dataSourceKeys] : [],
                status: detail.status === 0 ? 0 : 1,
                description: detail.description || '',
                responseConfig: toEditor(detail.responseConfig, meta || {})
            }
        } else {
            form.value = newForm(meta || {})
        }
    }).catch(e => {
        if (token === loadToken) {
            error.value = (e && e.message) || 'Request failed'
        }
    }).finally(() => {
        if (token === loadToken) {
            loading.value = false
        }
    })
}
watch(() => props.visible, visible => {
    if (visible) {
        open()
    }
}, { immediate: true })
const normalizeBasePath = value => {
    let normalized = (value || '').trim()
    if (!normalized) {
        return ''
    }
    if (!normalized.startsWith('/')) {
        normalized = '/' + normalized
    }
    normalized = normalized.replace(/\/{2,}/g, '/')
    while (normalized.length > 1 && normalized.endsWith('/')) {
        normalized = normalized.slice(0, -1)
    }
    return normalized
}
const handleSave = () => {
    if (!form.value || saving.value) {
        return
    }
    error.value = ''
    const name = (form.value.name || '').trim()
    if (!name) {
        error.value = $i('project.validate.name')
        return
    }
    const path = (form.value.path || '').trim()
    if (!path) {
        error.value = $i('project.validate.path')
        return
    }
    if (!/^[a-zA-Z0-9_-]+$/.test(path)) {
        error.value = $i('project.validate.pathFormat')
        return
    }
    const basePath = normalizeBasePath(form.value.basePath)
    if (basePath && (basePath.length < 2 || !/^\/[a-zA-Z0-9_\-/]+$/.test(basePath))) {
        error.value = $i('project.validate.basePath')
        return
    }
    const responseError = validateEditor(form.value.responseConfig, $i)
    if (responseError) {
        error.value = responseError
        return
    }
    saving.value = true
    api.save({
        id: form.value.id || undefined,
        groupId: form.value.groupId || 'project:0',
        name,
        path,
        basePath,
        defaultDataSourceKey: form.value.defaultDataSourceKey || '',
        dataSourceKeys: [...form.value.dataSourceKeys],
        status: Number(form.value.status) === 0 ? 0 : 1,
        description: form.value.description || '',
        responseConfig: fromEditor(form.value.responseConfig)
    }).then(saved => {
        bus.status('project.message.saved')
        if (context.Message && context.Message.RELOAD_PROJECTS) {
            bus.$emit(context.Message.RELOAD_PROJECTS)
        }
        emit('saved', saved)
        dialogVisible.value = false
    }).catch(e => {
        error.value = (e && e.message) || 'Request failed'
    }).finally(() => {
        saving.value = false
    })
}
</script>
