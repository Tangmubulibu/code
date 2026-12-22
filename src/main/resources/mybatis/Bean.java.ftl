package ${package}.${moduleName}.bean;

<#list importList as i>
import ${i!};
</#list>
<#if baseClass??>
import ${baseClass.packageName}.${baseClass.code};
</#if>

/**
 * ${tableComment}
 * @author ${author}
 * @date ${date}
 */
public class ${ClassName}<#if baseClass??> extends ${baseClass.code}</#if> {
<#list fieldList as field>
<#if !field.baseField>
	<#if field.fieldComment!?length gt 0>
	/** ${field.fieldComment} */
	</#if>
	<#if field.attrType == "Date">
	<#assign show = true>
	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
	</#if>
	private ${field.attrType} ${field.attrName};

</#if>
</#list>
	public ${ClassName}(){}
<#list fieldList as field>

	<#if field.attrName?substring(0, 1)?matches("[a-z]") && field.attrName?substring(1, 2)?matches("[A-Z]")>
		<#assign name = field.attrName>
	<#else>
		<#assign name = field.attrName?cap_first>
	</#if>
	public ${field.attrType} get${name}() {
		return ${field.attrName};
	}

	public void set${name}(${field.attrType} ${field.attrName}) {
		this.${field.attrName} = ${field.attrName};
	}
</#list>

	@Override
	public String toString() {
		return "{"+
		<#list fieldList as field>
			<#if field?is_first>
				"${field.attrName}=" + ${field.attrName} +
			<#else>
				", ${field.attrName}=" + ${field.attrName} +
			</#if>
		</#list>
				"}";
	}
}
