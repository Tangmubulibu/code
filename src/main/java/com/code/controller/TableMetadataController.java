package com.code.controller;

import com.code.common.Result;
import com.code.model.TableMeta;
import com.code.service.TableMetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 当前连接数据库的表列表
 */
@RestController
@RequestMapping("/api/tables")
@RequiredArgsConstructor
public class TableMetadataController {

    private final TableMetadataService tableMetadataService;

    /**
     * 获取当前连接数据库中的所有表
     */
    @GetMapping
    public Result<List<TableMeta>> list() {
        return Result.ok(tableMetadataService.listTables());
    }
}
