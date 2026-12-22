package com.code.model;

import lombok.Data;

/**
 * 本次生成的通用选项（来自生成确认页面，未填的字段使用配置文件默认值）
 */
@Data
public class GenerateOptions {

    /**
     * 包名覆盖（为空则使用 config 中的 packageName）
     */
    private String packageName;

    /**
     * 模块名覆盖（必填；null 表示使用 config 中的 moduleName，最终为空时生成会报错）
     */
    private String moduleName;

    /**
     * 作者覆盖（为空则使用 config 中的 author）
     */
    private String author;

    /**
     * 自定义项目根路径（directory 模式；为空则使用 config 中的 output.path 或默认当前项目目录）
     */
    private String projectPath;
}
