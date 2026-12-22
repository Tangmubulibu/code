package ${package}.${moduleName}.controller;

import ${package}.${moduleName}.bean.${ClassName};
import ${package}.${moduleName}.service.${ClassName}Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
<#list fieldList as field>
    <#if field.primaryPk == true>
        <#if field.attrName?substring(0, 1)?matches("[a-z]") && field.attrName?substring(1, 2)?matches("[A-Z]")>
            <#assign name = field.attrName>
        <#else>
            <#assign name = field.attrName?cap_first>
        </#if>
        <#assign primaryKey = field.attrName>
        <#assign primaryType = field.attrType>
    </#if>
</#list>
/**
* @author ${author}
* @date ${date}
*/
@RestController
<#-- [修改] 接口地址由确认页面“地址”字段控制，默认表名小驼峰 + "/" -->
@RequestMapping("/${apiPath}")
public class ${ClassName}Controller {
    @Autowired
    private ${ClassName}Service ${className}Service;

    /**
     * 条件分页查询/条件查询
<#--     * @param ${className}-->
<#--     * @param pageNo-->
<#--     * @param pageSize-->
     * @return Map&lt;String,Object&gt;
     */
    @PostMapping("/query")
    public Map<String,Object> query(@RequestBody Map<String,Object> reqMap){
        // [修改] 直接返回 Service 结果
        return ${className}Service.query(reqMap);
    }

    /**
    * 根据主键查询
<#--     * @param ${primaryKey}-->
    * @return ${ClassName}
    */
    @GetMapping("/queryById")
    public ${ClassName} queryById(${primaryType} ${primaryKey}){
        // [修改] 直接返回 Service 结果
        return ${className}Service.queryById(${primaryKey});
    }

    /**
     * 新增/根据主键修改
<#--     * @param ${className}-->
     * @return ${ClassName}
     */
    @PostMapping("/insert")
    public ${ClassName} insert(@RequestBody ${ClassName} ${className}){
        // 传入主键则修改
        if(${className} != null && ${className}.get${name}() != null){
            ${className}Service.updateById(${className});
            // [修改] 修改后返回最新实体内容
            return ${className}Service.queryById(${className}.get${name}());
        }
        // 未传入主键则新增
        // [修改] 新增接口返回最新的实体类内容
        return ${className}Service.insert(${className});
    }

    /**
     * 批量新增
<#--     * @param ${className}List-->
     * @return 最新实体列表（包含数据库生成的主键）
     */
    @PostMapping("/insertBatch")
    public List<${ClassName}> insertBatch(@RequestBody List<${ClassName}> ${className}List){
        if(${className}List == null || ${className}List.isEmpty()){
            return Collections.emptyList();
        }
        // [修改] 批量新增返回最新实体列表（包含数据库生成的主键）
        return ${className}Service.insertBatch(${className}List);
    }

    /**
     * 根据主键修改
<#--     * @param ${className}-->
     * @return 修改条数
     */
    @PostMapping("/updateById")
    public int updateById(@RequestBody ${ClassName} ${className}){
        // [修改] 直接返回 Service 结果
        return ${className}Service.updateById(${className});
    }

    /**
     * 根据主键删除
<#--     * @param ${primaryKey}-->
     * @return 被删除的主键
     */
    @PostMapping("/deleteById")
    public ${primaryType} deleteById(${primaryType} ${primaryKey}){
        // [修改] 删除接口返回被删除的主键
        return ${className}Service.deleteById(${primaryKey});
    }

    /**
     * 根据主键批量删除
<#--     * @param ${primaryKey}List-->
     * @return 被删除的主键列表
     */
    @PostMapping("/deleteBatch")
    public List<${primaryType}> deleteBatch(@RequestBody List<${primaryType}> ${primaryKey}List){
        // [修改] 修复判空条件（原来写成 if(idList == null || idList)）
        if(${primaryKey}List == null || ${primaryKey}List.isEmpty()){
            return Collections.emptyList();
        }
        // [修改] 批量删除返回被删除的主键列表
        return ${className}Service.deleteBatch(${primaryKey}List);
    }
}
