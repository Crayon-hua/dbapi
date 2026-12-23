<template>
    <magic-dialog v-model:value="dialogVisible" :title="$i('driver.dialog.editTitle')" width="640px" padding="10px 12px">
        <magic-loading :loading="loading" :style="{ minHeight: '180px' }">
            <div v-if="form" class="pm-form-single">
                <div class="pm-form-grid">
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.dbType') }}</label>
                        <magic-input v-model:value="form.dbType" readonly/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.displayName') }}</label>
                        <magic-input v-model:value="form.displayName" :placeholder="$i('driver.placeholder.displayName')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.driverClass') }}</label>
                        <magic-input v-model:value="form.driverClass" :placeholder="$i('driver.placeholder.driverClass')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.defaultPort') }}</label>
                        <magic-input v-model:value="form.defaultPort" type="number" :placeholder="$i('driver.placeholder.defaultPort')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.dialect') }}</label>
                        <magic-input v-model:value="form.dialect" :placeholder="$i('driver.placeholder.dialect')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.disabled') }}</label>
                        <magic-select v-model:value="form.disabled" :options="disabledOptions" width="100%"/>
                    </div>
                    <div class="pm-form-row pm-form-row-wide">
                        <label>{{ $i('driver.form.urlTemplate') }}</label>
                        <magic-input v-model:value="form.urlTemplate" :placeholder="$i('driver.placeholder.urlTemplate')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.mavenCoord') }}</label>
                        <magic-input v-model:value="form.mavenCoord" :placeholder="$i('driver.placeholder.mavenCoord')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.identifierQuote') }}</label>
                        <magic-input v-model:value="form.identifierQuote"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.validationQuery') }}</label>
                        <magic-input v-model:value="form.validationQuery" :placeholder="$i('driver.placeholder.validationQuery')"/>
                    </div>
                    <div class="pm-form-row">
                        <label>{{ $i('driver.form.systemSchemas') }}</label>
                        <magic-input v-model:value="form.systemSchemas" :placeholder="$i('driver.placeholder.systemSchemas')"/>
                    </div>
                    <div class="pm-form-row pm-form-row-wide">
                        <label>{{ $i('driver.form.remark') }}</label>
                        <magic-input v-model:value="form.remark" :placeholder="$i('driver.placeholder.remark')"/>
                    </div>
                </div>
                <p v-if="error" class="pm-error">{{ error }}</p>
                <div class="pm-dialog-footer">
                    <magic-button :value="$i('driver.action.cancel')" @onClick="dialogVisible = false"/>
                    <magic-button type="active" :value="$i('driver.action.save')" @onClick="handleSave"/>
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
const emit = defineEmits(['update:visible', 'saved'])
const $i = inject('i18n.format')
const bus = inject('bus')
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const form = ref(null)
const disabledOptions = computed(() => [
    { value: false, text: $i('driver.option.no') },
    { value: true, text: $i('driver.option.yes') }
])
const dialogVisible = computed({
    get: () => props.visible,
    set: value => emit('update:visible', value)
})
const loadDetail = () => {
    error.value = ''
    form.value = null
    if (!props.driverId) {
        error.value = $i('driver.validate.dbType')
        return
    }
    loading.value = true
    api.detail(props.driverId).then(data => {
        form.value = {
            id: data.id,
            dbType: data.dbType || '',
            displayName: data.displayName || '',
            driverClass: data.driverClass || '',
            mavenCoord: data.mavenCoord || '',
            urlTemplate: data.urlTemplate || '',
            defaultPort: data.defaultPort ? String(data.defaultPort) : '',
            identifierQuote: data.identifierQuote || '',
            validationQuery: data.validationQuery || '',
            systemSchemas: data.systemSchemas || '',
            dialect: data.dialect || '',
            remark: data.remark || '',
            disabled: data.disabled === true
        }
    }).catch(e => {
        error.value = e.message
    }).finally(() => {
        loading.value = false
    })
}
watch(() => props.visible, visible => {
    if (visible) {
        loadDetail()
    }
}, { immediate: true })
const handleSave = () => {
    if (!form.value || saving.value) {
        return
    }
    error.value = ''
    const driverClass = (form.value.driverClass || '').trim()
    if (!driverClass) {
        error.value = $i('driver.validate.driverClass')
        return
    }
    let defaultPort = 0
    if (form.value.defaultPort !== '' && form.value.defaultPort !== null && form.value.defaultPort !== undefined) {
        defaultPort = Number(form.value.defaultPort)
        if (!Number.isFinite(defaultPort) || defaultPort < 0) {
            error.value = $i('driver.validate.defaultPort')
            return
        }
    }
    saving.value = true
    api.update({
        ...form.value,
        driverClass,
        defaultPort,
        disabled: form.value.disabled === true
    }).then(() => {
        bus.status('driver.message.saved')
        emit('saved')
        dialogVisible.value = false
    }).catch(e => {
        error.value = e.message
    }).finally(() => {
        saving.value = false
    })
}
</script>
