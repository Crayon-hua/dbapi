export default {
    project: {
        title: 'Project Management',
        empty: 'No projects',
        action: {
            add: 'New Project',
            refresh: 'Refresh',
            edit: 'Edit',
            delete: 'Delete',
            save: 'Save',
            cancel: 'Cancel',
            preview: 'Preview',
            addRow: 'Add Field',
            remove: 'Remove',
            restoreDefault: 'Restore Default'
        },
        table: {
            name: 'Project Name',
            path: 'Project Code',
            basePath: 'Route Prefix',
            defaultDataSourceKey: 'Default DataSource',
            status: 'Status',
            actions: 'Actions'
        },
        status: {
            enabled: 'Enabled',
            disabled: 'Disabled'
        },
        form: {
            name: 'Project Name',
            path: 'Project Code',
            basePath: 'Route Prefix',
            defaultDataSourceKey: 'Default DataSource',
            dataSourceKeys: 'Available DataSources',
            status: 'Status',
            description: 'Description'
        },
        placeholder: {
            keyword: 'Search by name or code',
            name: 'Enter project name',
            path: 'Letters, digits, underscore or hyphen',
            basePath: 'e.g. /p/demo',
            description: 'Enter description'
        },
        hint: {
            path: 'Cannot be changed after creation',
            basePath: 'Defaults to /p/{projectCode} when blank',
            defaultDataSourceKey: 'Uses the global default data source when blank',
            dataSourceKeys: 'All data sources are available when none is selected',
            noDataSource: 'No data source available'
        },
        option: {
            globalDefault: 'Use global default data source'
        },
        dialog: {
            addTitle: 'New Project',
            editTitle: 'Edit Project'
        },
        response: {
            title: 'Response Format',
            mode: 'Response Mode',
            builtin: 'Default Structure (JsonBean)',
            template: 'Template Field Mapping',
            script: 'Script Expression',
            successCode: 'Success Code',
            invalidCode: 'Invalid Code',
            errorCode: 'Error Code',
            templateTitle: 'Field Mapping',
            pageTitle: 'Page Result Mapping',
            scriptTitle: 'Script Expression',
            fieldKey: 'Field Name',
            fieldExpr: 'Expression',
            fieldExprPlaceholder: 'e.g. code, data, pager.rows',
            previewTitle: 'Preview',
            previewSample: 'Sample Data',
            sampleNormal: 'Normal Sample',
            samplePage: 'Page Sample',
            sampleError: 'Error Sample',
            previewResult: 'Preview Result',
            previewFailed: 'Preview Failed',
            variables: 'Available Variables',
            emptyResult: 'Click preview to see the output'
        },
        validate: {
            name: 'Project name is required',
            path: 'Project code is required',
            pathFormat: 'Project code only allows letters, digits, underscore and hyphen',
            basePath: 'Route prefix must start with / and only contain letters, digits, underscore, hyphen and slash',
            responseMode: 'Invalid response mode',
            responseCode: 'Status code must be an integer',
            responseKey: 'Mapping field name is required',
            responseTemplate: 'At least one field mapping is required in template mode',
            responseScript: 'Expression is required in script mode',
            sampleJson: 'Sample data must be a valid JSON object'
        },
        message: {
            saved: 'Project saved',
            deleted: 'Project deleted'
        },
        confirm: {
            deleteTitle: 'Delete Project',
            deleteOne: 'Delete project "{0}"?'
        }
    }
}
