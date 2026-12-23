<template>
    <div class="pm-response-section">
        <div class="pm-block-title">{{ $i('project.response.title') }}</div>
        <div class="pm-tabs">
            <span v-for="mode in modes" :key="mode.value" class="pm-tab" :class="{ active: config.mode === mode.value }" @click="config.mode = mode.value">
                {{ $i(mode.label) }}
            </span>
        </div>
        <div class="pm-response-codes">
            <div class="pm-response-code-item">
                <label>{{ $i('project.response.successCode') }}</label>
                <magic-input v-model:value="config.successCode" type="number"/>
            </div>
            <div class="pm-response-code-item">
                <label>{{ $i('project.response.invalidCode') }}</label>
                <magic-input v-model:value="config.invalidCode" type="number"/>
            </div>
            <div class="pm-response-code-item">
                <label>{{ $i('project.response.errorCode') }}</label>
                <magic-input v-model:value="config.errorCode" type="number"/>
            </div>
        </div>
        <div class="pm-response-editor">
            <template v-if="config.mode === 'template'">
                <div class="pm-block">
                    <div class="pm-block-title">{{ $i('project.response.templateTitle') }}</div>
                    <div v-for="(row, index) in config.templateRows" :key="index" class="pm-kv-row">
                        <magic-input v-model:value="row.key" :placeholder="$i('project.response.fieldKey')"/>
                        <magic-input v-model:value="row.value" :placeholder="$i('project.response.fieldExprPlaceholder')"/>
                        <magic-button type="link" :value="$i('project.action.remove')" @onClick="removeRow(config.templateRows, index)"/>
                    </div>
                    <div class="pm-row-actions">
                        <magic-button :value="$i('project.action.restoreDefault')" @onClick="restoreTemplate"/>
                        <magic-button type="active" :value="$i('project.action.addRow')" @onClick="addRow(config.templateRows)"/>
                    </div>
                </div>
                <div class="pm-block">
                    <div class="pm-block-title">{{ $i('project.response.pageTitle') }}</div>
                    <div v-for="(row, index) in config.pageRows" :key="index" class="pm-kv-row">
                        <magic-input v-model:value="row.key" :placeholder="$i('project.response.fieldKey')"/>
                        <magic-input v-model:value="row.value" :placeholder="$i('project.response.fieldExprPlaceholder')"/>
                        <magic-button type="link" :value="$i('project.action.remove')" @onClick="removeRow(config.pageRows, index)"/>
                    </div>
                    <div class="pm-row-actions">
                        <magic-button :value="$i('project.action.restoreDefault')" @onClick="restorePage"/>
                        <magic-button type="active" :value="$i('project.action.addRow')" @onClick="addRow(config.pageRows)"/>
                    </div>
                </div>
            </template>
            <template v-else-if="config.mode === 'script'">
                <div class="pm-block">
                    <div class="pm-block-title">{{ $i('project.response.scriptTitle') }}</div>
                    <textarea class="pm-json-input pm-response-script" :value="config.script" spellcheck="false" @input="e => config.script = e.target.value"></textarea>
                    <div class="pm-row-actions">
                        <magic-button :value="$i('project.action.restoreDefault')" @onClick="restoreScript"/>
                    </div>
                </div>
            </template>
        </div>
        <div class="pm-block">
            <div class="pm-block-title">{{ $i('project.response.previewTitle') }}</div>
            <div class="pm-response-preview">
                <div class="pm-tabs">
                    <span v-for="tab in sampleTabs" :key="tab.value" class="pm-tab" :class="{ active: sampleKind === tab.value }" @click="sampleKind = tab.value">
                        {{ $i(tab.label) }}
                    </span>
                </div>
                <div class="pm-response-preview-body">
                    <div class="pm-response-preview-col">
                        <div class="pm-response-preview-title">{{ $i('project.response.previewSample') }}</div>
                        <textarea class="pm-json-input" :value="sampleTexts[sampleKind]" spellcheck="false" @input="e => sampleTexts[sampleKind] = e.target.value"></textarea>
                    </div>
                    <div class="pm-response-preview-col">
                        <div class="pm-response-preview-title">{{ $i('project.response.previewResult') }}</div>
                        <div class="pm-json-output">{{ previewOutput || $i('project.response.emptyResult') }}</div>
                    </div>
                </div>
                <div class="pm-response-preview-actions">
                    <magic-button type="active" :value="$i('project.action.preview')" @onClick="handlePreview"/>
                    <span v-if="previewError" class="pm-error">{{ previewError }}</span>
                </div>
            </div>
            <div class="pm-response-variables">
                <span v-for="variable in variables" :key="variable.value" class="pm-tag" :title="variable.label">{{ variable.value }}</span>
            </div>
        </div>
    </div>
