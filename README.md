# Code 代码生成器

新建的轻量级代码生成器项目（位于 `E:\Desktop\code`，旧项目目录只作参考，未做任何改动）。

核心原理：读取数据库表结构或粘贴的建表语句，得到字段名、字段类型、注释、主键等信息，再通过 FreeMarker 模板生成 Java 代码。

## 技术栈

- JDK 17
- Spring Boot 3.3.1（web + jdbc）
- Maven
- FreeMarker 2.3.31
- JDBC 元数据读取（默认驱动：MySQL，附带 PostgreSQL 驱动）
- SnakeYAML（解析 config 配置文件）

## 配置文件

配置文件位于 **`src/main/resources/config`**，与 `application.yml` 在同一目录下；格式为 YAML（`key: value`，`#` 开头为注释），不是 JSON。

### 读取位置（改文件名看这里）

- 读取入口：[CodeConfigLoader.java](src/main/java/com/code/config/CodeConfigLoader.java) 的 `load()` 方法，通过 classpath 读取 `config` 文件并用 SnakeYAML 解析。
- 文件名常量：同文件顶部的

```java
/** 配置文件名（位于 src/main/resources 下，与 application.yml 同目录），改文件名时只改这里 */
public static final String CONFIG_FILE_NAME = "config";
```

想改名（比如改成 `config.yml`），只需把 `src/main/resources/config` 重命名，并把 `CONFIG_FILE_NAME` 改成对应文件名。
- 配置对象由 [CodeConfiguration.java](src/main/java/com/code/config/CodeConfiguration.java) 的 `codeConfig()` 创建，并用于创建数据源。

### config 文件内容

```yaml
# ============================================================
# Code 配置文件
# 位置：src/main/resources/config（与 application.yml 同目录）
# 文件名在 CodeConfigLoader.CONFIG_FILE_NAME 中定义
# 修改后重新构建 / 重启项目生效
# 格式：key: value（YAML），# 开头为注释
# ============================================================

# 生成代码的包名（必填），例如 com.example.demo
packageName: com.example.demo

# 默认模块名（生成确认页面中必填，可修改）；最终包名 = packageName.moduleName
moduleName: ""

# 生成文件注释中的作者
author: code

# 确认页面“地址”的默认值（Controller 的接口地址，即 @RequestMapping 的路径）
# 默认：表名小驼峰 + "/"（如 sys_user -> sysUser/）
# 可用变量：${className} 表名小驼峰、${ClassName} 表名大驼峰、${tableName} 原表名
apiPath: '${className}/'

# 数据库连接配置（必填）
database:
  url: jdbc:mysql://localhost:3306/code?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useInformationSchema=true&nullCatalogMeansCurrent=true
  username: root
  password: ""
  driverClassName: ""

# 输出配置
output:
  # 默认生成方式（生成确认页面中可修改）：zip 下载压缩包 / directory 生成到项目目录
  mode: zip
  # 目标项目根路径（自定义路径的默认值，生成确认页面中可修改）
  # 生成 Java 代码时会自动拼上 src/main/java/，Mapper XML 会生成到对应 mapper 包下的 xml 目录（src/main/java/<包路径>/mapper/xml/）
  # 绝对路径直接使用；相对路径从启动时的工作目录解析；不存在自动创建
  # 留空则默认使用当前项目目录（即启动目录，如从 E:\Desktop\code 启动则为该目录）
  path: ""

# 代码模板配置：可配置多个
# template：src/main/resources 下的模板文件路径（当前使用 mybatis 目录，mybatisPlus 目录预留）
# path：生成文件的输出路径模板，可使用 ${packagePath}、${ClassName}、${tableName} 等变量
templates:
  - template: mybatis/Bean.java.ftl
    path: 'src/main/java/${packagePath}/bean/${ClassName}.java'
  - template: mybatis/Controller.java.ftl
    path: 'src/main/java/${packagePath}/controller/${ClassName}Controller.java'
  - template: mybatis/Service.java.ftl
    path: 'src/main/java/${packagePath}/service/${ClassName}Service.java'
  - template: mybatis/ServiceImpl.java.ftl
    path: 'src/main/java/${packagePath}/service/impl/${ClassName}ServiceImpl.java'
  - template: mybatis/Mapper.java.ftl
    path: 'src/main/java/${packagePath}/mapper/${ClassName}Mapper.java'
  - template: mybatis/Mapper.xml.ftl
    path: 'src/main/java/${packagePath}/mapper/xml/${ClassName}Mapper.xml'
```

