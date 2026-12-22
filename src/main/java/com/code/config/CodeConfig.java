package com.code.config;

import com.code.model.TemplateMapping;
import com.code.util.NamingUtils;
import lombok.Data;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Code 配置（来自 src/main/resources/config 文件）
 */
@Data
public class CodeConfig {

    /**
     * 生成代码的基础包名，如 com.example.demo
     */
    private String packageName = "com.example.demo";

    /**
     * 模块名，可为空；实际包名 = packageName + "." + moduleName
     */
    private String moduleName = "";

    /**
     * 作者，写入生成文件的注释
     */
    private String author = "code";

    /**
     * 生成确认页面“地址”的默认值（Controller 的接口地址 / @RequestMapping 路径）。
     * 默认“表名小驼峰 + /”（如 sys_user -> sysUser/）；可用变量：
     * ${className} 表名小驼峰、${ClassName} 表名大驼峰、${tableName} 原表名。
     */
    private String apiPath = "${className}/";

    /**
     * 数据库类型 -> Java 类型 的覆盖映射
     */
    private Map<String, String> typeMapping = new LinkedHashMap<>();

    /**
     * 数据库连接配置
     */
    private Database database = new Database();

    /**
     * 输出配置
     */
    private Output output = new Output();

    /**
     * 代码模板列表（配置文件中 templates 项）
     */
    private List<TemplateMapping> templates = defaultTemplates();

    /**
     * 未配置 templates 时使用的默认模板（MyBatis 一套）
     */
    public static List<TemplateMapping> defaultTemplates() {
        List<TemplateMapping> list = new ArrayList<>();
        addTemplate(list, "mybatis/Bean.java.ftl", "src/main/java/${packagePath}/bean/${ClassName}.java");
        addTemplate(list, "mybatis/Controller.java.ftl", "src/main/java/${packagePath}/controller/${ClassName}Controller.java");
        addTemplate(list, "mybatis/Service.java.ftl", "src/main/java/${packagePath}/service/${ClassName}Service.java");
        addTemplate(list, "mybatis/ServiceImpl.java.ftl", "src/main/java/${packagePath}/service/impl/${ClassName}ServiceImpl.java");
        addTemplate(list, "mybatis/Mapper.java.ftl", "src/main/java/${packagePath}/mapper/${ClassName}Mapper.java");
        addTemplate(list, "mybatis/Mapper.xml.ftl", "src/main/java/${packagePath}/mapper/xml/${ClassName}Mapper.xml");
        return list;
    }

    private static void addTemplate(List<TemplateMapping> list, String template, String path) {
        TemplateMapping mapping = new TemplateMapping();
        mapping.setTemplate(template);
        mapping.setPath(path);
        list.add(mapping);
    }

    /**
     * 按配置的 apiPath 模板计算“地址”默认值（表名小驼峰 + "/"）。
     * 返回值去掉开头的 "/"（模板中统一拼 @RequestMapping("/${apiPath}")）。
     */
    public String resolveApiPath(String tableName) {
        String name = tableName == null ? "" : tableName.trim();
        String camel = NamingUtils.toCamelCase(name);
        String pascal = NamingUtils.toPascalCase(name);
        String pattern = apiPath == null || apiPath.isBlank() ? "${className}/" : apiPath;
        String value = pattern
                .replace("${className}", camel)
                .replace("${ClassName}", pascal)
                .replace("${tableName}", name)
                .trim();
        while (value.startsWith("/")) {
            value = value.substring(1);
        }
        if (value.isEmpty()) {
            value = camel + "/";
        }
        return value;
    }

    @Data
    public static class Database {
        private String url;
        private String username = "";
        private String password = "";
        private String driverClassName = "";
    }

    @Data
    public static class Output {

        public static final String MODE_ZIP = "zip";
        public static final String MODE_DIRECTORY = "directory";

        /**
         * 输出方式：zip（浏览器下载）或 directory（直接生成到目录）
         */
        private String mode = MODE_ZIP;

        /**
         * 目标项目根路径（自定义路径的默认值），directory 模式使用；
         * 绝对路径直接用，相对路径从当前工作目录解析；留空时使用当前项目目录（启动目录）
         */
        private String path = "";

        /**
         * 归一化后的输出方式：zip / directory
         */
        public String normalizedMode() {
            if (mode == null) {
                return MODE_ZIP;
            }
            String value = mode.trim().toLowerCase(Locale.ROOT);
            if (value.isEmpty() || MODE_ZIP.equals(value)) {
                return MODE_ZIP;
            }
            if (MODE_DIRECTORY.equals(value) || "dir".equals(value)) {
                return MODE_DIRECTORY;
            }
            return value;
        }

        public boolean isDirectoryMode() {
            return MODE_DIRECTORY.equals(normalizedMode());
        }

        /**
         * 解析目标项目根路径：
         * - 配置了 path：绝对路径直接使用，相对路径从当前工作目录出发
         * - 未配置 path：使用当前项目目录（即启动目录，如从 E:\Desktop\code 启动则为该目录）
         * 返回规范化后的绝对路径
         */
        public Path resolvePath() {
            Path cwd = Path.of("").toAbsolutePath().normalize();
            if (path == null || path.isBlank()) {
                // 未配置：默认当前项目目录（启动目录），生成时会落在 <项目目录>/src/main/java/... 下
                return cwd;
            }
            Path target = Path.of(path.trim());
            if (!target.isAbsolute()) {
                target = cwd.resolve(target);
            }
            return target.normalize();
        }
    }
}
