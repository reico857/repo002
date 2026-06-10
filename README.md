# Library Management System

这是一个基于 Java Swing 的图书馆管理系统仓库，覆盖图书入库、借阅、归还、续借、读者办证、查询和统计等核心流程。

仓库内置了一个轻量级内存数据存储层，用来模拟原始 `jdbc:odbc:library` 数据源，因此项目不依赖外部数据库即可完成构建和验证。

## 项目用途

该项目面向桌面图书馆管理场景，主要服务于以下角色：

- 图书管理员：维护图书信息、处理借还与续借、查看报表
- 读者服务人员：办理借书证、处理挂失或注销
- 访客账号：以受限权限查看部分查询功能

## 功能模块

- 登录：管理员与访客登录入口
- 主界面：统一菜单分发到各业务窗口
- 图书管理：新增图书、删除图书
- 借阅管理：借书、还书、续借、罚款结清
- 用户管理：办证、挂失、解挂、注销
- 查询统计：图书查询、读者查询、借阅查询、新书通报、催还统计
- 数据模拟层：通过内存 JDBC 驱动完成查询、更新与联表结果返回

## 工程结构

```text
src/
  main/
    java/
      Library.java
      Login.java
      MainFrame.java
      ...
      sun/jdbc/odbc/
    resources/
      images/
pom.xml
build.ps1
verify.ps1
Dockerfile
```

## 运行要求

满足以下任一条件即可：

- Windows 环境安装 JDK，并将 `java`、`javac` 放入 `PATH`
- 或配置 `JAVA_HOME`
- 或使用 Docker 执行容器化验证
- 或使用 Maven 执行标准构建

## 本地构建

Windows PowerShell：

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

Windows 命令行：

```bat
build.cmd
```

Maven：

```bash
mvn -DskipTests package
```

构建产物默认输出到 `target/classes` 与 `target/library-management-system.jar`。

## 本地验证

Windows PowerShell：

```powershell
powershell -ExecutionPolicy Bypass -File .\verify.ps1
```

Windows 命令行：

```bat
verify.cmd
```

验证通过时会输出：

```text
VERIFICATION_OK
```

## 启动界面

先完成构建，然后执行：

```powershell
java -cp .\target\classes Library
```

## 容器化验证

```bash
docker build -t library-quality .
docker run --rm library-quality
```

## Maven 构建说明

仓库已经调整为标准 Maven 目录布局，源码位于 `src/main/java`，资源位于 `src/main/resources`，因此可直接使用 IDE、Maven 或容器进行统一构建。

## 内置样例数据

仓库启动时会加载一组内置数据，用于支持登录、图书查询、借阅流程和验证脚本：

- 管理员账号：`admin / admin`
- 访客账号：`guest / guest`
- 初始图书、读者、借阅记录和罚款记录由 `LibraryStore` 统一维护

## 可构造的真实任务

这个仓库适合继续构造以下任务：

- 修复借阅、归还、续借流程中的边界条件问题
- 为查询窗口补充更多过滤条件或结果展示
- 优化错误提示和输入校验逻辑
- 替换或扩展当前内存数据层
- 为现有流程补充更多自动化验证
- 调整权限控制，例如限制访客菜单能力

## 可验证路径说明

`Library --verify` 会按顺序执行以下流程：

- 管理员登录校验
- 访客登录校验
- 读者注册
- 图书入库
- 借书与续借
- 罚款累计与还书
- 图书模糊查询、借阅报表查询、新书报表查询
- 过期读者与测试图书清理

这条路径可以用于验证修改是否破坏核心业务流程。
