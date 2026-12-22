package com.code.service;

import com.code.model.TableMeta;

import java.util.List;

/**
 * 建表语句解析
 */
public interface DdlParser {

    /**
     * 解析 CREATE TABLE 语句，支持一次传入多条
     */
    List<TableMeta> parse(String ddl);
}
