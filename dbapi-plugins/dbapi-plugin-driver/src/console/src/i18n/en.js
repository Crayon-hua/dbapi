export default {
    driver: {
        title: 'Driver Management',
        empty: 'No drivers',
        filter: {
            status: 'Status',
            source: 'Source',
            allStatus: 'All Status',
            allSource: 'All Sources'
        },
        status: {
            loaded: 'Loaded',
            builtin: 'Built-in',
            not_loaded: 'Not Loaded',
            missing: 'Missing',
            disabled: 'Disabled'
        },
        source: {
            builtin: 'Built-in',
            download: 'Downloaded',
            upload: 'Uploaded'
        },
        action: {
            search: 'Search',
            reset: 'Reset',
            sync: 'Sync Built-in Catalog',
            download: 'Download Driver',
            downloadDriver: 'Download',
            downloading: 'Downloading...',
            upload: 'Upload Driver',
            batchDelete: 'Batch Delete',
            detail: 'Detail',
            edit: 'Edit',
            enable: 'Enable',
            disable: 'Disable',
            delete: 'Delete',
            save: 'Save',
            cancel: 'Cancel',
            chooseFile: 'Choose Driver File'
        },
        page: {
            total: '{0} items',
            prev: 'Prev',
            next: 'Next'
        },
        option: {
            yes: 'Yes',
            no: 'No'
        },
        form: {
            dbType: 'DB Type',
            displayName: 'Display Name',
            driverClass: 'Driver Class',
            driverVersion: 'Driver Version',
            mavenCoord: 'Maven Coord',
            sha256: 'SHA-256',
            urlTemplate: 'JDBC URL Template',
            defaultPort: 'Default Port',
            identifierQuote: 'Identifier Quote',
            validationQuery: 'Validation Query',
            systemSchemas: 'System Schemas',
            dialect: 'Dialect',
            remark: 'Remark',
            disabled: 'Disabled',
            withDependencies: 'With Dependencies',
            file: 'Driver File',
            source: 'Source',
            status: 'Status',
            filePath: 'Install Path',
            jars: 'Driver JARs',
            actions: 'Actions'
        },
        placeholder: {
            keyword: 'Enter keyword to search',
            dbType: 'e.g. mysql, dm',
            displayName: 'Enter display name',
            driverClass: 'Enter java.sql.Driver implementation class',
            driverVersion: 'Default custom',
            mavenCoord: 'e.g. com.mysql:mysql-connector-j:8.0.33',
            sha256: 'Optional, for file verification',
            urlTemplate: 'e.g. jdbc:mysql://{host}:{port}/{database}',
            defaultPort: 'e.g. 3306',
            validationQuery: 'e.g. SELECT 1',
            systemSchemas: 'Comma separated',
            dialect: 'Dialect code',
            remark: 'Enter remark'
        },
        hint: {
            upload: 'Only .jar or .zip files are supported, subject to the server size limit'
        },
        dialog: {
            editTitle: 'Edit Driver',
            detailTitle: 'Driver Detail',
            downloadTitle: 'Download Driver',
            uploadTitle: 'Upload Driver'
        },
        validate: {
            dbType: 'DB type is required',
            driverClass: 'Driver class is required',
            mavenCoord: 'Maven coord is required',
            file: 'Please choose a driver file',
            defaultPort: 'Default port must be a number'
        },
        message: {
            saved: 'Driver saved',
            deleted: 'Driver deleted',
            synced: 'Built-in catalog synced',
            downloaded: 'Driver downloaded',
            uploaded: 'Driver uploaded',
            enabled: 'Driver enabled',
            disabled: 'Driver disabled'
        },
        confirm: {
            deleteTitle: 'Delete Driver',
            deleteOne: 'Delete driver "{0}"?',
            deleteMulti: 'Delete {0} selected drivers?',
            forceTitle: 'Force Delete Driver',
            forceDelete: 'Delete failed: {0}. Force delete?',
            disable: 'Disable driver "{0}"?',
            downloadTitle: 'Download Driver',
            downloadOne: 'Download driver "{0}"?'
        }
    }
}