说明：

- `packageName` + `moduleName` 决定生成的 `package` 和目录结构；`author` 写入 Javadoc。完整包名至少需要两级（例如 `com.example.demo`）。
- `apiPath`：确认页面“地址”字段的默认值，即生成的 Controller 上 `@RequestMapping` 的接口地址。默认 `'${className}/'` 表示表名小驼峰加 `/`（`sys_user` → `sysUser/`，表名 `t_user` → `tUser/`）；可改成固定路径或加前缀，如 `api/${className}/`。支持 `${className}`（表名小驼峰）、`${ClassName}`（表名大驼峰）、`${tableName}`（原表名）三个变量。
- `database.url / username / password`：应用通过这份配置创建 JDBC 连接；`driverClassName` 可留空，由 URL 自动推断（当前依赖包含 MySQL、PostgreSQL 驱动）。
- `output.mode`：确认页面中“生成方式”的默认选项：`zip` 下载压缩包；`directory` 直接生成到项目目录（确认页面中可改）。
- `output.path`：目标项目根路径（“自定义路径”的默认值，确认页面中可改）。绝对路径原样使用；相对路径从启动时的工作目录解析；留空则默认使用当前项目目录（启动目录，如从 `E:\Desktop\code` 启动则为该目录）。目录及子目录不存在会自动创建，同名文件会被覆盖。生成 Java 代码时模板路径会自动拼上 `src/main/java/`（Mapper XML 在对应 mapper 包下的 `xml/` 目录，即 `src/main/java/<包路径>/mapper/xml/`）。
- `templates`：生成哪些文件、放在哪里由这里决定。后续要加 Mapper/Service 等模板，只需在 `src/main/resources/mybatis/`（或 `mybatisPlus/`）放模板，并在 `templates` 列表中增加一项。
- 可选 `typeMapping` 用于覆盖数据库类型 → Java 类型映射：

```yaml
typeMapping:
  tinyint: Boolean
```

- 配置文件读取后由 [CodeConfigLoader.java](src/main/java/com/code/config/CodeConfigLoader.java) 统一校验（缺少包名、缺少数据库地址、`output.mode` 非法、配置的模板文件不存在等会启动失败并给出明确提示）。
- 修改 `src/main/resources/config` 后需要重新构建/重启（IDEA 中重新运行即可）。

## 模板目录

`src/main/resources` 下：

- `mybatis/`：当前使用的 MyBatis 一套模板（从参考项目 `maku-generator-server/src/main/resources/mybatis` 复制，java 与 xml 文件平铺放在同一目录；随后按需求修复了模板中的问题，修改处均用 `// [修改]` 或 `<!-- [修改] -->` 注释标出）：
  - `Bean.java.ftl` → Bean 实体（Map 形式 getter/setter、@JsonFormat 处理）
  - `Controller.java.ftl` → 查询返回 Map、新增/修改后返回最新实体、删除返回主键 id / id 列表
  - `Service.java.ftl`
  - `ServiceImpl.java.ftl`
  - `Mapper.java.ftl`
  - `Mapper.xml.ftl`
- `mybatisPlus/`：预留给 MyBatis-Plus 模板，目前为空（只放了一个 `.gitkeep`）。
- 原来的 `templates/entity.java.ftl` 已删除废弃。

### 模板固定 import 配置文件（`src/main/resources/imports`）

每个模板可以配置写死的 import，生成时自动插入到该模板输出的 `package` 声明之后（已存在的 import 不重复添加，XML 等没有 package 的模板不处理）：

```yaml
# key：模板名（与 config 中 templates[].template 一致；也可只写模板文件名）
# value：需要固定引入的完整类名
mybatis/ServiceImpl.java.ftl:
  - org.apache.commons.collections.MapUtils
```

- 配置文件名常量：`TemplateImportConfigLoader.IMPORTS_FILE_NAME = "imports"`（[TemplateImportConfigLoader.java](src/main/java/com/code/config/TemplateImportConfigLoader.java)）。
- 已为 `ServiceImpl.java.ftl` 默认引入 `org.apache.commons.collections.MapUtils`（目标项目仍需有 commons-collections 依赖）。
- `Controller.java.ftl` 直接返回 Service 的结果，不使用 `RespData` 之类的统一返回包装，因此也不需要额外 import。

### 模板数据模型（模板里可用的变量）

