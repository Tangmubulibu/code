package ${package}.${moduleName}.service;

import ${package}.${moduleName}.bean.${ClassName};

import java.util.List;
import java.util.Map;
<#list fieldList as field>
    <#if field.primaryPk == true>
        <#assign primaryKey = field.attrName>
        <#assign primaryType = field.attrType>
    </#if>
</#list>
/**
 * @author ${author}
 * @date ${date}
 */
public interface ${ClassName}Service{

    /**
     * 条件分页查询/条件查询
     */
    // [修改] 查询统一返回 Map（分页时含 data/pageNo/pageSize/total，不分页时也包装在 data 中）
    Map<String,Object> query(Map<String,Object> reqMap);

    /**
    * 根据主键查询
    */
    ${ClassName} queryById(${primaryType} ${primaryKey});

    /**
     * 新增
     * @return 最新实体内容
     */
    // [修改] 新增后返回最新实体
    ${ClassName} insert(${ClassName} ${className});

    /**
     * 批量新增
     * @return 最新实体列表（包含数据库生成的主键）
     */
    // [修改] 批量新增返回最新实体列表
    List<${ClassName}> insertBatch(List<${ClassName}> ${className}List);

    /**
     * 根据主键修改
     */
    int updateById(${ClassName} ${className});

    /**
     * 根据主键删除
     * @return 被删除的主键
     */
    // [修改] 返回被删除的主键
    ${primaryType} deleteById(${primaryType} ${primaryKey});

    /**
     * 根据主键批量删除
     * @return 被删除的主键列表
     */
    // [修改] 返回被删除的主键列表
    List<${primaryType}> deleteBatch(List<${primaryType}> ${primaryKey}List);
}
