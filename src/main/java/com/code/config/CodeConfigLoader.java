package com.code.config;

import com.code.model.TemplateMapping;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.regex.Pattern;

/**
 * 加载并校验 Code 配置文件（YAML，key: value 格式）
 */
@Slf4j
public final class CodeConfigLoader {

    /**
     * 配置文件名（位于 classpath 根目录，即 src/main/resources 下，与 application.yml 同目录）。
     * 要修改配置文件名时，只改这里即可，例如改成 "config.yml"。
     */
    public static final String CONFIG_FILE_NAME = "config";

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*$");

    private CodeConfigLoader() {
    }

    /**
     * 从 classpath 读取配置文件（Spring Boot 启动时默认调用）。
     * 读取流程：classpath:/{@link #CONFIG_FILE_NAME} -> SnakeYAML 解析 -> 校验。
     */
    public static CodeConfig load() {
        ClassPathResource resource = new ClassPathResource(CONFIG_FILE_NAME);
        if (!resource.exists()) {
            throw new IllegalStateException("未找到配置文件: classpath:" + CONFIG_FILE_NAME
                    + "（文件应位于 src/main/resources 下，与 application.yml 同目录；"
                    + "文件名见 CodeConfigLoader.CONFIG_FILE_NAME）");
        }
        try (InputStream in = resource.getInputStream()) {
            CodeConfig config = new Yaml().loadAs(
                    new InputStreamReader(in, StandardCharsets.UTF_8), CodeConfig.class);
            validate(config, "classpath:" + CONFIG_FILE_NAME);
            log.info("已加载配置文件: classpath:{}", CONFIG_FILE_NAME);
            return config;
        } catch (IOException e) {
            throw new IllegalStateException("读取配置文件失败: classpath:" + CONFIG_FILE_NAME, e);
        } catch (YAMLException e) {
            throw new IllegalArgumentException("解析配置文件失败（YAML 格式错误）: classpath:"
                    + CONFIG_FILE_NAME + " - " + e.getMessage(), e);
        }
    }

    /**
     * 从指定文件路径读取配置（便于测试或外部工具使用）
     */
    public static CodeConfig load(Path path) {
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("未找到配置文件: " + path);
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            CodeConfig config = new Yaml().loadAs(reader, CodeConfig.class);
            validate(config, path.toString());
            log.info("已加载配置文件: {}", path.toAbsolutePath());
            return config;
        } catch (IOException e) {
            throw new IllegalStateException("读取配置文件失败: " + path, e);
        } catch (YAMLException e) {
            throw new IllegalArgumentException("解析配置文件失败（YAML 格式错误）: " + path + " - " + e.getMessage(), e);
        }
    }

    private static void validate(CodeConfig config, String source) {
        if (config == null) {
            throw new IllegalArgumentException("配置文件内容为空: " + source);
        }

        if (config.getPackageName() == null || config.getPackageName().isBlank()) {
            throw new IllegalArgumentException("配置文件缺少 packageName: " + source);
        }
        config.setPackageName(config.getPackageName().trim());
        if (!PACKAGE_PATTERN.matcher(config.getPackageName()).matches()) {
            throw new IllegalArgumentException("packageName 格式不正确: " + config.getPackageName());
        }

        if (config.getModuleName() == null || config.getModuleName().isBlank()) {
            config.setModuleName("");
        } else {
            config.setModuleName(config.getModuleName().trim());
            if (!PACKAGE_PATTERN.matcher(config.getModuleName()).matches()) {
                throw new IllegalArgumentException("moduleName 格式不正确: " + config.getModuleName());
            }
        }

        if (config.getAuthor() == null || config.getAuthor().isBlank()) {
            config.setAuthor("code");
        } else {
            config.setAuthor(config.getAuthor().trim());
        }

        if (config.getApiPath() == null || config.getApiPath().isBlank()) {
            // 默认：表名小驼峰 + "/"
            config.setApiPath("${className}/");
        } else {
            config.setApiPath(config.getApiPath().trim());
        }

        // 模板使用 ${package}.${moduleName} 拼出完整包名（最后一段即模块名），因此完整包名至少需要两级
        String fullPackage = config.getModuleName().isEmpty()
                ? config.getPackageName()
                : config.getPackageName() + "." + config.getModuleName();
        if (!fullPackage.contains(".")) {
            throw new IllegalArgumentException("packageName 与 moduleName 组合后至少需要两级包名（例如 com.example.demo），当前: " + fullPackage);
        }

        if (config.getTypeMapping() == null) {
            config.setTypeMapping(new LinkedHashMap<>());
        }

        if (config.getTemplates() == null || config.getTemplates().isEmpty()) {
            throw new IllegalArgumentException("配置文件缺少 templates（至少配置一个模板）: " + source);
        }
        for (TemplateMapping mapping : config.getTemplates()) {
            if (mapping.getTemplate() == null || mapping.getTemplate().isBlank()
                    || mapping.getPath() == null || mapping.getPath().isBlank()) {
                throw new IllegalArgumentException("模板配置不完整（template 和 path 都不能为空）: " + mapping);
            }
            mapping.setTemplate(mapping.getTemplate().trim());
            mapping.setPath(mapping.getPath().trim());
        }

        CodeConfig.Database database = config.getDatabase();
        if (database == null || database.getUrl() == null || database.getUrl().isBlank()) {
            throw new IllegalArgumentException("配置文件缺少 database.url: " + source);
        }
        database.setUrl(database.getUrl().trim());
        database.setUsername(database.getUsername() == null ? "" : database.getUsername().trim());
        database.setPassword(database.getPassword() == null ? "" : database.getPassword());
        database.setDriverClassName(database.getDriverClassName() == null ? "" : database.getDriverClassName().trim());

        if (config.getOutput() == null) {
            config.setOutput(new CodeConfig.Output());
        }
        CodeConfig.Output output = config.getOutput();
        String mode = output.normalizedMode();
        if (!CodeConfig.Output.MODE_ZIP.equals(mode) && !CodeConfig.Output.MODE_DIRECTORY.equals(mode)) {
            throw new IllegalArgumentException("output.mode 只能是 zip 或 directory，当前值: " + output.getMode());
        }
        output.setMode(mode);
        if (output.getPath() == null) {
            output.setPath("");
        } else {
            output.setPath(output.getPath().trim());
        }
        try {
            output.resolvePath();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("output.path 不是有效的目录路径: " + output.getPath(), e);
        }
    }
}