我在 `FreeMarkerCodeGeneratorService` 中把 DDL/数据库元数据转换成了参考模板需要的变量，同时补充了缺失值：

- 包：`package` + `moduleName`（模板中 `${package}.${moduleName}` 拼出完整包名；完整包名按最后一段拆分为「包前缀 + 模块名」，所以 `moduleName` 留空或配置了都可用）；`packageName`（完整包名）、`packagePath`（完整包路径）、`ModuleName`（模块名首字母大写）。
- 表/类：`tableName`、`tableComment`、`ClassName`（大驼峰）、`className`（小驼峰）、`functionName`、`FunctionName`。
- 作者/时间：`author`、`date`、`datetime`。
- 导入：`importList` / `imports` 按字段的 Java 类型自动汇总（`BigDecimal → java.math.BigDecimal`、`LocalDateTime → java.time.LocalDateTime`，映射为 `Date` 时会额外加入 `com.fasterxml.jackson.annotation.JsonFormat` 等）。
- 字段列表 `fieldList`，每个字段同时提供：
  - 参考模板风格：`fieldName`、`fieldType`、`fieldComment`、`attrName`、`attrType`、`primaryPk`、`baseField`、`queryType`（默认 `=`）、`autoFill`（默认 `DEFAULT`）、`formItem`（默认 true）、`formRequired`、`formType`（默认 `text`）、`formDict`、`formValidator`、`gridItem`（默认 true）、`gridSort`、`queryItem`（默认 false）、`queryFormType`（默认 `text`）。
  - 新风格：`name`、`comment`、`dbType`、`javaName`、`javaType`、`primaryKey`、`nullable`、`autoIncrement`、`length`、`scale`、`defaultValue`。
- 分类列表：`primaryList`、`formList`、`gridList`、`queryList`。
- 主键兜底变量：`primaryKey`（属性名）、`primaryType`（Java 类型）、`primaryKeyField`（列名）、`name`（getter 后缀，如 `Id`）。
- 说明：MyBatis CRUD 模板需要主键，生成的表没有主键时会抛出明确错误；不同层之间的 import（Controller → Bean/Service、ServiceImpl → Bean/Mapper/Service、Mapper → Bean）由模板里的 `${package}.${moduleName}.xxx` 自动生成。

> 已修复并带 `[修改]` 注释标记的模板内容：
> - `Controller.java.ftl`：不再使用 `RespData` 包装，返回类型与 Service 一致并直接返回 Service 结果：`query` 返回 `Map<String,Object>`，`queryById` 返回实体，`insert` 在新增/修改后返回最新实体，`insertBatch` 返回最新实体列表（包含数据库生成的主键，空列表时返回空集合），`updateById` 返回影响条数，`deleteById` 返回被删除主键，`deleteBatch` 返回被删除主键列表（空列表时返回空集合）；修复判空条件；`@RequestMapping` 使用 `apiPath` 变量。在模板中搜索 `[修改]` 注释即可定位。
> - `Service.java.ftl` / `ServiceImpl.java.ftl`：`query` 统一返回 `Map<String,Object>`；`insert` 返回最新实体（主键回填后会重新查询一次数据库）；`insertBatch` 返回最新实体列表（依赖 Mapper.xml 批量新增的 `useGeneratedKeys="true" keyProperty="主键"` 将自增主键回填到每个入参对象，随后逐条按主键重新查询；空列表直接返回）；`deleteById` 返回被删除主键、`deleteBatch` 返回被删除主键列表；修复 `queryCount(reqMap);)` 多余分号。
> - `Mapper.xml.ftl`：`queryById` 主键条件由错误输出改为 MyBatis 参数占位符（生成 `WHERE id = #{id}`）；`insertBatch` 配置 `useGeneratedKeys="true" keyProperty="主键"` 并显式列出非主键列（主键由数据库自增生成）。
>
> 批量插入返回主键说明：MySQL 多值 `INSERT` 在 MyBatis 回填生成键的支持下可以把每条自增主键回填到入参列表元素中，Service 再逐条按主键查询返回最新完整实体；如果使用非 MySQL 数据库、非自增主键或 `ExecutorType.BATCH`，生成键的回填能力取决于驱动/MyBatis，需要实际验证，此时返回列表中对应主键可能为 `null`（会保留入参对象）。

## 两种生成方式与生成确认页面

页面（<http://localhost:8080>）是一个单页，包含两种生成方式：

