export const MODE_BUILTIN = 'builtin'
export const MODE_TEMPLATE = 'template'
export const MODE_SCRIPT = 'script'

const mapToRows = map => Object.keys(map || {}).map(key => ({
    key,
    value: map[key] == null ? '' : String(map[key])
}))

const rowsToMap = rows => {
    const result = {}
    ;(rows || []).forEach(row => {
        const key = (row && row.key || '').trim()
        if (key) {
            result[key] = row.value == null ? '' : String(row.value)
        }
    })
    return result
}

const numberText = (value, defaultValue) => {
    if (value === null || value === undefined || value === '') {
        return String(defaultValue)
    }
    return String(value)
}

export const templateDefaults = templateInfo => ({
    templateRows: mapToRows((templateInfo && templateInfo.defaultTemplate) || { code: 'code', message: 'message', data: 'data' }),
    pageRows: mapToRows((templateInfo && templateInfo.defaultPageMapping) || { total: 'data.total', rows: 'data.list' }),
    script: (templateInfo && templateInfo.defaultScript) || ''
})

export const createEditor = templateInfo => {
    const defaults = templateDefaults(templateInfo)
    return {
        mode: MODE_BUILTIN,
        successCode: '1',
        invalidCode: '0',
        errorCode: '-1',
        templateRows: defaults.templateRows,
        pageRows: defaults.pageRows,
        script: defaults.script
    }
}

export const toEditor = (config, templateInfo) => {
    const defaults = templateDefaults(templateInfo)
    if (!config) {
        return createEditor(templateInfo)
    }
    const hasTemplate = config.template && Object.keys(config.template).length > 0
    const hasPage = config.page && Object.keys(config.page).length > 0
    return {
        mode: config.mode || MODE_BUILTIN,
        successCode: numberText(config.successCode, 1),
        invalidCode: numberText(config.invalidCode, 0),
        errorCode: numberText(config.errorCode, -1),
        templateRows: hasTemplate ? mapToRows(config.template) : defaults.templateRows,
        pageRows: hasPage ? mapToRows(config.page) : defaults.pageRows,
        script: config.script ? String(config.script) : defaults.script
    }
}

export const validateEditor = (editor, $i) => {
    const modes = [MODE_BUILTIN, MODE_TEMPLATE, MODE_SCRIPT]
    if (!editor || modes.indexOf(editor.mode) < 0) {
        return $i('project.validate.responseMode')
    }
    const codes = [
        ['successCode', editor.successCode],
        ['invalidCode', editor.invalidCode],
        ['errorCode', editor.errorCode]
    ]
    for (let index = 0; index < codes.length; index++) {
        const value = codes[index][1]
        if (value === '' || value === null || value === undefined || !Number.isInteger(Number(value))) {
            return $i('project.validate.responseCode')
        }
    }
    if (editor.mode === MODE_TEMPLATE) {
        const rows = editor.templateRows || []
        if (rows.some(row => !row.key || !row.key.trim())) {
            return $i('project.validate.responseKey')
        }
        if (rows.filter(row => row.key && row.key.trim()).length === 0) {
            return $i('project.validate.responseTemplate')
        }
    }
    if ((editor.pageRows || []).some(row => !row.key || !row.key.trim())) {
        return $i('project.validate.responseKey')
    }
    if (editor.mode === MODE_SCRIPT && (!editor.script || !editor.script.trim())) {
        return $i('project.validate.responseScript')
    }
    return ''
}

export const fromEditor = editor => ({
    mode: editor.mode,
    successCode: Number(editor.successCode),
    invalidCode: Number(editor.invalidCode),
    errorCode: Number(editor.errorCode),
    template: rowsToMap(editor.templateRows),
    script: editor.script || '',
    page: rowsToMap(editor.pageRows)
})
