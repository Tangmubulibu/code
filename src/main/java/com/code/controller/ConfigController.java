package com.code.controller;

import com.code.common.Result;
import com.code.config.CodeConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 前端展示当前生成配置（不包含数据库密码）
 */
@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class ConfigController {

    private final CodeConfig config;

    @GetMapping
    public Result<Map<String, Object>> get() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("packageName", config.getPackageName());
        data.put("moduleName", config.getModuleName());
        data.put("author", config.getAuthor());
        data.put("outputMode", config.getOutput().normalizedMode());
        data.put("outputPath", config.getOutput().resolvePath().toString());
        return Result.ok(data);
    }
}
