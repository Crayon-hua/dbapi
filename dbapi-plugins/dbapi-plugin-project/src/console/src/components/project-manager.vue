<template>
    <div class="pm-console magic-project-console">
        <div class="pm-toolbar">
            <magic-input v-model:value="keyword" :placeholder="$i('project.placeholder.keyword')" width="180px"/>
            <magic-button :value="$i('project.action.refresh')" @onClick="load"/>
            <span class="pm-spacer"/>
            <magic-button type="active" :value="$i('project.action.add')" @onClick="openAdd"/>
        </div>
        <div class="pm-table-wrapper">
            <magic-loading :loading="loading" :style="{ minHeight: '80px' }">
                <magic-empty v-if="filtered.length === 0" :text="$i('project.empty')"/>
                <table v-else class="pm-table">
                    <thead>
                        <tr>
                            <th>{{ $i('project.table.name') }}</th>
                            <th style="width: 130px;">{{ $i('project.table.path') }}</th>
                            <th style="width: 160px;">{{ $i('project.table.basePath') }}</th>
                            <th style="width: 140px;">{{ $i('project.table.defaultDataSourceKey') }}</th>
                            <th style="width: 80px;">{{ $i('project.table.status') }}</th>
                            <th class="pm-col-actions" style="width: 130px;">{{ $i('project.table.actions') }}</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="row in filtered" :key="row.id">
                            <td :title="row.name">{{ row.name || '-' }}</td>
                            <td :title="row.path">{{ row.path || '-' }}</td>
                            <td :title="row.basePath">{{ row.basePath || '-' }}</td>
                            <td :title="row.defaultDataSourceKey">{{ row.defaultDataSourceKey || '-' }}</td>
                            <td>
                                <span class="pm-status" :class="row.status === 0 ? 'pm-status-disabled' : 'pm-status-enabled'">
                                    {{ row.status === 0 ? $i('project.status.disabled') : $i('project.status.enabled') }}
                                </span>
                            </td>
                            <td class="pm-col-actions">
                                <magic-button type="link" :value="$i('project.action.edit')" @onClick="openEdit(row)"/>
                                <magic-button type="link" :value="$i('project.action.delete')" @onClick="confirmDelete(row)"/>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </magic-loading>
        </div>
        <project-edit-dialog v-model:visible="editVisible" :project-id="editId" @saved="load"/>
    </div>
</template>
<script setup>
import { computed, inject, nextTick, onMounted, ref } from 'vue'
import api from '../service/project-api.js'
import { context } from '../service/context.js'
import ProjectEditDialog from './project-edit-dialog.vue'

const $i = inject('i18n.format')
const bus = inject('bus')
const loading = ref(false)
const keyword = ref('')
const records = ref([])
const editVisible = ref(false)
const editId = ref('')
const filtered = computed(() => {
    const kw = (keyword.value || '').trim().toLowerCase()
    if (!kw) {
        return records.value
    }
    return records.value.filter(row => [row.name, row.path, row.basePath].some(value => (value || '').toLowerCase().indexOf(kw) > -1))
})
const isNotLogin = e => !!e && (e.code === 401 || e.status === 401)
const showError = e => {
    if (isNotLogin(e)) {
        bus.$emit(context.Message.SHOW_LOGIN)
        return
    }
    context.modal.alert((e && e.message) || 'Request failed', $i('project.title'))
}
const isLogined = () => !context.constants || context.constants.LOGINED === true
const load = () => {
    if (!isLogined()) {
        loading.value = false
        return Promise.resolve()
    }
    loading.value = true
    return api.list().then(list => {
        records.value = Array.isArray(list) ? list : []
    }).catch(showError).finally(() => {
        loading.value = false
    })
}
const openAdd = () => {
    editId.value = ''
    editVisible.value = true
}
const openEdit = row => {
    editId.value = row.id
    editVisible.value = true
}
const confirmDelete = row => {
    context.modal.confirm($i('project.confirm.deleteTitle'), $i('project.confirm.deleteOne', row.name || row.path), () => {
        api.delete(row.id).then(() => {
            bus.status('project.message.deleted')
            if (context.Message && context.Message.RELOAD_PROJECTS) {
                bus.$emit(context.Message.RELOAD_PROJECTS)
            }
            load()
        }).catch(showError)
    })
}
onMounted(() => {
    bus.$on(context.Message.LOGINED, () => nextTick(load))
    if (isLogined()) {
        load()
    }
})
</script>
