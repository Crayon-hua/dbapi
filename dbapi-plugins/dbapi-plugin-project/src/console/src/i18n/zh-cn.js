export default {
    project: {
        title: '项目管理',
        empty: '暂无项目',
        action: {
            add: '新建项目',
            refresh: '刷新',
            edit: '编辑',
            delete: '删除',
            save: '保存',
            cancel: '取消',
            preview: '预览',
            addRow: '添加字段',
            remove: '删除',
            restoreDefault: '恢复默认'
        },
        table: {
            name: '项目名称',
            path: '项目编码',
            basePath: '路由前缀',
            defaultDataSourceKey: '默认数据源',
            status: '状态',
            actions: '操作'
        },
        status: {
            enabled: '启用',
            disabled: '禁用'
        },
        form: {
            name: '项目名称',
            path: '项目编码',
            basePath: '路由前缀',
            defaultDataSourceKey: '默认数据源',
            dataSourceKeys: '可用数据源',
            status: '状态',
            description: '备注'
        },
        placeholder: {
            keyword: '按名称或编码搜索',
            name: '请输入项目名称',
            path: '字母、数字、下划线或短横线',
            basePath: '如 /p/demo',
            description: '请输入备注'
        },
        hint: {
            path: '创建后不可修改',
            basePath: '留空时默认为 /p/{项目编码}',
            defaultDataSourceKey: '留空时使用全局默认数据源',
            dataSourceKeys: '不勾选时表示可使用全部数据源',
            noDataSource: '暂无可选数据源'
        },
        option: {
            globalDefault: '使用全局默认数据源'
        },
        dialog: {
            addTitle: '新建项目',
            editTitle: '编辑项目'
        },
        response: {
            title: '响应格式配置',
            mode: '响应模式',
            builtin: '默认结构（JsonBean）',
            template: '模板字段映射',
            script: '脚本表达式',
            successCode: '成功状态码',
            invalidCode: '校验失败状态码',
            errorCode: '异常状态码',
            templateTitle: '字段映射',
            pageTitle: '分页结果映射',
            scriptTitle: '脚本表达式',
            fieldKey: '字段名',
            fieldExpr: '表达式',
            fieldExprPlaceholder: '如 code、data、pager.rows',
            previewTitle: '预览',
            previewSample: '示例数据',
            sampleNormal: '普通示例',
            samplePage: '分页示例',
            sampleError: '失败示例',
            previewResult: '预览结果',
            previewFailed: '预览失败',
            variables: '可用变量',
            emptyResult: '点击预览查看输出'
        },
        validate: {
            name: '项目名称不能为空',
            path: '项目编码不能为空',
            pathFormat: '项目编码只允许字母、数字、下划线和短横线',
            basePath: '路由前缀需以 / 开头，只能包含字母、数字、下划线、短横线和斜杠',
            responseMode: '响应模式不合法',
            responseCode: '状态码必须为整数',
            responseKey: '映射字段名不能为空',
            responseTemplate: '模板模式必须至少配置一个字段映射',
            responseScript: '脚本模式必须填写表达式',
            sampleJson: '示例数据必须是合法的 JSON 对象'
        },
        message: {
            saved: '保存项目成功',
            deleted: '删除项目成功'
        },
        confirm: {
            deleteTitle: '删除项目',
            deleteOne: '确认删除项目「{0}」？'
        }
    }
}
