(function () {
    'use strict';

    const state = {
        tables: [],
        selected: new Set(),
        loading: false,
        loadFailed: false,
        config: null,
        dialog: null
    };

    const dom = {};

    const SAMPLE_DDL = [
        'CREATE TABLE `sys_user` (',
        "  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',",
        "  `username` varchar(50) NOT NULL COMMENT '用户名',",
        "  `age` int DEFAULT NULL COMMENT '年龄',",
        "  `balance` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '余额',",
        "  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',",
        '  PRIMARY KEY (`id`),',
        '  UNIQUE KEY `uk_username` (`username`)',
        ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';",
        '',
        'CREATE TABLE `sys_role` (',
        "  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',",
        "  `role_name` varchar(50) NOT NULL COMMENT '角色名称',",
        '  PRIMARY KEY (`id`)',
        ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';"
    ].join('\n');

    document.addEventListener('DOMContentLoaded', init);

    function init() {
        dom.tableBody = document.getElementById('table-body');
        dom.emptyState = document.getElementById('empty-state');
        dom.checkAll = document.getElementById('check-all');
        dom.selectionInfo = document.getElementById('selection-info');
        dom.batchButton = document.getElementById('btn-batch');
        dom.refreshButton = document.getElementById('btn-refresh');
        dom.dbMessage = document.getElementById('db-message');
        dom.ddlInput = document.getElementById('ddl-input');
        dom.ddlMessage = document.getElementById('ddl-message');
        dom.ddlButton = document.getElementById('btn-ddl-generate');
        dom.sampleButton = document.getElementById('btn-sample');
        dom.toast = document.getElementById('toast');
        dom.outputHint = document.getElementById('output-hint');

        dom.generateDialog = document.getElementById('generate-dialog');
        dom.dlgMask = document.getElementById('dlg-mask');
        dom.dlgClose = document.getElementById('dlg-close');
        dom.dlgCancel = document.getElementById('dlg-cancel');
        dom.dlgConfirm = document.getElementById('dlg-confirm');
        dom.dlgMessage = document.getElementById('dlg-message');
        dom.dlgSingle = document.getElementById('dlg-single');
        dom.dlgMulti = document.getElementById('dlg-multi');
        dom.dlgTablesBody = document.getElementById('dlg-tables-body');
        dom.dlgClassName = document.getElementById('dlg-class-name');
        dom.dlgTableComment = document.getElementById('dlg-table-comment');
        dom.dlgApiPath = document.getElementById('dlg-api-path');
        dom.dlgPackageName = document.getElementById('dlg-package-name');
        dom.dlgModuleName = document.getElementById('dlg-module-name');
        dom.dlgAuthor = document.getElementById('dlg-author');
        dom.dlgPackageNameMulti = document.getElementById('dlg-package-name-multi');
        dom.dlgModuleNameMulti = document.getElementById('dlg-module-name-multi');
        dom.dlgAuthorMulti = document.getElementById('dlg-author-multi');
        dom.dlgPathRow = document.getElementById('dlg-path-row');
        dom.dlgPath = document.getElementById('dlg-path');

        bindTabs();
        bindEvents();
        bindDialogEvents();
        loadConfig();
        loadTables();
    }

    function bindTabs() {
        document.querySelectorAll('.tab').forEach(function (tab) {
            tab.addEventListener('click', function () {
                const name = tab.dataset.tab;
                document.querySelectorAll('.tab').forEach(function (t) {
                    t.classList.toggle('active', t === tab);
                    t.setAttribute('aria-selected', t === tab ? 'true' : 'false');
                });
                document.querySelectorAll('.panel').forEach(function (panel) {
                    panel.classList.toggle('active', panel.id === 'tab-' + name);
                });
            });
        });
    }

    function bindEvents() {
        dom.refreshButton.addEventListener('click', loadTables);
        dom.checkAll.addEventListener('change', function () {
            const checked = dom.checkAll.checked;
            state.selected.clear();
            if (checked) {
                state.tables.forEach(function (table) {
                    state.selected.add(table.name);
                });
            }
            renderTable();
        });
        dom.tableBody.addEventListener('change', function (event) {
            const checkbox = event.target.closest('.row-check');
            if (!checkbox) {
                return;
            }
            if (checkbox.checked) {
                state.selected.add(checkbox.dataset.name);
            } else {
                state.selected.delete(checkbox.dataset.name);
            }
            updateSelectionUI();
        });
        dom.tableBody.addEventListener('click', function (event) {
            const button = event.target.closest('.row-generate');
            if (!button) {
                return;
            }
            prepareTablesAndOpenDialog([button.dataset.name]);
        });
        dom.batchButton.addEventListener('click', function () {
            const names = Array.from(state.selected);
            if (names.length === 0) {
                return;
            }
            prepareTablesAndOpenDialog(names);
        });
        dom.sampleButton.addEventListener('click', function () {
            dom.ddlInput.value = SAMPLE_DDL;
            dom.ddlInput.focus();
        });
        dom.ddlButton.addEventListener('click', prepareDdlAndOpenDialog);
    }

    function bindDialogEvents() {
        dom.dlgCancel.addEventListener('click', closeDialog);
        dom.dlgClose.addEventListener('click', closeDialog);
        dom.dlgMask.addEventListener('click', closeDialog);
        dom.dlgConfirm.addEventListener('click', confirmGenerate);
        document.querySelectorAll('input[name^="dlg-output-mode"]').forEach(function (radio) {
            radio.addEventListener('change', function () {
                dom.dlgPathRow.classList.toggle('hidden', !isDirectoryModeSelected());
            });
        });
        document.addEventListener('keydown', function (event) {
            if (event.key === 'Escape' && !dom.generateDialog.classList.contains('hidden')) {
                closeDialog();
            }
        });
    }

    async function loadConfig() {
        try {
            const data = await apiJson('/api/config');
            state.config = data || null;
        } catch (ignored) {
            state.config = null;
        }
        renderOutputHint();
    }

    function renderOutputHint() {
        const config = state.config;
        if (!config) {
            dom.outputHint.classList.add('hidden');
            return;
        }
        const modeTip = config.outputMode === 'directory'
            ? '直接生成到项目目录 ' + config.outputPath
            : '下载 ZIP 压缩包';
        dom.outputHint.textContent = '配置默认生成方式：' + modeTip + '（生成时可在确认页面修改）';
        dom.outputHint.classList.remove('hidden');
    }

    async function loadTables() {
        if (state.loading) {
            return;
        }
        state.loading = true;
        state.loadFailed = false;
        state.selected.clear();
        hideMessage(dom.dbMessage);
        dom.refreshButton.disabled = true;
        dom.refreshButton.textContent = '加载中...';
        renderTable();

        try {
            const data = await apiJson('/api/tables');
            state.tables = Array.isArray(data) ? data : [];
        } catch (error) {
            state.tables = [];
            state.loadFailed = true;
            showMessage(dom.dbMessage, '加载表列表失败：' + error.message, 'error');
        } finally {
            state.loading = false;
            dom.refreshButton.disabled = false;
            dom.refreshButton.textContent = '刷新表列表';
            renderTable();
        }
    }

    function renderTable() {
        dom.tableBody.innerHTML = '';
        const total = state.tables.length;

        if (total === 0) {
            dom.emptyState.classList.remove('hidden');
            if (state.loading) {
                dom.emptyState.textContent = '正在加载表列表...';
            } else if (state.loadFailed) {
                dom.emptyState.textContent = '加载失败，请检查数据库连接配置后重试';
            } else {
                dom.emptyState.textContent = '当前数据库中没有表';
            }
        } else {
            dom.emptyState.classList.add('hidden');
            const fragment = document.createDocumentFragment();
            state.tables.forEach(function (table, index) {
                const tr = document.createElement('tr');
                tr.innerHTML =
                    '<td class="col-check"><input type="checkbox" class="row-check"' +
                    ' data-name="' + escapeHtml(table.name) + '"' +
                    (state.selected.has(table.name) ? ' checked' : '') + '></td>' +
                    '<td class="col-index">' + (index + 1) + '</td>' +
                    '<td class="table-name">' + escapeHtml(table.name) + '</td>' +
                    '<td class="table-comment">' +
                    (table.comment ? escapeHtml(table.comment) : '<span class="muted">—</span>') +
                    '</td>' +
                    '<td class="col-action"><button type="button" class="btn btn-small btn-primary row-generate"' +
                    ' data-name="' + escapeHtml(table.name) + '">生成</button></td>';
                fragment.appendChild(tr);
            });
            dom.tableBody.appendChild(fragment);
        }
        updateSelectionUI();
    }

    function updateSelectionUI() {
        const total = state.tables.length;
        const selectedCount = state.selected.size;
        dom.selectionInfo.textContent = selectedCount > 0
            ? '已选择 ' + selectedCount + ' 张表'
            : '未选择';
        dom.batchButton.disabled = selectedCount === 0;
        dom.checkAll.disabled = total === 0;
        dom.checkAll.checked = total > 0 && selectedCount === total;
        dom.checkAll.indeterminate = selectedCount > 0 && selectedCount < total;
    }

    /* ====================== 生成确认弹窗 ====================== */

    async function prepareTablesAndOpenDialog(names) {
        hideMessage(dom.dbMessage);
        try {
            const defaults = await postJson('/api/generate/prepare/tables', { tableNames: names });
            openDialog({ source: 'db', tableNames: names, defaults: defaults });
        } catch (error) {
            showMessage(dom.dbMessage, '加载生成配置失败：' + error.message, 'error');
        }
    }

    async function prepareDdlAndOpenDialog() {
        const ddl = dom.ddlInput.value;
        if (!ddl.trim()) {
            showMessage(dom.ddlMessage, '请先粘贴建表语句', 'error');
            return;
        }
        dom.ddlButton.disabled = true;
        dom.ddlButton.textContent = '解析中...';
        hideMessage(dom.ddlMessage);
        try {
            const defaults = await postJson('/api/generate/prepare/ddl', { ddl: ddl });
            openDialog({ source: 'ddl', ddl: ddl, defaults: defaults });
        } catch (error) {
            showMessage(dom.ddlMessage, '解析建表语句失败：' + error.message, 'error');
        } finally {
            dom.ddlButton.disabled = false;
            dom.ddlButton.textContent = '生成代码';
        }
    }

    function openDialog(context) {
        const defaults = context.defaults || {};
        const tables = Array.isArray(defaults.tables) ? defaults.tables : [];
        context.defaults = defaults;
        state.dialog = context;

        hideMessage(dom.dlgMessage);
        dom.dlgTablesBody.innerHTML = '';

        if (tables.length > 1) {
            dom.dlgSingle.classList.add('hidden');
            dom.dlgMulti.classList.remove('hidden');
            tables.forEach(function (table) {
                dom.dlgTablesBody.appendChild(createTableRow(table));
            });
        } else {
            dom.dlgSingle.classList.remove('hidden');
            dom.dlgMulti.classList.add('hidden');
            const table = tables[0] || {};
            dom.dlgClassName.value = table.className || '';
            dom.dlgTableComment.value = table.tableComment || '';
            dom.dlgApiPath.value = table.apiPath || '';
        }

        dom.dlgPackageName.value = defaults.packageName || '';
        dom.dlgModuleName.value = defaults.moduleName || '';
        dom.dlgAuthor.value = defaults.author || '';
        dom.dlgPackageNameMulti.value = defaults.packageName || '';
        dom.dlgModuleNameMulti.value = defaults.moduleName || '';
        dom.dlgAuthorMulti.value = defaults.author || '';
        dom.dlgPath.value = defaults.projectPath || '';
        setDialogMode(defaults.outputMode === 'directory' ? 'directory' : 'zip');

        dom.generateDialog.classList.remove('hidden');
        document.body.classList.add('modal-open');
        if (tables.length <= 1) {
            dom.dlgClassName.focus();
        }
    }

    function createTableRow(table) {
        const tr = document.createElement('tr');
        tr.dataset.original = table.originalTableName || '';
        const fields = [
            { className: 'dlg-row-class', value: table.className || '' },
            { className: 'dlg-row-api-path', value: table.apiPath || '' },
            { className: 'dlg-row-comment', value: table.tableComment || '' }
        ];
        fields.forEach(function (field) {
            const td = document.createElement('td');
            const input = document.createElement('input');
            input.type = 'text';
            input.className = 'form-input ' + field.className;
            input.autocomplete = 'off';
            input.value = field.value;
            td.appendChild(input);
            tr.appendChild(td);
        });
        return tr;
    }

    function setDialogMode(mode) {
        ['dlg-output-mode', 'dlg-output-mode-multi'].forEach(function (groupName) {
            document.querySelectorAll('input[name="' + groupName + '"]').forEach(function (radio) {
                radio.checked = radio.value === mode;
            });
        });
        dom.dlgPathRow.classList.toggle('hidden', mode !== 'directory');
    }

    function isDirectoryModeSelected() {
        const groupName = dom.dlgSingle.classList.contains('hidden')
            ? 'dlg-output-mode-multi'
            : 'dlg-output-mode';
        const checked = document.querySelector('input[name="' + groupName + '"]:checked');
        return !!checked && checked.value === 'directory';
    }

    function closeDialog() {
        state.dialog = null;
        dom.generateDialog.classList.add('hidden');
        document.body.classList.remove('modal-open');
        hideMessage(dom.dlgMessage);
    }

    function collectDialogData() {
        const context = state.dialog;
        if (!context) {
            return null;
        }
        const tables = [];
        let packageName;
        let moduleName;
        let author;
        let modeRadio;
        if (dom.dlgSingle.classList.contains('hidden')) {
            dom.dlgTablesBody.querySelectorAll('tr').forEach(function (tr) {
                tables.push({
                    originalTableName: tr.dataset.original || '',
                    className: tr.querySelector('.dlg-row-class').value.trim(),
                    apiPath: tr.querySelector('.dlg-row-api-path').value.trim(),
                    tableComment: tr.querySelector('.dlg-row-comment').value.trim()
                });
            });
            packageName = dom.dlgPackageNameMulti.value.trim();
            moduleName = dom.dlgModuleNameMulti.value.trim();
            author = dom.dlgAuthorMulti.value.trim();
            modeRadio = document.querySelector('input[name="dlg-output-mode-multi"]:checked');
        } else {
            const first = (context.defaults.tables && context.defaults.tables[0]) || {};
            tables.push({
                originalTableName: first.originalTableName || '',
                className: dom.dlgClassName.value.trim(),
                apiPath: dom.dlgApiPath.value.trim(),
                tableComment: dom.dlgTableComment.value.trim()
            });
            packageName = dom.dlgPackageName.value.trim();
            moduleName = dom.dlgModuleName.value.trim();
            author = dom.dlgAuthor.value.trim();
            modeRadio = document.querySelector('input[name="dlg-output-mode"]:checked');
        }
        return {
            tables: tables,
            outputMode: modeRadio ? modeRadio.value : 'zip',
            packageName: packageName,
            moduleName: moduleName,
            author: author,
            projectPath: dom.dlgPath.value.trim()
        };
    }

    function validateDialogData(data) {
        if (!data || data.tables.length === 0) {
            return '没有可生成的表';
        }
        for (let i = 0; i < data.tables.length; i++) {
            if (!data.tables[i].className) {
                return '类名不能为空';
            }
            if (!data.tables[i].apiPath) {
                return '地址不能为空';
            }
        }
        if (!data.packageName) {
            return '包名不能为空';
        }
        if (!data.moduleName) {
            return '模块名不能为空';
        }
        if (data.outputMode === 'directory' && !data.projectPath) {
            return '请输入项目路径';
        }
        return null;
    }

    async function confirmGenerate() {
        const context = state.dialog;
        if (!context) {
            return;
        }
        const data = collectDialogData();
        const error = validateDialogData(data);
        if (error) {
            showMessage(dom.dlgMessage, error, 'error');
            return;
        }

        const payload = {
            tables: data.tables,
            outputMode: data.outputMode,
            packageName: data.packageName,
            moduleName: data.moduleName,
            author: data.author,
            projectPath: data.outputMode === 'directory' ? data.projectPath : ''
        };
        let url;
        if (context.source === 'db') {
            url = '/api/generate/tables';
            payload.tableNames = context.tableNames;
        } else {
            url = '/api/generate/ddl';
            payload.ddl = context.ddl;
        }

        dom.dlgConfirm.disabled = true;
        dom.dlgConfirm.textContent = '生成中...';
        hideMessage(dom.dlgMessage);
        try {
            const result = await requestGenerate(url, payload);
            const messageElement = context.source === 'db' ? dom.dbMessage : dom.ddlMessage;
            closeDialog();
            showMessage(messageElement, resultMessage(result), 'success');
            showToast('代码生成成功');
        } catch (err) {
            showMessage(dom.dlgMessage, '生成失败：' + err.message, 'error');
        } finally {
            dom.dlgConfirm.disabled = false;
            dom.dlgConfirm.textContent = '生成代码';
        }
    }

    /* ====================== 通用请求 ====================== */

    /**
     * 发起生成请求：zip 模式返回二进制文件并触发浏览器下载；directory 模式返回 JSON 结果
     */
    async function requestGenerate(url, body) {
        const response = await fetch(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(body)
        });

        if (!response.ok) {
            let message = '请求失败 (' + response.status + ')';
            try {
                const payload = await response.json();
                if (payload && payload.msg) {
                    message = payload.msg;
                }
            } catch (ignored) {
                // 非 JSON 响应，保留默认错误信息
            }
            throw new Error(message);
        }

        const contentType = response.headers.get('content-type') || '';
        if (contentType.indexOf('application/json') >= 0) {
            const payload = await response.json();
            if (payload && payload.code !== undefined && payload.code !== 0) {
                throw new Error(payload.msg || '请求失败');
            }
            return { type: 'json', data: payload ? payload.data : null };
        }

        const blob = await response.blob();
        const filename = resolveFilename(response.headers.get('Content-Disposition')) || 'code.zip';
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = objectUrl;
        link.download = filename;
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(function () {
            URL.revokeObjectURL(objectUrl);
        }, 1000);
        return { type: 'zip', filename: filename };
    }

    function resultMessage(result) {
        if (result.type === 'zip') {
            return '生成成功，已下载：' + result.filename;
        }
        const data = result.data || {};
        return '生成成功，已写入项目目录：' + (data.outputPath || '') +
            '（共 ' + (data.fileCount || 0) + ' 个文件）';
    }

    async function postJson(url, body) {
        return apiJson(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(body)
        });
    }

    async function apiJson(url, options) {
        const response = await fetch(url, options);
        const contentType = response.headers.get('content-type') || '';
        let payload = null;
        if (contentType.indexOf('application/json') >= 0) {
            payload = await response.json().catch(function () {
                return null;
            });
        }
        if (!response.ok) {
            throw new Error(payload && payload.msg ? payload.msg : '请求失败 (' + response.status + ')');
        }
        if (payload && payload.code !== undefined && payload.code !== 0) {
            throw new Error(payload.msg || '请求失败');
        }
        return payload ? payload.data : null;
    }

    function resolveFilename(disposition) {
        if (!disposition) {
            return null;
        }
        const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(disposition);
        if (utf8Match) {
            try {
                return decodeURIComponent(utf8Match[1]);
            } catch (ignored) {
                return utf8Match[1];
            }
        }
        const plainMatch = /filename="?([^";]+)"?/i.exec(disposition);
        return plainMatch ? plainMatch[1] : null;
    }

    function showMessage(element, text, type) {
        element.textContent = text;
        element.className = 'message ' + type;
    }

    function hideMessage(element) {
        element.className = 'message hidden';
        element.textContent = '';
    }

    let toastTimer = null;

    function showToast(text) {
        dom.toast.textContent = text;
        dom.toast.classList.remove('hidden');
        if (toastTimer) {
            clearTimeout(toastTimer);
        }
        toastTimer = setTimeout(function () {
            dom.toast.classList.add('hidden');
        }, 2500);
    }

    function escapeHtml(value) {
        return String(value == null ? '' : value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }
})();