1. **数据库表生成**：列出当前连接数据库中的所有表，每行可单独生成，也可勾选多表批量生成。
2. **粘贴建表语句生成**：粘贴 `CREATE TABLE` 语句（支持一次多条），点击生成。

点击“生成”后不会直接生成，而是先弹出**生成确认页面**：

- 单张表共 7 个字段，按 **2 列** 排列：第一行 `包名` / `模块名`，第二行 `类名` / `地址`，第三行 `说明` / `作者`，第四行 `生成方式`；选择“自定义路径”时在下方额外显示 `项目路径`。
- 字段说明：
  - `包名`：默认 `config.packageName`。
  - `模块名`：**必填**，默认 `config.moduleName`，生成前可修改；最终包名 = `包名` + `.` + `模块名`。弹窗为空或后端收到空模块名时会提示“模块名不能为空”。
  - `类名`：默认按表名大驼峰推导（`sys_user` → `SysUser`）。
  - `地址`：生成的 Controller 的接口地址（`@RequestMapping` 路径），默认 **表名小驼峰 + `/`**（`sys_user` → `sysUser/`）；默认规则来自 `config` 中的 `apiPath`，可直接修改。
  - `说明`：默认取数据库表的说明/注释，DDL 方式取建表语句中的表注释。
  - `作者`：默认 `config.author`。
  - `生成方式`：默认 `config.output.mode`，可选 `zip压缩包` / `自定义路径`。
- 所有字段均可修改，最终按修改后的值生成；多张表时先显示可逐行编辑的表格（类名 / 地址 / 说明），下方为公共字段。
- 底部只有 **取消** 和 **生成代码** 两个按钮；不包含继承、邮箱、版本、表单布局等字段。
- 选择 **zip压缩包**：生成结果以 zip 从浏览器下载。zip 内不需要 `src/main/java/<包路径>/` 前缀，直接以 `bean/`、`controller/`、`service/`、`service/impl/`、`mapper/`、`mapper/xml/` 目录存放文件，例如：
  `bean/SysUser.java`、`controller/SysUserController.java`、`mapper/xml/SysUserMapper.xml`。
- 选择 **自定义路径**：文件直接写入弹窗里的项目路径，Java 代码自动放到 `<项目路径>/src/main/java/<包路径>/...`，Mapper XML 放到 `<项目路径>/src/main/java/<包路径>/mapper/xml/...`（与生成的 Mapper 接口同一个 mapper 包下），目录不存在会自动创建；页面会提示实际写入目录和文件数量。
- 项目路径默认值：读取 `config` 中的 `output.path`；未配置（留空）时使用当前项目目录（即启动目录，如从 `E:\Desktop\code` 启动则默认 `E:\Desktop\code`，生成到 `E:\Desktop\code\src\main\java\...`）。弹窗里可直接修改。

页面顶部会显示配置中的默认生成方式。

## 快速开始

1. 编辑 `src/main/resources/config`（数据库连接、包名、作者、输出方式与目录、模板列表）。
2. 启动项目：

```powershell
$env:JAVA_HOME = 'D:\JDK\jdk-17'
& 'D:\maven-3.9.1\bin\mvn.cmd' -f E:\Desktop\code\pom.xml spring-boot:run
```

或直接运行 jar（需先 `mvn package`）：

```powershell
& 'D:\JDK\jdk-17\bin\java.exe' -jar 'E:\Desktop\code\target\code.jar'
```

3. 浏览器访问 <http://localhost:8080>。

## 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/config` | 当前配置摘要（包名、模块名、作者、默认生成方式、项目路径默认值，不含数据库密码） |
| GET | `/api/tables` | 当前连接数据库的表列表（表名、注释） |
| POST | `/api/generate/prepare/tables` | 请求体 `{"tableNames":["sys_user"]}`，返回确认页面默认值（包名/模块名/作者/生成方式/项目路径/每张表的类名、地址、说明；地址默认表名小驼峰 + `/`） |
| POST | `/api/generate/prepare/ddl` | 请求体 `{"ddl":"CREATE TABLE ..."}`，解析建表语句后返回确认页面默认值 |
| POST | `/api/generate/tables` | 按确认页面提交的值生成；`outputMode=zip` 返回 zip，`outputMode=directory` 返回 JSON |
| POST | `/api/generate/ddl` | 同上，按粘贴的建表语句生成 |

生成请求体示例（数据库表方式）：

