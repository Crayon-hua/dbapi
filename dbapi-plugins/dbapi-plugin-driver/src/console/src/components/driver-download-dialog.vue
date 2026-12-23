<template>
    <magic-dialog v-model:value="dialogVisible" :title="$i('driver.dialog.downloadTitle')" width="640px" padding="10px 12px">
        <div class="pm-form-single">
            <div class="pm-form-grid">
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.dbType') }}</label>
                    <magic-input v-model:value="form.dbType" :placeholder="$i('driver.placeholder.dbType')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.mavenCoord') }}</label>
                    <magic-input v-model:value="form.mavenCoord" :placeholder="$i('driver.placeholder.mavenCoord')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.driverClass') }}</label>
                    <magic-input v-model:value="form.driverClass" :placeholder="$i('driver.placeholder.driverClass')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.displayName') }}</label>
                    <magic-input v-model:value="form.displayName" :placeholder="$i('driver.placeholder.displayName')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.sha256') }}</label>
                    <magic-input v-model:value="form.sha256" :placeholder="$i('driver.placeholder.sha256')"/>
                </div>
                <div class="pm-form-row">
                    <label>{{ $i('driver.form.withDependencies') }}</label>
                    <magic-select v-model:value="form.withDependencies" :options="booleanOptions" width="100%"/>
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
            <p v-if="error" class="pm-error">{{ error }}</p>
            <div class="pm-dialog-footer">
                <magic-button :value="$i('driver.action.cancel')" @onClick="dialogVisible = false"/>
                <magic-button type="active" :value="$i('driver.action.download')" @onClick="handleSubmit"/>
            </div>
        </div>
    </magic-dialog>
</template>
<script setup>
import { computed, inject, ref, watch } from 'vue'
import api from '../service/driver-api.js'

const props = defineProps({
    visible: Boolean,
    prefill: {
        type: Object,
        default: null
    }
})
const emit = defineEmits(['update:visible', 'saved'])
const $i = inject('i18n.format')
const bus = inject('bus')
const saving = ref(false)
const error = ref('')
const emptyForm = () => ({
    dbType: '',
    mavenCoord: '',
    driverClass: '',
    displayName: '',
    sha256: '',
    withDependencies: true,
    urlTemplate: '',
    defaultPort: '',
    identifierQuote: '',
    validationQuery: '',
    systemSchemas: '',
    dialect: '',
    remark: ''
})
const form = ref(emptyForm())
const booleanOptions = computed(() => [
    { value: true, text: $i('driver.option.yes') },
    { value: false, text: $i('driver.option.no') }
])
const dialogVisible = computed({
    get: () => props.visible,
    set: value => emit('update:visible', value)
})
watch(() => props.visible, visible => {
    if (visible) {
        const p = props.prefill || {}
        form.value = {
            ...emptyForm(),
            dbType: p.dbType || '',
            mavenCoord: p.mavenCoord || '',
            driverClass: p.driverClass || '',
            displayName: p.displayName || '',
            urlTemplate: p.urlTemplate || '',
            defaultPort: p.defaultPort || '',
            identifierQuote: p.identifierQuote || '',
            validationQuery: p.validationQuery || '',
            systemSchemas: p.systemSchemas || '',
            dialect: p.dialect || '',
            remark: p.remark || ''
        }
        error.value = ''
    }
})
const handleSubmit = () => {
    if (saving.value) {
        return
    }
    error.value = ''
    const dbType = (form.value.dbType || '').trim()
    const mavenCoord = (form.value.mavenCoord || '').trim()
    const driverClass = (form.value.driverClass || '').trim()
    if (!dbType) {
        error.value = $i('driver.validate.dbType')
        return
    }
    if (!mavenCoord) {
        error.value = $i('driver.validate.mavenCoord')
        return
    }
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
    api.download({
        ...form.value,
        dbType,
        mavenCoord,
        driverClass,
        defaultPort,
        withDependencies: form.value.withDependencies === true
    }).then(() => {
        bus.status('driver.message.downloaded')
        emit('saved')
        dialogVisible.value = false
    }).catch(e => {
        error.value = e.message
    }).finally(() => {
        saving.value = false
    })
}
</script>
