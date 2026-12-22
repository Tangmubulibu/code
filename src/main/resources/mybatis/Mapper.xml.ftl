<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="${package}.${moduleName}.mapper.${ClassName}Mapper">
    <#list fieldList as field>
        <#if field.primaryPk == true>
            <#assign primaryKey = field.attrName>
            <#assign primaryType = field.attrType>
            <#assign primaryKeyField = field.fieldName>
        </#if>
    </#list>
    <resultMap id="BaseResultMap" type="${package}.${moduleName}.bean.${ClassName}">
        <#list fieldList as field>
        <result property="${field.attrName}" column="${field.fieldName}"/>
        </#list>
    </resultMap>

    <sql id="BaseColumn">
        <#list fieldList as field>
            ${field.fieldName} ${field.attrName}<#if field?has_next>,</#if>
        </#list>
    </sql>

    <sql id="BaseCondition">
        <#list fieldList as field>
            <if test="${field.attrName} != null<#if field.attrType == "String"> and ${field.attrName} != ''</#if>"><#if field.queryType == "like">and ${field.fieldName} like concat('%',${"#{"+field.attrName+"}"}, '%')<#else>and ${field.fieldName} ${field.queryType} ${"#{"+field.attrName+"}"}</#if></if>
        </#list>
    </sql>

    <!-- 条件分页查询 -->
    <select id="queryPage" resultMap="BaseResultMap">
        SELECT *
        FROM ${tableName}
        <where>
            <include refid="BaseCondition"/>
        </where>
        <if test="offset != null and pageSize != null">LIMIT ${"#{"+"offset"+"}"},${"#{"+"pageSize"+"}"}</if>
    </select>

    <!-- 条件查询 -->
    <select id="queryCondition" resultMap="BaseResultMap">
        SELECT *
        FROM ${tableName}
        <where>
            <include refid="BaseCondition"/>
        </where>
    </select>

    <!-- 根据主键查询 -->
    <select id="queryById" resultMap="BaseResultMap">
        SELECT *
        FROM ${tableName}
        <!-- [修改] 原模板主键值直接输出属性名，会生成“列名 = 属性名”的错误 SQL；改为 MyBatis 参数占位符 -->
        WHERE ${primaryKeyField} = ${"#{"+primaryKey+"}"}
    </select>

    <!-- 数据总数 -->
    <select id="queryCount" resultType="java.lang.Integer">
        SELECT COUNT(1)
        FROM ${tableName}
        <where>
            <include refid="BaseCondition"/>
        </where>
    </select>

    <!-- 新增 -->
    <insert id="insert" parameterType="${package}.${moduleName}.bean.${ClassName}"
            keyColumn="${primaryKeyField}" keyProperty="${primaryKey}" useGeneratedKeys="true">
        INSERT INTO ${tableName}
        <trim prefix="(" suffix=")" suffixOverrides=",">
            <#list fieldList as field>
            <#if field.attrName != primaryKey>
            <if test="${field.attrName} != null<#if field.attrType == "String"> and ${field.attrName} != ''</#if>">${field.fieldName},</if>
            </#if>
            </#list>
        </trim>
        <trim prefix="VALUES (" suffix=")" suffixOverrides=",">
            <#list fieldList as field>
            <#if field.attrName != primaryKey>
            <if test="${field.attrName} != null<#if field.attrType == "String"> and ${field.attrName} != ''</#if>">${"#{"+field.attrName+"}"},</if>
            </#if>
            </#list>
        </trim>
    </insert>

    <!-- 批量新增 -->
    <#-- [修改] 批量新增回填自增主键：useGeneratedKeys/keyProperty；列清单排除主键（主键由数据库自增生成） -->
    <insert id="insertBatch" parameterType="java.util.List"
            useGeneratedKeys="true" keyProperty="${primaryKey}" keyColumn="${primaryKeyField}">
        INSERT INTO ${tableName}
        (
        <#assign first = true>
        <#list fieldList as field><#if field.attrName != primaryKey><#if first == false>,</#if>${field.fieldName}<#assign first = false></#if></#list>
        )
        VALUES
        <foreach collection="list" item="${className}" separator=",">
            (
            <#assign first = true>
            <#list fieldList as field><#if field.attrName != primaryKey><#if first == false>,</#if>${"#{"+className+"."+field.attrName+"}"}<#assign first = false></#if></#list>
            )
        </foreach>
    </insert>

    <!-- 修改 -->
    <update id="updateById" parameterType="${package}.${moduleName}.bean.${ClassName}">
        UPDATE ${tableName}
        <set>
            <#list fieldList as field>
            <#if field.attrName != primaryKey>
            <if test="${field.attrName} != null<#if field.attrType == "String"> and ${field.attrName} != ''</#if>">${field.fieldName} = ${"#{"+field.attrName+"}"},</if>
            </#if>
            </#list>
        </set>
        WHERE ${primaryKeyField} = ${"#{"+primaryKey+"}"}
    </update>

    <!-- 删除 -->
    <delete id="deleteById">
        DELETE FROM ${tableName} WHERE ${primaryKeyField} = ${"#{"+primaryKey+"}"}
    </delete>

    <!-- 批量删除 -->
    <delete id="deleteBatch">
        DELETE FROM ${tableName}
        WHERE ${primaryKeyField} IN
        <foreach item="${primaryKey}" collection="list" open="(" separator="," close=")">
            ${"#{"+primaryKey+"}"}
        </foreach>
    </delete>


</mapper>
