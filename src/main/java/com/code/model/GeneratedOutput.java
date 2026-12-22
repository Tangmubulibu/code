package com.code.model;

import java.util.List;

/**
 * 直接生成到目录时的结果
 *
 * @param mode       输出方式（directory）
 * @param outputPath 实际写入的目录（绝对路径）
 * @param tableCount 表数量
 * @param fileCount  文件数量
 * @param files      写入的文件相对路径列表
 */
public record GeneratedOutput(String mode, String outputPath, int tableCount, int fileCount, List<String> files) {
}
