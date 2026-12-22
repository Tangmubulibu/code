package ${package}.${moduleName}.service.impl;

import ${package}.${moduleName}.bean.${ClassName};
import ${package}.${moduleName}.mapper.${ClassName}Mapper;
import ${package}.${moduleName}.service.${ClassName}Service;
import org.apache.commons.collections.MapUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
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
 * @since ${date}
 */
@Service
public class ${ClassName}ServiceImpl implements ${ClassName}Service {
    @Autowired
    private ${ClassName}Mapper ${className}Mapper;

    /**
     * 条件分页查询/条件查询
<#--     * @param ${className}-->
<#--     * @param pageNo-->
<#--     * @param pageSize-->
     * @return Map<String,Object>（分页信息 + data）
     */
    @Override
    public Map<String,Object> query(Map<String,Object> reqMap){
        // [修改] 查询统一返回 Map：分页时返回 data/pageNo/pageSize/total，不分页时 data 中为列表
        Map<String,Object> result = new HashMap<>();
        Integer pageNo = MapUtils.getInteger(reqMap,"pageNo");
        Integer pageSize = MapUtils.getInteger(reqMap,"pageSize");
        // 分页查询
        if(pageNo != null && pageSize != null){
            reqMap.put("offset",(pageNo - 1) * pageSize);
            List<${ClassName}> data = ${className}Mapper.queryPage(reqMap);
            result.put("data",data);
            result.put("pageNo",pageNo);
            result.put("pageSize",pageSize);
            // [修改] 修复原模板中多余的 ";"
            result.put("total",${className}Mapper.queryCount(reqMap));
            return result;
        }else{
            // 不分页查询
            // [修改] 不分页查询也统一包装成 Map 返回
            result.put("data",${className}Mapper.queryPage(reqMap));
            return result;
        }
    }

    /**
    * 根据主键查询
<#--     * @param ${primaryKey}-->
    * @return ${ClassName}
    */
    @Override
    public ${ClassName} queryById(${primaryType} ${primaryKey}){
        return ${className}Mapper.queryById(${primaryKey});
    }

    /**
     * 新增
<#--     * @param ${className}-->
     * @return ${ClassName}
     */
    @Override
    public ${ClassName} insert(${ClassName} ${className}){
        ${className}Mapper.insert(${className});
        // [修改] 新增后返回最新实体：主键已回填时重新查询数据库中的最新内容
        if(${className}.get${name}() != null){
            return ${className}Mapper.queryById(${className}.get${name}());
        }
        return ${className};
    }

    /**
     * 批量新增
<#--     * @param ${className}List-->
     * @return 最新实体列表（包含数据库生成的主键）
     */
    @Override
    public List<${ClassName}> insertBatch(List<${ClassName}> ${className}List){
        if (${className}List == null || ${className}List.isEmpty()) {
            return ${className}List;
        }
        ${className}Mapper.insertBatch(${className}List);
        // [修改] 批量新增后返回每条最新数据（自增主键由 MyBatis 回填到入参对象）
        List<${ClassName}> result = new ArrayList<>(${className}List.size());
        for (${ClassName} ${className} : ${className}List) {
            if (${className} != null && ${className}.get${name}() != null) {
                result.add(${className}Mapper.queryById(${className}.get${name}()));
            } else {
                result.add(${className});
            }
        }
        return result;
    }

    /**
     * 根据主键修改
<#--     * @param ${className}-->
     * @return int
     */
    @Override
    public int updateById(${ClassName} ${className}){
        return ${className}Mapper.updateById(${className});
    }

    /**
     * 根据主键删除
<#--     * @param ${primaryKey}-->
     * @return 被删除的主键
     */
    @Override
    public ${primaryType} deleteById(${primaryType} ${primaryKey}){
        ${className}Mapper.deleteById(${primaryKey});
        // [修改] 返回被删除的主键
        return ${primaryKey};
    }

    /**
     * 根据主键批量删除
<#--     * @param ${primaryKey}List-->
     * @return 被删除的主键列表
     */
    @Override
    public List<${primaryType}> deleteBatch(List<${primaryType}> ${primaryKey}List){
        ${className}Mapper.deleteBatch(${primaryKey}List);
        // [修改] 返回被删除的主键列表
        return ${primaryKey}List;
    }
}
