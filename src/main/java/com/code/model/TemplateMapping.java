package com.code.model;

import lombok.Data;

/**
 * 模板与输出路径的映射，例如：
 * template = mybatis/Bean.java.ftl，path = src/main/java/${packagePath}/bean/${ClassName}.java
 */
@Data
public class TemplateMapping {

    /**
     * FreeMarker 模板文件名（位于 classpath:/templates/ 下）
     */
    private String template;

    /**
     * 输出路径模板，支持 ${packagePath}、${ClassName} 等变量
     */
    private String path;
}
