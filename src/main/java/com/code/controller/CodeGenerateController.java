package com.code.controller;

import com.code.common.Result;
import com.code.config.CodeConfig;
import com.code.model.GenerateDefaults;
import com.code.model.GenerateDdlRequest;
import com.code.model.GenerateOptions;
import com.code.model.GenerateTablesRequest;
import com.code.model.GeneratedOutput;
import com.code.model.TableMeta;
import com.code.model.TableOption;
import com.code.service.CodeGeneratorService;
import com.code.service.DdlParser;
import com.code.service.TableMetadataService;
import com.code.util.NamingUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 代码生成接口：
 * 1. prepare 接口返回生成确认页面所需的默认值（配置文件 + 表元数据）
 * 2. 生成接口按确认页面提交的值生成；outputMode=zip 返回压缩包，directory 写入项目目录并返回 JSON
 */
@RestController
@RequestMapping("/api/generate")
@RequiredArgsConstructor
public class CodeGenerateController {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final TableMetadataService tableMetadataService;
    private final DdlParser ddlParser;
    private final CodeGeneratorService codeGeneratorService;
    private final CodeConfig config;

    /**
     * 生成确认页面的默认值：按数据库表
     */
    @PostMapping("/prepare/tables")
    public Result<GenerateDefaults> prepareTables(@RequestBody GenerateTablesRequest request) {
        if (request == null || request.getTableNames() == null || request.getTableNames().isEmpty()) {
            throw new IllegalArgumentException("请至少选择一张表");
        }
        return Result.ok(buildDefaults(loadDbTables(request.getTableNames())));
    }

    /**
     * 生成确认页面的默认值：按粘贴的建表语句
     */
    @PostMapping("/prepare/ddl")
    public Result<GenerateDefaults> prepareDdl(@RequestBody GenerateDdlRequest request) {
        if (request == null || request.getDdl() == null || request.getDdl().isBlank()) {
            throw new IllegalArgumentException("请输入建表语句");
        }
        return Result.ok(buildDefaults(ddlParser.parse(request.getDdl())));
    }

    /**
     * 方式一：按当前数据库中的表生成（支持单表 / 多表）
     */
    @PostMapping("/tables")
    public ResponseEntity<?> generateByTables(@RequestBody GenerateTablesRequest request) {
        if (request == null || request.getTableNames() == null || request.getTableNames().isEmpty()) {
            throw new IllegalArgumentException("请至少选择一张表");
        }
        List<TableMeta> tables = loadDbTables(request.getTableNames());
        applyTableOptions(tables, request.getTables());
        return writeOutput(tables, request.getOutputMode(), request.getPackageName(),
                request.getModuleName(), request.getAuthor(), request.getProjectPath());
    }

    /**
     * 方式二：按粘贴的建表语句生成（支持一次粘贴多条 CREATE TABLE）
     */
    @PostMapping("/ddl")
    public ResponseEntity<?> generateByDdl(@RequestBody GenerateDdlRequest request) {
        if (request == null || request.getDdl() == null || request.getDdl().isBlank()) {
            throw new IllegalArgumentException("请输入建表语句");
        }
        List<TableMeta> tables = ddlParser.parse(request.getDdl());
        applyTableOptions(tables, request.getTables());
        return writeOutput(tables, request.getOutputMode(), request.getPackageName(),
                request.getModuleName(), request.getAuthor(), request.getProjectPath());
    }

    private List<TableMeta> loadDbTables(List<String> tableNames) {
        List<TableMeta> tables = new ArrayList<>();
        for (String tableName : new LinkedHashSet<>(tableNames)) {
            if (tableName == null || tableName.isBlank()) {
                continue;
            }
            tables.add(tableMetadataService.getTable(tableName.trim()));
        }
        if (tables.isEmpty()) {
            throw new IllegalArgumentException("请至少选择一张表");
        }
        return tables;
    }

