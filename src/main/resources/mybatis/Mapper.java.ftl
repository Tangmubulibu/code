package ${package}.${moduleName}.mapper;

import ${package}.${moduleName}.bean.${ClassName};
import org.apache.ibatis.annotations.Mapper;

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
@Mapper
public interface ${ClassName}Mapper {
    /**
     * 条件分页查询
<#--     * @param ${className}-->
<#--     * @param pageNo-->
<#--     * @param pageSize-->
     * @return List<${ClassName}>
     */
    List<${ClassName}> queryPage(Map<String,Object> reqMap);

    /**
    * 条件查询
<#--     * @param ${className}-->
    * @return List<${ClassName}>
    */
    List<${ClassName}> queryCondition(${ClassName} ${className});

    /**
    * 根据主键查询
<#--     * @param ${primaryKey}-->
    * @return ${ClassName}
    */
    ${ClassName} queryById(${primaryType} ${primaryKey});

    /**
     * 数据总数
<#--     * @param ${className}-->
     * @return int
     */
    int queryCount(Map<String,Object> reqMap);
<#--    int queryCount(${ClassName} ${className}); -->

    /**
     * 新增
<#--     * @param ${className}-->
     * @return int
     */
    int insert(${ClassName} ${className});

    /**
     * 批量新增
<#--     * @param ${className}List-->
     * @return int
     */
    int insertBatch(List<${ClassName}> ${className}List);

    /**
     * 修改
<#--     * @param ${className}-->
     * @return int
     */
    int updateById(${ClassName} ${className});

    /**
     * 删除
<#--     * @param ${primaryKey}-->
     * @return int
     */
    int deleteById(${primaryType} ${primaryKey});

    /**
     * 批量删除
<#--     * @param ${primaryKey}List-->
     * @return int
     */
    int deleteBatch(List<${primaryType}> ${primaryKey}List);
}
