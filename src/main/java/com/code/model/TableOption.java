package com.code.model;

import lombok.Data;

/**
 * 生成确认页面中单张表的选项（默认值 / 修改值共用）
 */
@Data
public class TableOption {

    /**
     * 原始表名（用于匹配数据库表或建表语句，不随界面“地址”修改）
     */
    private String originalTableName;

    /**
     * 生成的表名（默认与原始表名一致，可选覆盖）
     */
    private String tableName;

    /**
     * 生成的类名（默认按表名大驼峰推导）
     */
    private String className;

    /**
     * Controller 的接口地址（确认页面“地址”，默认表名小驼峰 + "/"，即 @RequestMapping 的路径）
     */
    private String apiPath;

    /**
     * 表说明 / 注释（默认取表注释）
     */
    private String tableComment;
}
