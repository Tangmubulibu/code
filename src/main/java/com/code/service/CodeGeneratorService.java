package com.code.service;

import com.code.model.GenerateOptions;
import com.code.model.GeneratedFile;
import com.code.model.GeneratedOutput;
import com.code.model.TableMeta;

import java.util.List;

/**
 * 代码生成
 */
public interface CodeGeneratorService {

    /**
     * 生成单张表对应的所有文件（使用配置默认值）
     */
    default List<GeneratedFile> generateFiles(TableMeta table) {
        return generateFiles(table, new GenerateOptions());
    }

    /**
     * 生成单张表对应的所有文件（使用本次生成选项）
     */
    List<GeneratedFile> generateFiles(TableMeta table, GenerateOptions options);

    /**
     * 生成多张表并打包为 zip（使用配置默认值）
     */
    default byte[] generateZip(List<TableMeta> tables) {
        return generateZip(tables, new GenerateOptions());
    }

    /**
     * 生成多张表并打包为 zip（使用本次生成选项）
     */
    byte[] generateZip(List<TableMeta> tables, GenerateOptions options);

    /**
     * 生成多张表并直接写入配置的输出目录（使用配置默认值）
     */
    default GeneratedOutput generateToDirectory(List<TableMeta> tables) {
        return generateToDirectory(tables, new GenerateOptions());
    }

    /**
     * 生成多张表并直接写入本次指定的项目目录（使用本次生成选项）
     */
    GeneratedOutput generateToDirectory(List<TableMeta> tables, GenerateOptions options);
}