```json
{
  "tableNames": ["sys_user"],
  "outputMode": "directory",
  "packageName": "com.acme.biz",
  "moduleName": "system",
  "author": "bob",
  "projectPath": "D:/projects/demo",
  "tables": [
    {
      "originalTableName": "sys_user",
      "className": "AccountInfo",
      "apiPath": "account/",
      "tableComment": "账户信息"
    }
  ]
}
```

- `outputMode`、`packageName`、`moduleName`、`author`、`projectPath` 均可省略，省略时使用配置默认值；其中 `moduleName` 是必填项，最终值为空时会返回 400（模块名不能为空）。
- `tables` 是确认页面中修改过的每表选项，按 `originalTableName` 匹配；`className` 为生成的类名，`apiPath` 为 Controller 接口地址（`@RequestMapping` 路径，会去掉开头的 `/` 后再统一拼 `/`），`tableComment` 为表说明；`tableName` 仍支持作为可选覆盖项（确认页面不再展示）。
- 建表语句方式（`/api/generate/ddl`）把 `tableNames` 换成 `ddl` 字段，其余相同。

zip 模式压缩包内的路径（与上面的模板目录结构对应，去掉 `src/main/java/<包路径>/` 前缀）：

```
bean/SysUser.java
controller/SysUserController.java
service/SysUserService.java
service/impl/SysUserServiceImpl.java
mapper/SysUserMapper.java
mapper/xml/SysUserMapper.xml
```

directory 模式的 JSON 返回示例：

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "mode": "directory",
    "outputPath": "D:\\generated\\output",
    "tableCount": 1,
    "fileCount": 6,
    "files": [
      "src/main/java/com/example/demo/bean/SysUser.java",
      "src/main/java/com/example/demo/controller/SysUserController.java",
      "src/main/java/com/example/demo/service/SysUserService.java",
      "src/main/java/com/example/demo/service/impl/SysUserServiceImpl.java",
      "src/main/java/com/example/demo/mapper/SysUserMapper.java",
      "src/main/java/com/example/demo/mapper/xml/SysUserMapper.xml"
    ]
  }
}
```

## 后端结构

```
src/main/java/com/code
├── CodeApplication.java         启动类
├── common/                          统一返回 Result、全局异常处理
├── config/
│   ├── CodeConfig.java          config 配置模型（包名/数据库/作者/输出/模板）
│   ├── CodeConfigLoader.java    config 文件读取（CONFIG_FILE_NAME）、校验与路径解析
│   ├── TemplateImportConfigLoader.java  模板固定 import 配置读取（IMPORTS_FILE_NAME）
│   └── CodeConfiguration.java   创建配置对象与 DataSource
├── controller/
│   ├── TableMetadataController.java  GET /api/tables
│   ├── CodeGenerateController.java   POST /api/generate/tables、/api/generate/ddl
│   └── ConfigController.java         GET /api/config
├── model/                           TableMeta、ColumnMeta、GeneratedOutput、TemplateMapping 等模型
├── service/
│   ├── TableMetadataService.java     表结构读取接口
│   ├── DdlParser.java                建表语句解析接口
│   ├── CodeGeneratorService.java     代码生成接口（zip / 目录）
│   └── impl/
│       ├── JdbcTableMetadataService.java     通过 JDBC 元数据读表结构
│       ├── SimpleDdlParser.java              轻量级 CREATE TABLE 解析器
│       └── FreeMarkerCodeGeneratorService.java 组装数据模型、渲染模板、打包 zip 或写入目录
└── util/                             命名转换、类型映射
```

前端在 `src/main/resources/static/` 下：`index.html` + `css/style.css` + `js/app.js`（无外部 CDN 依赖）。

## 类型映射

默认映射：`bigint→Long`、`int→Integer`、`varchar/text→String`、`decimal→BigDecimal`、`datetime/timestamp→LocalDateTime`、`date→LocalDate`、`blob→byte[]` 等，未识别的类型默认 `Object`；可在 `config` 的 `typeMapping` 中覆盖。

## 后续可扩展方向

- 在 `mybatisPlus/` 下补充 MyBatis-Plus 模板，并在 `config` 的 `templates` 中增加对应路径（或切换/混用两套模板）
- 支持 Oracle、SQL Server、达梦等数据库类型识别与 DDL 方言
- 页面在线切换 zip / 目录模式、在线编辑配置
- 字段级配置（JSON 忽略、Swagger 注解等）
- 多数据源选择、表前缀去除等