    /**
     * 把确认页面中修改过的表选项应用回表元数据（按 originalTableName 匹配）
     */
    private void applyTableOptions(List<TableMeta> tables, List<TableOption> options) {
        if (options == null || options.isEmpty()) {
            return;
        }
        Map<String, TableOption> optionMap = new LinkedHashMap<>();
        for (TableOption option : options) {
            if (option != null && option.getOriginalTableName() != null && !option.getOriginalTableName().isBlank()) {
                optionMap.put(option.getOriginalTableName().trim(), option);
            }
        }
        for (TableMeta table : tables) {
            TableOption option = optionMap.get(table.getName());
            if (option == null) {
                continue;
            }
            if (option.getTableName() != null && !option.getTableName().isBlank()) {
                table.setName(option.getTableName().trim());
            }
            if (option.getClassName() != null && !option.getClassName().isBlank()) {
                table.setClassName(option.getClassName().trim());
            }
            if (option.getApiPath() != null && !option.getApiPath().isBlank()) {
                table.setApiPath(option.getApiPath().trim());
            }
            if (option.getTableComment() != null) {
                table.setComment(option.getTableComment().trim());
            }
        }
    }

    /**
     * 组装确认页面的默认值：配置默认值 + 表元数据
     */
    private GenerateDefaults buildDefaults(List<TableMeta> tables) {
        GenerateDefaults defaults = new GenerateDefaults();
        defaults.setPackageName(config.getPackageName());
        defaults.setModuleName(config.getModuleName());
        defaults.setAuthor(config.getAuthor());
        defaults.setOutputMode(config.getOutput().normalizedMode());
        defaults.setProjectPath(config.getOutput().resolvePath().toString());
        List<TableOption> options = new ArrayList<>();
        for (TableMeta table : tables) {
            TableOption option = new TableOption();
            option.setOriginalTableName(table.getName());
            option.setTableName(table.getName());
            option.setTableComment(table.getComment() == null ? "" : table.getComment());
            option.setClassName(table.getClassName() != null && !table.getClassName().isBlank()
                    ? table.getClassName()
                    : NamingUtils.toPascalCase(table.getName()));
            option.setApiPath(config.resolveApiPath(table.getName()));
            options.add(option);
        }
        defaults.setTables(options);
        return defaults;
    }

    /**
     * 按本次提交的值输出：zip 下载 或 写入项目目录
     */
    private ResponseEntity<?> writeOutput(List<TableMeta> tables, String outputMode,
                                          String packageName, String moduleName,
                                          String author, String projectPath) {
        String mode = resolveMode(outputMode);
        GenerateOptions options = new GenerateOptions();
        options.setPackageName(trimToNull(packageName));
        // 模块名：null 表示沿用配置；空字符串表示不拼模块名，因此这里不能用 trimToNull
        options.setModuleName(moduleName == null ? null : moduleName.trim());
        options.setAuthor(trimToNull(author));
        options.setProjectPath(trimToNull(projectPath));
        if (CodeConfig.Output.MODE_DIRECTORY.equals(mode)) {
            GeneratedOutput output = codeGeneratorService.generateToDirectory(tables, options);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Result.ok(output));
        }
        byte[] data = codeGeneratorService.generateZip(tables, options);
        return zipResponse(data, "code-" + now() + ".zip");
    }

    private String resolveMode(String outputMode) {
        if (outputMode == null || outputMode.isBlank()) {
            return config.getOutput().normalizedMode();
        }
        String value = outputMode.trim().toLowerCase(Locale.ROOT);
        if ("dir".equals(value)) {
            value = CodeConfig.Output.MODE_DIRECTORY;
        }
        if (!CodeConfig.Output.MODE_ZIP.equals(value)
                && !CodeConfig.Output.MODE_DIRECTORY.equals(value)) {
            throw new IllegalArgumentException("outputMode 只能是 zip 或 directory");
        }
        return value;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ResponseEntity<byte[]> zipResponse(byte[] data, String fileName) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8)
                .build());
        headers.setContentLength(data.length);
        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    private String now() {
        return LocalDateTime.now().format(FILE_TIME);
    }
}
