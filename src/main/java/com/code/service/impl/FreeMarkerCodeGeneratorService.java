package com.code.service.impl;

import com.code.config.CodeConfig;
import com.code.config.TemplateImportConfigLoader;
import com.code.model.ColumnMeta;
import com.code.model.GenerateOptions;
import com.code.model.GeneratedFile;
import com.code.model.GeneratedOutput;
import com.code.model.TableMeta;
import com.code.model.TemplateMapping;
import com.code.service.CodeGeneratorService;
import com.code.util.NamingUtils;
import com.code.util.TypeMappingUtils;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateExceptionHandler;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 基于 FreeMarker 模板的代码生成实现。
 * 模板列表来自配置文件（CodeConfig.templates），模板文件位于 classpath:/mybatis/、classpath:/mybatisPlus/ 等目录。
 */
@Service
public class FreeMarkerCodeGeneratorService implements CodeGeneratorService {

    /**
     * 匹配 Java 模板中的 package 声明行
     */
    private static final Pattern PACKAGE_LINE = Pattern.compile("(?m)^[ \\t]*package[ \\t]+[^;\\r\\n]+;[ \\t]*$");

    /**
     * 合法的包名 / Java 标识符
     */
    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*$");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*$");

    private final CodeConfig config;
    private final Configuration configuration;
    private final List<TemplateMapping> templates;
    /**
     * 模板固定 import 配置：模板名 -> 固定 import 列表（来自 classpath:imports）
     */
    private final Map<String, List<String>> fixedImports;

    public FreeMarkerCodeGeneratorService(CodeConfig config) {
        this.config = config;
        this.fixedImports = TemplateImportConfigLoader.load();
        this.configuration = new Configuration(Configuration.VERSION_2_3_31);
        // 以 classpath 根目录为模板根目录，模板名直接写 mybatis/Bean.java.ftl 这样的相对路径
        this.configuration.setClassLoaderForTemplateLoading(
                FreeMarkerCodeGeneratorService.class.getClassLoader(), "");
        this.configuration.setDefaultEncoding("UTF-8");
        this.configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        this.configuration.setLogTemplateExceptions(false);
        this.configuration.setWrapUncheckedExceptions(true);
        this.templates = config.getTemplates();
        if (this.templates == null || this.templates.isEmpty()) {
            throw new IllegalStateException("配置文件未配置任何代码模板（templates）");
        }
        for (TemplateMapping mapping : this.templates) {
            try {
                configuration.getTemplate(mapping.getTemplate());
            } catch (IOException e) {
                throw new IllegalStateException("模板文件不存在或无法读取: " + mapping.getTemplate(), e);
            }
        }
    }

    @Override
    public List<GeneratedFile> generateFiles(TableMeta table, GenerateOptions options) {
        if (table == null || table.getName() == null || table.getName().isBlank()) {
            throw new IllegalArgumentException("表信息不完整");
        }
        Map<String, Object> model = buildModel(table, options);
        List<GeneratedFile> files = new ArrayList<>();
        for (TemplateMapping mapping : templates) {
            try {
                Template template = configuration.getTemplate(mapping.getTemplate());
                StringWriter contentWriter = new StringWriter();
                template.process(model, contentWriter);
                String content = applyFixedImports(mapping.getTemplate(), contentWriter.toString());

                Template pathTemplate = new Template("path", new StringReader(mapping.getPath()), configuration);
                StringWriter pathWriter = new StringWriter();
                pathTemplate.process(model, pathWriter);

                files.add(new GeneratedFile(normalizePath(pathWriter.toString()), content));
            } catch (Exception e) {
                throw new IllegalStateException("生成代码失败[" + table.getName() + " -> "
                        + mapping.getTemplate() + "]: " + e.getMessage(), e);
            }
        }
        return files;
    }

    @Override
    public byte[] generateZip(List<TableMeta> tables, GenerateOptions options) {
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("没有可生成的表");
        }
        // zip 包内去掉 src/main/java/<包路径>/ 前缀，直接以 bean/、controller/、service/、mapper/ 目录为入口
        String packagePrefix = "src/main/java/" + buildPackageName(options).replace('.', '/') + "/";
        Set<String> paths = new HashSet<>();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (TableMeta table : tables) {
                for (GeneratedFile file : generateFiles(table, options)) {
                    String entryPath = toZipEntryPath(file.path(), packagePrefix);
                    if (!paths.add(entryPath)) {
                        throw new IllegalArgumentException("生成文件路径重复: " + entryPath);
                    }
                    zip.putNextEntry(new ZipEntry(entryPath));
                    zip.write(file.content().getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            zip.finish();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("打包代码失败: " + e.getMessage(), e);
        }
    }

    /**
     * zip 包内路径：去掉 src/main/java/<包路径>/ 前缀，只保留 bean/、controller/、service/、mapper/ 等目录
     */
    private String toZipEntryPath(String path, String packagePrefix) {
        String normalized = normalizePath(path);
        if (normalized.startsWith(packagePrefix)) {
            return normalized.substring(packagePrefix.length());
        }
        return normalized;
    }

    @Override
    public GeneratedOutput generateToDirectory(List<TableMeta> tables, GenerateOptions options) {
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("没有可生成的表");
        }
        Path root = resolveOutputDir(options);
        Set<String> paths = new HashSet<>();
        List<String> written = new ArrayList<>();
        try {
            Files.createDirectories(root);
            for (TableMeta table : tables) {
                for (GeneratedFile file : generateFiles(table, options)) {
                    String relativePath = file.path();
                    if (!paths.add(relativePath)) {
                        throw new IllegalArgumentException("生成文件路径重复: " + relativePath);
                    }
                    Path target = root.resolve(relativePath).normalize();
                    if (!target.startsWith(root)) {
                        throw new IllegalArgumentException("非法的生成路径: " + relativePath);
                    }
                    if (target.getParent() != null) {
                        Files.createDirectories(target.getParent());
                    }
                    Files.writeString(target, file.content(), StandardCharsets.UTF_8);
                    written.add(relativePath);
                }
            }
            return new GeneratedOutput(CodeConfig.Output.MODE_DIRECTORY, root.toString(),
                    tables.size(), written.size(), written);
        } catch (IOException e) {
            throw new IllegalStateException("写入生成目录失败[" + root + "]: " + e.getMessage(), e);
        }
    }

    /**
     * 组装模板数据模型：
     * - 保留参考项目模板使用的旧变量名（package、moduleName、fieldList 中的 attrName/attrType/primaryPk 等）
     * - 同时提供新变量名（packageName、packagePath、javaName、javaType、primaryKey 等）
     * - importList 按字段的 Java 类型自动汇总（如 BigDecimal、LocalDateTime、JsonFormat），
     *   不同层之间的 import（Bean/Service/Mapper/ServiceImpl）在模板中通过 ${package}.${moduleName} 自动生成
     */
    private Map<String, Object> buildModel(TableMeta table, GenerateOptions options) {
        Map<String, String> overrides = config.getTypeMapping();
        List<Map<String, Object>> fieldList = new ArrayList<>();
        List<Map<String, Object>> primaryList = new ArrayList<>();
        Set<String> importList = new TreeSet<>();
        Map<String, Object> firstPrimary = null;

        for (ColumnMeta source : table.getColumns()) {
            String attrName = NamingUtils.toCamelCase(source.getName());
            String rawJavaType = TypeMappingUtils.resolveJavaType(source.getDbType(), overrides);
            String attrType = TypeMappingUtils.simpleName(rawJavaType);
            String importPackage = TypeMappingUtils.importPackage(rawJavaType);
            if (importPackage != null && !importPackage.isBlank()) {
                importList.add(importPackage);
            }
            // Bean 模板在 attrType == "Date" 时会输出 @JsonFormat，需要补上对应 import
            if ("Date".equals(attrType)) {
                importList.add("com.fasterxml.jackson.annotation.JsonFormat");
            }

            String comment = sanitizeComment(source.getComment());
            Map<String, Object> field = new HashMap<>();
            // 参考模板（mybatis 目录）使用的字段变量
            field.put("fieldName", source.getName());
            field.put("fieldType", source.getDbType());
            field.put("fieldComment", comment);
            field.put("attrName", attrName);
            field.put("attrType", attrType);
            field.put("primaryPk", source.isPrimaryKey());
            field.put("baseField", false);
            field.put("queryType", "=");
            field.put("autoFill", "DEFAULT");
            field.put("formItem", true);
            field.put("formRequired", false);
            field.put("formType", "text");
            field.put("formDict", "");
            field.put("formValidator", "");
            field.put("gridItem", true);
            field.put("gridSort", false);
            field.put("queryItem", false);
            field.put("queryFormType", "text");
            // 新字段变量（便于后续模板使用）
            field.put("name", source.getName());
            field.put("comment", comment);
            field.put("dbType", source.getDbType());
            field.put("javaName", attrName);
            field.put("javaType", attrType);
            field.put("primaryKey", source.isPrimaryKey());
            field.put("nullable", source.isNullable());
            field.put("autoIncrement", source.isAutoIncrement());
            field.put("length", source.getLength());
            field.put("scale", source.getScale());
            field.put("defaultValue", source.getDefaultValue());

            fieldList.add(field);
            if (source.isPrimaryKey()) {
                primaryList.add(field);
                if (firstPrimary == null) {
                    firstPrimary = field;
                }
            }
        }

        if (firstPrimary == null) {
            throw new IllegalArgumentException("表[" + table.getName()
                    + "]缺少主键，无法生成 MyBatis CRUD 代码，请在建表语句中声明 PRIMARY KEY");
        }

        String fullPackage = buildPackageName(options);
        int lastDot = fullPackage.lastIndexOf('.');
        String rootPackage = lastDot > 0 ? fullPackage.substring(0, lastDot) : fullPackage;
        String moduleName = lastDot > 0 ? fullPackage.substring(lastDot + 1) : "";
        if (moduleName.isEmpty()) {
            // CodeConfigLoader 已校验包名至少两级，这里兜底，避免生成 "com..bean" 这类非法包名
            throw new IllegalArgumentException("包名至少需要两级（例如 com.example.demo），当前: " + fullPackage);
        }

        // 类名：确认页面传了就用传入的，否则按表名自动推导
        String className = table.getClassName() == null || table.getClassName().isBlank()
                ? NamingUtils.toPascalCase(table.getName())
                : table.getClassName().trim();
        if (className.isEmpty()) {
            throw new IllegalArgumentException("无法根据表名生成类名: " + table.getName());
        }
        if (!IDENTIFIER_PATTERN.matcher(className).matches()) {
            throw new IllegalArgumentException("类名格式不正确: " + className);
        }
        String classNameLower = Character.toLowerCase(className.charAt(0)) + className.substring(1);
        String apiPath = resolveApiPath(table);
        String tableComment = table.getComment();
        if (tableComment == null || tableComment.isBlank()) {
            tableComment = table.getName();
        }

        Map<String, Object> model = new HashMap<>();
        // 参考模板使用：${package}.${moduleName} 拼出完整包名
        model.put("package", rootPackage);
        model.put("moduleName", moduleName);
        model.put("ModuleName", capitalize(moduleName));
        // 完整包名与路径
        model.put("packageName", fullPackage);
        model.put("packagePath", fullPackage.replace('.', '/'));
        // 表与类
        model.put("tableName", table.getName());
        model.put("tableComment", sanitizeComment(tableComment));
        model.put("ClassName", className);
        model.put("className", classNameLower);
        // Controller 接口地址（确认页面“地址”字段）；模板中写 @RequestMapping("/${apiPath}")
        model.put("apiPath", apiPath);
        model.put("functionName", table.getName());
        model.put("FunctionName", className);
        // 作者与时间
        model.put("author", effectiveAuthor(options));
        model.put("date", LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE));
        model.put("datetime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        // 字段与分类
        model.put("fieldList", fieldList);
        model.put("columns", fieldList);
        model.put("importList", new ArrayList<>(importList));
        model.put("imports", new ArrayList<>(importList));
        model.put("primaryList", primaryList);
        model.put("formList", new ArrayList<>(fieldList));
        model.put("gridList", new ArrayList<>(fieldList));
        model.put("queryList", new ArrayList<>());
        // 主键变量兜底（模板会遍历 primaryPk 字段重新赋值）
        model.put("primaryKey", firstPrimary.get("attrName"));
        model.put("primaryType", firstPrimary.get("attrType"));
        model.put("primaryKeyField", firstPrimary.get("fieldName"));
        model.put("name", getterSuffix((String) firstPrimary.get("attrName")));
        model.put("table", table);
        return model;
    }

    /**
     * 把 imports 配置中该模板的固定 import 插入到 package 声明之后（已存在的 import 不重复添加）。
     * 模板名优先按完整路径匹配，找不到再用模板文件名匹配；没有 package 声明的模板（如 XML）直接返回原内容。
     */
    private String applyFixedImports(String templateName, String content) {
        List<String> imports = resolveFixedImports(templateName);
        if (imports.isEmpty()) {
            return content;
        }
        Matcher matcher = PACKAGE_LINE.matcher(content);
        if (!matcher.find()) {
            return content;
        }
        String newline = content.contains("\r\n") ? "\r\n" : "\n";
        StringBuilder additions = new StringBuilder();
        for (String importName : imports) {
            String importLine = normalizeImportLine(importName);
            if (importLine == null || content.contains(importLine)) {
                continue;
            }
            additions.append(newline).append(importLine);
        }
        if (additions.length() == 0) {
            return content;
        }
        return content.substring(0, matcher.end()) + additions + content.substring(matcher.end());
    }

    private List<String> resolveFixedImports(String templateName) {
        List<String> imports = fixedImports.get(templateName);
        if (imports == null) {
            String simpleName = templateName.contains("/")
                    ? templateName.substring(templateName.lastIndexOf('/') + 1)
                    : templateName;
            imports = fixedImports.get(simpleName);
        }
        return imports == null ? List.of() : imports;
    }

    private String normalizeImportLine(String importName) {
        if (importName == null) {
            return null;
        }
        String value = importName.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("import ")) {
            return value.endsWith(";") ? value : value + ";";
        }
        return value.endsWith(";") ? "import " + value : "import " + value + ";";
    }

    /**
     * 包名：确认页面传了 packageName 就用传入的，否则用配置；再拼接配置中的 moduleName
     */
    private String buildPackageName(GenerateOptions options) {
        String base = options != null && options.getPackageName() != null && !options.getPackageName().isBlank()
                ? options.getPackageName().trim()
                : (config.getPackageName() == null ? "" : config.getPackageName().trim());
        // 模块名：options.moduleName 为 null 时沿用配置；非 null（包括空字符串）时以确认页面为准
        String module;
        if (options != null && options.getModuleName() != null) {
            module = options.getModuleName().trim();
        } else {
            module = config.getModuleName() == null ? "" : config.getModuleName().trim();
        }
        if (base.isEmpty()) {
            base = "com.example.demo";
        }
        if (!PACKAGE_PATTERN.matcher(base).matches()) {
            throw new IllegalArgumentException("包名格式不正确: " + base);
        }
        if (module.isEmpty()) {
            throw new IllegalArgumentException("模块名不能为空");
        }
        if (!PACKAGE_PATTERN.matcher(module).matches()) {
            throw new IllegalArgumentException("模块名格式不正确: " + module);
        }
        String fullPackage = base.endsWith(".") ? base + module : base + "." + module;
        if (!fullPackage.contains(".")) {
            throw new IllegalArgumentException("包名至少需要两级（例如 com.example.demo），当前: " + fullPackage);
        }
        return fullPackage;
    }

    private String effectiveAuthor(GenerateOptions options) {
        if (options != null && options.getAuthor() != null && !options.getAuthor().isBlank()) {
            return options.getAuthor().trim();
        }
        return config.getAuthor() == null ? "" : config.getAuthor();
    }

    /**
     * 接口地址：确认页面传了 apiPath 就用传入的，否则按配置规则（默认表名小驼峰 + "/"）生成
     */
    private String resolveApiPath(TableMeta table) {
        String value = table.getApiPath();
        if (value != null && !value.isBlank()) {
            value = value.trim();
            while (value.startsWith("/")) {
                value = value.substring(1);
            }
            if (!value.isEmpty()) {
                return value;
            }
        }
        return config.resolveApiPath(table.getName());
    }

    /**
     * 本次输出目录：确认页面传了 projectPath 就用它（绝对路径直接使用，相对路径从启动目录解析）；
     * 否则使用配置 output.path（未配置时为当前项目目录/启动目录）。
     */
    private Path resolveOutputDir(GenerateOptions options) {
        if (options != null && options.getProjectPath() != null && !options.getProjectPath().isBlank()) {
            Path target = Path.of(options.getProjectPath().trim());
            if (!target.isAbsolute()) {
                target = Path.of("").toAbsolutePath().resolve(target);
            }
            return target.normalize();
        }
        return config.getOutput().resolvePath();
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    /**
     * 与模板中 getter/setter 名称的处理规则保持一致
     */
    private String getterSuffix(String attrName) {
        if (attrName == null || attrName.isEmpty()) {
            return "";
        }
        if (attrName.length() > 1
                && Character.isLowerCase(attrName.charAt(0))
                && Character.isUpperCase(attrName.charAt(1))) {
            return attrName;
        }
        return capitalize(attrName);
    }

    private String normalizePath(String path) {
        String p = path == null ? "" : path.trim().replace('\\', '/');
        while (p.startsWith("/")) {
            p = p.substring(1);
        }
        if (p.isEmpty()) {
            throw new IllegalStateException("模板输出路径为空");
        }
        return p;
    }

    private String sanitizeComment(String comment) {
        if (comment == null) {
            return "";
        }
        return comment.replace("*/", "* /").replace("\r", " ").replace("\n", " ").trim();
    }
}
