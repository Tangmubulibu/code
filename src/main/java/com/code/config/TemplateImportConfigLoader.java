package com.code.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 加载模板固定 import 配置（classpath:imports）。
 * 配置结构：模板名 -> 需要固定引入的完整类名列表。
 */
@Slf4j
public final class TemplateImportConfigLoader {

    /**
     * 模板固定 import 配置文件名（位于 src/main/resources 下，与 application.yml 同目录）。
     * 要修改配置文件名时，只改这里即可。
     */
    public static final String IMPORTS_FILE_NAME = "imports";

    private TemplateImportConfigLoader() {
    }

    /**
     * 读取固定 import 配置；文件不存在时返回空配置
     */
    public static Map<String, List<String>> load() {
        ClassPathResource resource = new ClassPathResource(IMPORTS_FILE_NAME);
        if (!resource.exists()) {
            log.warn("未找到模板固定 import 配置文件: classpath:{}，将不使用固定 import", IMPORTS_FILE_NAME);
            return new LinkedHashMap<>();
        }
        try (InputStream in = resource.getInputStream()) {
            Object data = new Yaml().load(new InputStreamReader(in, StandardCharsets.UTF_8));
            Map<String, List<String>> result = new LinkedHashMap<>();
            if (data instanceof Map<?, ?> rawMap) {
                for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                    if (entry.getKey() == null) {
                        continue;
                    }
                    String templateName = String.valueOf(entry.getKey()).trim();
                    if (templateName.isEmpty()) {
                        continue;
                    }
                    List<String> imports = new ArrayList<>();
                    Object value = entry.getValue();
                    if (value instanceof List<?> list) {
                        for (Object item : list) {
                            if (item != null && !String.valueOf(item).isBlank()) {
                                imports.add(String.valueOf(item).trim());
                            }
                        }
                    } else if (value != null && !String.valueOf(value).isBlank()) {
                        imports.add(String.valueOf(value).trim());
                    }
                    result.put(templateName, imports);
                }
            }
            log.info("已加载模板固定 import 配置: classpath:{}", IMPORTS_FILE_NAME);
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("读取模板固定 import 配置失败: classpath:" + IMPORTS_FILE_NAME, e);
        } catch (YAMLException e) {
            throw new IllegalArgumentException("解析模板固定 import 配置失败（YAML 格式错误）: classpath:"
                    + IMPORTS_FILE_NAME + " - " + e.getMessage(), e);
        }
    }
}