</template>
<script setup>
import { computed, inject, reactive, ref, watch } from 'vue'
import api from '../service/project-api.js'
import { MODE_BUILTIN, MODE_SCRIPT, MODE_TEMPLATE, fromEditor, templateDefaults } from '../service/response-config.js'

const props = defineProps({
    config: {
        type: Object,
        required: true
    },
    projectCode: String,
    templateInfo: Object
})
const $i = inject('i18n.format')
const modes = [
    { value: MODE_BUILTIN, label: 'project.response.builtin' },
    { value: MODE_TEMPLATE, label: 'project.response.template' },
    { value: MODE_SCRIPT, label: 'project.response.script' }
]
const sampleTabs = [
    { value: 'normal', label: 'project.response.sampleNormal' },
    { value: 'page', label: 'project.response.samplePage' },
    { value: 'error', label: 'project.response.sampleError' }
]
const sampleKind = ref('normal')
const sampleTexts = reactive({
    normal: '{}',
    page: '{}',
    error: '{}'
})
const previewOutput = ref('')
const previewError = ref('')
const previewing = ref(false)
watch(() => props.templateInfo, info => {
    if (!info) {
        return
    }
    sampleTexts.normal = JSON.stringify(info.sample || {}, null, 2)
    sampleTexts.page = JSON.stringify(info.pageSample || {}, null, 2)
    sampleTexts.error = JSON.stringify({ code: -1, message: 'error', data: null, isPage: false }, null, 2)
}, { immediate: true })
const variables = computed(() => (props.templateInfo && props.templateInfo.variables) || [])
const addRow = rows => rows.push({ key: '', value: '' })
const removeRow = (rows, index) => rows.splice(index, 1)
const restoreTemplate = () => {
    props.config.templateRows = templateDefaults(props.templateInfo).templateRows
}
const restorePage = () => {
    props.config.pageRows = templateDefaults(props.templateInfo).pageRows
}
const restoreScript = () => {
    props.config.script = templateDefaults(props.templateInfo).script
}
const handlePreview = () => {
    if (previewing.value) {
        return
    }
    previewError.value = ''
    let sample
    try {
        sample = JSON.parse(sampleTexts[sampleKind.value] || '{}')
        if (!sample || typeof sample !== 'object' || Array.isArray(sample)) {
            throw new Error('invalid sample')
        }
    } catch (e) {
        previewError.value = $i('project.validate.sampleJson')
        return
    }
    previewing.value = true
    api.preview({
        projectCode: (props.projectCode || '').trim(),
        responseConfig: fromEditor(props.config),
        sample
    }).then(result => {
        if (result && result.success) {
            previewOutput.value = JSON.stringify(result.result, null, 2)
        } else {
            previewOutput.value = ''
            previewError.value = (result && result.error) || $i('project.response.previewFailed')
        }
    }).catch(e => {
        previewOutput.value = ''
        previewError.value = (e && e.message) || 'Request failed'
    }).finally(() => {
        previewing.value = false
    })
}
</script>
