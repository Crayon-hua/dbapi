<template>
    <magic-dialog v-model:value="dialogVisible" :title="$i('driver.dialog.detailTitle')" width="620px" padding="10px 12px">
        <magic-loading :loading="loading" :style="{ minHeight: '160px' }">
            <div v-if="detail" class="pm-detail">
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.dbType') }}</label>
                    <span>{{ detail.dbType || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.displayName') }}</label>
                    <span>{{ detail.displayName || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.status') }}</label>
                    <span><span class="pm-status" :class="'pm-status-' + status">{{ statusText }}</span></span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.source') }}</label>
                    <span>{{ sourceText }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.driverClass') }}</label>
                    <span class="pm-mono">{{ detail.driverClass || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.driverVersion') }}</label>
                    <span>{{ detail.driverVersion || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.urlTemplate') }}</label>
                    <span class="pm-mono">{{ detail.urlTemplate || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.defaultPort') }}</label>
                    <span>{{ detail.defaultPort || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.mavenCoord') }}</label>
                    <span class="pm-mono">{{ detail.mavenCoord || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.sha256') }}</label>
                    <span class="pm-mono">{{ detail.sha256 || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.dialect') }}</label>
                    <span>{{ detail.dialect || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.identifierQuote') }}</label>
                    <span>{{ detail.identifierQuote || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.validationQuery') }}</label>
                    <span class="pm-mono">{{ detail.validationQuery || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.systemSchemas') }}</label>
                    <span>{{ detail.systemSchemas || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.filePath') }}</label>
                    <span class="pm-mono">{{ detail.filePath || '-' }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.jars') }}</label>
                    <span class="pm-mono">{{ jarsText }}</span>
                </div>
                <div class="pm-detail-row">
                    <label>{{ $i('driver.form.remark') }}</label>
                    <span>{{ detail.remark || '-' }}</span>
                </div>
            </div>
            <p v-else-if="error" class="pm-error">{{ error }}</p>
        </magic-loading>
    </magic-dialog>
</template>
<script setup>
import { computed, inject, ref, watch } from 'vue'
import api from '../service/driver-api.js'

const props = defineProps({
    visible: Boolean,
    driverId: String
})
const emit = defineEmits(['update:visible'])
const $i = inject('i18n.format')
const loading = ref(false)
const error = ref('')
const detail = ref(null)
const dialogVisible = computed({
    get: () => props.visible,
    set: value => emit('update:visible', value)
})
const status = computed(() => {
    const row = detail.value
    if (!row) {
        return ''
    }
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
})
const statusText = computed(() => status.value ? $i('driver.status.' + status.value) : '-')
const sourceText = computed(() => {
    const source = detail.value && detail.value.source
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
})
const jarsText = computed(() => {
    const jars = detail.value && detail.value.jars
    return jars && jars.length > 0 ? jars.join(', ') : '-'
})
watch(() => props.visible, visible => {
    if (!visible) {
        return
    }
    error.value = ''
    detail.value = null
    if (!props.driverId) {
        return
    }
    loading.value = true
    api.detail(props.driverId).then(data => {
        detail.value = data
    }).catch(e => {
        error.value = e.message
    }).finally(() => {
        loading.value = false
    })
}, { immediate: true })
</script>
