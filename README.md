# 鉴古文博 · 文物管理系统

面向中文文博场景的馆藏展示与管理项目。访客可以浏览展品、查询档案、放大图片和查看大屏。访客通过注册页面创建普通游客账号。只有管理员能访问管理中心、录入文物、维护类别和账号。所有数据操作均调用 Spring Boot 接口。

## 在 Windows 上演示

解压完整的 Windows x64 离线包，双击 `启动演示.cmd`。首次运行约需几秒，启动后打开 [鉴古文博](http://127.0.0.1:18080/)。请保留启动窗口，结束演示时在该窗口按 Ctrl+C。若服务已经启动，脚本会直接打开页面。

| 演示账号 | 初始密码 | 使用范围 |
| --- | --- | --- |
| `guan` | `Guan@2026!` | 本地演示模式 |

演示模式只监听本机，使用 H2 文件库和进程内缓存。档案与用户信息保存在当前目录 `data/museum.mv.db` 中。备份前先停止应用，再复制 `data`。重新启动会使原令牌失效，请重新登录。离线包内含精简的 Windows x64 Java 17 运行时，其他平台可以通过自己的 Java 17 执行 `java -jar release/jiangu.jar --server.port=18080`。

## 操作指引

1. 首页可以切换前三件主展品，点击“查看详情”或卡片进入档案。点击大图放大。
2. “馆藏文物”按名称片段或编号前缀查询，可同时选择类别、年代、状态和排序。检索条件和页码保存在地址栏中。流失档案在独立栏目展示。
3. 在右上角点击“注册”可创建普通游客账号，注册后自动登录。管理员登录后进入“管理中心”，可以录入文物、修改档案和上传图片。精选排序接受 0 至 99，分值高的非流失档案优先出现在首页。图片在浏览器缩放至长边不超过 1440 像素，转为 WebP 存入数据库。请另存档案原图。
4. 管理员可以在“分类维护”里新增、更名或删除空类别。有历史档案引用的类别不能删除。文物使用逻辑删除，原编号仍保留。
5. 在“用户管理”新建普通游客账号或管理员账号，也可更新密码、停用账号。编辑账号时留空密码可保留原密码。账号被更新后，原令牌失效。
6. 数据大屏按类别、年代和状态统计全部未删除记录，含流失记录。支持手动刷新与全屏。

## 项目结构

| 路径 | 内容 |
| --- | --- |
| `backend/src/main/java/cn/jiangu/museum` | REST 控制器、业务事务、MyBatis-Plus 实体与 Mapper、Spring Security 配置 |
| `backend/src/main/resources` | 两种运行配置、MySQL 兼容建表脚本、中文示例数据 |
| `backend/src/test` | MockMvc 集成测试，使用独立 H2 内存数据库 |
| `frontend/src` | Vue 3、Vue Router、Element Plus、Axios 及响应式样式 |
| `frontend/public` | 本地图片、印章图标、书法字体子集和许可证 |
| `compose.yaml`、`frontend/nginx.conf` | 前后端分离部署与同源反向代理 |

## 从源码开发

需要 Java 17、Maven 3.9、Node.js 22.12+ 或 24。项目根目录下开两个终端，分别运行以下命令。请先关闭正在使用 18080 端口的演示实例。

```powershell
mvn -f backend/pom.xml spring-boot:run "-Dspring-boot.run.arguments=--server.port=18080"
```

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

打开 Vite 输出的本机地址。`/api` 默认代理到 `http://127.0.0.1:18080`。可通过 `API_URL` 指定其他服务地址。Maven 开发模式默认在 `backend/data` 创建独立数据文件。

### 测试和整合打包

```powershell
npm --prefix frontend ci
npm --prefix frontend run build
mvn -f backend/pom.xml -Pbundle clean package
New-Item -ItemType Directory -Force release
Copy-Item backend/target/museum-1.0.0.jar release/jiangu.jar
```

`-Pbundle` 将 Vue 构建结果放入 Spring Boot 静态资源目录，适合单机演示。只运行后端测试可用 `mvn -f backend/pom.xml test`。当前电脑的项目 `.local` 目录保留了仅供本机使用的 JDK 和 Maven，未加入源码压缩包。

## MySQL 8.0 与 Redis 部署

安装 Docker 与 Compose 后，把 `.env.example` 复制为 `.env`，填写五个互不相同的随机密钥。`JWT_SECRET` 至少 32 字节，`ADMIN_PASSWORD` 至少 10 个字符且不超过 72 字节。推荐使用长随机字母数字串。`SEED_DATA` 默认为 `false`，如需示例档案，在首次建库前设为 `true`。已初始化的数据库不会重复插入数据，修改 `.env` 不会重置已有账户密码。

```powershell
Copy-Item .env.example .env
# 填好 .env 再执行下列命令
docker compose config --quiet
docker compose up -d --build
docker compose ps
docker compose logs -f backend
```

访问 [Nginx 入口](http://127.0.0.1:8088/)。使用 `guan` 和自行设置的密码。`docker compose down` 保留数据库卷。MySQL 与 Redis 仅在容器网络访问。对外开放前应接入 HTTPS、完成数据备份和访问范围审核。当前公开档案会显示收藏地点和状态，勿写入库房精确位置等敏感信息。

独立运行生产后端时设置 `SPRING_PROFILES_ACTIVE=prod`，并设置 `MYSQL_HOST`、`MYSQL_DATABASE`、`MYSQL_USER`、`MYSQL_PASSWORD`、`REDIS_HOST`、`REDIS_PASSWORD`、`JWT_SECRET`、`ADMIN_PASSWORD`。自定义连接可通过 `SPRING_DATASOURCE_URL`、`SPRING_DATA_REDIS_PORT` 覆盖。默认连接参数面向隔离的容器网络，跨主机部署应使用启用证书校验的 TLS 连接。

## 接口与权限

| 请求 | 权限 | 功能 |
| --- | --- | --- |
| `GET /api/relics`、`GET /api/relics/{id}` | 公开 | 组合查询与档案详情 |
| `GET /api/stats`、`GET /api/categories` | 公开 | 统计及类别字典 |
| `POST /api/register` | 公开 | 传入 `username`、`password`、可选的 `nickname`，只能注册普通游客，成功返回用户与令牌 |
| `POST /api/login` | 公开 | 传入 `username` 和 `password`，返回用户与两小时有效的 JWT |
| `GET /api/me` | 登录 | 获取当前账号信息 |
| `POST /api/relics`、`PUT /api/relics/{id}` | 管理员 | 录入与修改 |
| `DELETE /api/relics/{id}` | 管理员 | 逻辑删除 |
| `POST /api/categories`、`PUT/DELETE /api/categories/{id}` | 管理员 | 分类维护 |
| `GET/POST /api/users`、`PUT /api/users/{id}` | 管理员 | 查询、新增、修改及停用账号 |

列表参数包含 `q`、`categoryId`、`dynasty`、`status`、`sort`、`page`、`size`。`lost=true` 包含流失档案，与 `status=流失` 组合可限定流失记录。`sort` 支持 `featured`、`latest`、`name`、`code`。分页默认 12 条，上限 100。受保护请求携带 `Authorization: Bearer <token>`。更新时传回 `revision`，并发覆盖返回 409。密码通过 BCrypt 保存，角色和账号状态由服务端校验。

分类与统计采用 Cache Aside。生产环境使用 Redis，缓存 15 分钟，关联数据提交后清理对应缓存。档案表对分类、年代、状态及精选排序建立索引。名称包含匹配在大规模数据上可能需要扫描，图片也随查询结果返回，规模扩大后宜迁移到对象存储与缩略图服务。

## 素材与数据说明

32 条样例包括 26 条馆藏和 6 条模拟流失档案。图片取自克利夫兰艺术博物馆开放馆藏（CC0），已做抠图、裁切或压缩。首页背景由《仿米芾山水图》和《春耕图》局部组合。仅在原始数据文件中保留 `source` 作为图片出处。中文名称、简介和归类为演示整理。编号、在展、在库、修复和流失状态均为模拟，不代表实际馆务信息或文物流失认定。标题使用 Ma Shan Zheng 字体子集，许可证位于 `frontend/public/MaShanZheng-LICENSE.txt`。

## 验证范围

前端生产构建、后端集成测试、独立 JAR、Windows 精简运行时均已通过本机检查。Edge 测试覆盖桌面和手机布局、查询、分页、图像放大、登录、上传、编辑、删除、分类与用户权限。另以独立 MySQL 8.0 和 Redis 7 实例验证了生产配置、缓存命中与失效、并发版本检查和逻辑删除。当前电脑未安装 Docker，Compose 文件已完成 YAML 解析，容器编排和 Nginx 尚未实际启动验证。
