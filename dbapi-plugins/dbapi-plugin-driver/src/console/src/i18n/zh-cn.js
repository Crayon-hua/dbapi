export default {
    driver: {
        title: '驱动管理',
        empty: '暂无驱动',
        filter: {
            status: '状态',
            source: '来源',
            allStatus: '全部状态',
            allSource: '全部来源'
        },
        status: {
            loaded: '已加载',
            builtin: '内置可用',
            not_loaded: '待加载',
            missing: '文件缺失',
            disabled: '已禁用'
        },
        source: {
            builtin: '内置',
            download: '在线下载',
            upload: '手动上传'
        },
        action: {
            search: '查询',
            reset: '重置',
            sync: '同步内置目录',
            download: '在线下载',
            downloadDriver: '下载驱动',
            downloading: '下载中...',
            upload: '上传驱动',
            batchDelete: '批量删除',
            detail: '详情',
            edit: '编辑',
            enable: '启用',
            disable: '禁用',
            delete: '删除',
            save: '保存',
            cancel: '取消',
            chooseFile: '选择驱动文件'
        },
        page: {
            total: '共 {0} 条',
            prev: '上一页',
            next: '下一页'
        },
        option: {
            yes: '是',
            no: '否'
        },
        form: {
            dbType: '数据库类型',
            displayName: '显示名称',
            driverClass: '驱动类',
            driverVersion: '驱动版本',
            mavenCoord: 'Maven 坐标',
            sha256: 'SHA-256',
            urlTemplate: 'JDBC URL 模板',
            defaultPort: '默认端口',
            identifierQuote: '标识符引用符',
            validationQuery: '校验 SQL',
            systemSchemas: '系统 Schema',
            dialect: '方言',
            remark: '备注',
            disabled: '禁用',
            withDependencies: '下载依赖',
            file: '驱动文件',
            source: '来源',
            status: '状态',
            filePath: '安装路径',
            jars: '驱动 JAR',
            actions: '操作'
        },
        placeholder: {
            keyword: '输入关键字搜索',
            dbType: '如 mysql、dm',
            displayName: '请输入显示名称',
            driverClass: '请输入 java.sql.Driver 实现类',
            driverVersion: '默认 custom',
            mavenCoord: '如 com.mysql:mysql-connector-j:8.0.33',
            sha256: '可选，用于校验文件',
            urlTemplate: '如 jdbc:mysql://{host}:{port}/{database}',
            defaultPort: '如 3306',
            validationQuery: '如 SELECT 1',
            systemSchemas: '多个以逗号分隔',
            dialect: '方言编码',
            remark: '请输入备注'
        },
        hint: {
            upload: '仅支持 .jar 或 .zip 文件，大小受服务端配置限制'
        },
        dialog: {
            editTitle: '编辑驱动',
            detailTitle: '驱动详情',
            downloadTitle: '在线下载驱动',
            uploadTitle: '上传驱动'
        },
        validate: {
            dbType: '数据库类型不能为空',
            driverClass: '驱动类不能为空',
            mavenCoord: 'Maven 坐标不能为空',
            file: '请选择驱动文件',
            defaultPort: '默认端口必须为数字'
        },
        message: {
            saved: '保存驱动成功',
            deleted: '删除驱动成功',
            synced: '同步内置驱动目录成功',
            downloaded: '驱动下载成功',
            uploaded: '驱动上传成功',
            enabled: '驱动已启用',
            disabled: '驱动已禁用'
        },
        confirm: {
            deleteTitle: '删除驱动',
            deleteOne: '确认删除驱动「{0}」？',
            deleteMulti: '确认删除选中的 {0} 个驱动？',
            forceTitle: '强制删除驱动',
            forceDelete: '删除失败：{0}。是否强制删除？',
            disable: '确认禁用驱动「{0}」？',
            downloadTitle: '下载驱动',
            downloadOne: '确认下载驱动「{0}」？'
        }
    }
}
