<template>
    <magic-dialog v-model:value="dialogVisible" :title="$i('driver.dialog.uploadTitle')" width="640px" padding="10px 12px">
        <div class="pm-form-single">
            <div class="pm-form-grid">
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.dbType') }}</label>
                    <magic-input v-model:value="form.dbType" :placeholder="$i('driver.placeholder.dbType')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.driverClass') }}</label>
                    <magic-input v-model:value="form.driverClass" :placeholder="$i('driver.placeholder.driverClass')"/>
                </div>
                <div class="pm-form-row pm-form-row-wide">
                    <label>{{ $i('driver.form.file') }}</label>
                    <magic-file v-model:value="file" accept=".jar,.zip" :placeholder="$i('driver.action.chooseFile')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.driverVersion') }}</label>
                    <magic-input v-model:value="form.driverVersion" :placeholder="$i('driver.placeholder.driverVersion')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.displayName') }}</label>
                    <magic-input v-model:value="form.displayName" :placeholder="$i('driver.placeholder.displayName')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.mavenCoord') }}</label>
                    <magic-input v-model:value="form.mavenCoord" :placeholder="$i('driver.placeholder.mavenCoord')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.sha256') }}</label>
                    <magic-input v-model:value="form.sha256" :placeholder="$i('driver.placeholder.sha256')"/>
                </div>
                <div class="pm-form-row pm-form-row-wide">
                    <label>{{ $i('driver.form.urlTemplate') }}</label>
                    <magic-input v-model:value="form.urlTemplate" :placeholder="$i('driver.placeholder.urlTemplate')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.defaultPort') }}</label>
                    <magic-input v-model:value="form.defaultPort" type="number" :placeholder="$i('driver.placeholder.defaultPort')"/>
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
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.dialect') }}</label>
                    <magic-input v-model:value="form.dialect" :placeholder="$i('driver.placeholder.dialect')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.remark') }}</label>
                    <magic-input v-model:value="form.remark" :placeholder="$i('driver.placeholder.remark')"/>
                </div>
            </div>
            <p class="pm-hint">{{ $i('driver.hint.upload') }}</p>
            <p v-if="error" class="pm-error">{{ error }}</p>
            <div class="pm-dialog-footer">
                <magic-button :value="$i('driver.action.cancel')" @onClick="dialogVisible = false"/>
                <magic-button type="active" :value="$i('driver.action.upload')" @onClick="handleSubmit"/>
            </div>
        </div>
    </magic-dialog>
</template>
<script setup>
import { computed, inject, ref, watch } from 'vue'
import api from '../service/driver-api.js'

const props = defineProps({
    visible: Boolean
})
const emit = defineEmits(['update:visible', 'saved'])
const $i = inject('i18n.format')
const bus = inject('bus')
const saving = ref(false)
const error = ref('')
const file = ref(null)
const emptyForm = () => ({
    dbType: '',
    driverClass: '',
    driverVersion: '',
    displayName: '',
    mavenCoord: '',
    sha256: '',
    urlTemplate: '',
    defaultPort: '',
    identifierQuote: '',
    validationQuery: '',
    systemSchemas: '',
    dialect: '',
    remark: ''
})
const form = ref(emptyForm())
const dialogVisible = computed({
    get: () => props.visible,
    set: value => emit('update:visible', value)
})
watch(() => props.visible, visible => {
    if (visible) {
        form.value = emptyForm()
        file.value = null
        error.value = ''
    }
})
const handleSubmit = () => {
    if (saving.value) {
        return
    }
    error.value = ''
    const dbType = (form.value.dbType || '').trim()
    const driverClass = (form.value.driverClass || '').trim()
    if (!dbType) {
        error.value = $i('driver.validate.dbType')
        return
    }
    if (!driverClass) {
        error.value = $i('driver.validate.driverClass')
        return
    }
    if (!file.value) {
        error.value = $i('driver.validate.file')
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
    api.upload({
        ...form.value,
        dbType,
        driverClass,
        defaultPort
    }, file.value).then(() => {
        bus.status('driver.message.uploaded')
        emit('saved')
        dialogVisible.value = false
    }).catch(e => {
        error.value = e.message
    }).finally(() => {
        saving.value = false
    })
}
</script>
