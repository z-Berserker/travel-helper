# 觅行云小游

> 长隆 AI 伴游方向的文旅全栈项目：Vue 3 管理前端 + Spring Boot 3 后端 + 双 MySQL 库 + LLM 伴游 + 酒店性价比推荐 + 华为云接入。

## 一、已实现功能

| 模块 | 状态 |
| --- | --- |
| 用户注册 / 登录 / JWT 鉴权 / 退出登录 | 已完成 |
| 用户信息、角色、登录日志入库 | 已完成 |
| 景区分页、筛选、详情、新增、编辑、逻辑删除 | 已完成 |
| 景区图片上传（本地存储） | 已完成 |
| AI 伴游普通对话 + SSE 流式对话 + 会话落库 | 已完成（未配置 key 时优雅降级） |
| 工作台统计与城市分布图 | 已完成 |
| 用户管理、个人中心改密 | 已完成 |
| RBAC 角色权限（ADMIN / VISITOR） | 已完成 |
| 5A 景区数据集（362 条导入，共 386 条） | 已完成 |
| 4A / 3A 景区数据集（14,524 条导入） | 已完成 |
| 酒店性价比排行 + 携程预订链接 + AI 对话推荐卡片 | 已完成（高德POI真实数据 255 条，220 家直达携程详情页） |
| 华为云 RDS / OBS / DCS / MaaS / LTS 等 | 仅配置占位与接口，不开通资源 |
| SIS / Moderation / CSS | 接口预留，本地有降级实现 |

## 二、技术栈

- 后端：Spring Boot 3.5.6、Java 17、MyBatis-Plus 3.5.9、dynamic-datasource 4.3.1、Spring Security + JWT、springdoc 2.8.6 + Knife4j 4.5.0。
- 前端：Vue 3.5、Vite 6、TypeScript 5.7、Element Plus 2.9、Pinia、Vue Router、Axios、ECharts。
- 数据库：MySQL 8.0，`utf8mb4`。

## 三、目录

```
文旅项目Demo/
├─ docs/       设计文档（9 份，新增 VPC/OBS/MaaS 接入步骤）
├─ sql/        建库建表与种子脚本
├─ backend/    Spring Boot 后端
├─ frontend/   Vue 3 前端
├─ docker/     Docker 编排
└─ scripts/    初始化与启动脚本
```

## 四、数据库

| 连接名 | 物理库名 | 表数 |
| --- | --- | --- |
| 文旅用户信息 | `wenlv_user_info` | 4 |
| 文旅景区数据 | `wenlv_tourism` | 9 |

景区种子数据 24 条，脚本幂等。

## 五、本地启动

### 1. 准备本地环境变量

复制 `scripts/.env.local.example` 为 `scripts/.env.local`，填写：

```
# 数据库
DB_USERNAME=root
DB_PASSWORD=你的密码
DB_HOST=localhost

# 高德地图API（免费申请，用于酒店数据抓取）
# 申请地址: https://lbs.amap.com/ → 控制台 → 应用管理 → 创建Key(Web服务)
AMAP_KEY=你的高德Web服务Key

# 美团旅行助手Token（用于查询真实酒店价格）
# 配置文件: ~/.config/meituan-travel/config.json (内容: {"key": "your_token"})
MEITUAN_TOKEN=你的美团Token

# LLM接口（可选，不配置时AI对话自动降级为中文提示）
LLM_API_KEY=
LLM_BASE_URL=
```

`.env.local` 已被 `.gitignore` 忽略，不会进入版本库。

> **队友协作说明**：项目已提供 `.env.local.example` 模板，每位开发者复制为 `.env.local` 后填入自己的密钥即可。密钥不提交到 git，安全且互不影响。

### 2. 初始化数据库

```powershell
powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1
```

### 3. 构建并启动后端

```powershell
cd backend
$env:JAVA_HOME="你的 JDK 17 安装目录"
mvn -s maven-settings.xml -DskipTests package
cd ..
powershell -ExecutionPolicy Bypass -File scripts\start-local.ps1
```

后端地址：<http://localhost:8080>
接口文档：<http://localhost:8080/doc.html>

### 4. 启动前端

```powershell
cd frontend
npm install --registry=https://registry.npmmirror.com
npm run dev
```

前端地址：<http://localhost:5173>

默认账号：`admin / 123456`（首次登录会提示修改密码）。

## 六、Docker 一键部署（推荐）

> **别人电脑只需装 Docker Desktop（免费），不用本地装 MySQL / JDK / Node.js。**
> Docker Desktop 个人免费，商业用途 50+ 员工企业才需付费订阅。

### 1. 前置条件

- 安装 [Docker Desktop](https://www.docker.com/products/docker-desktop/)（Windows/Mac 免费）
- 启动 Docker Desktop，等待左下角图标变绿

### 2. 一键启动

```powershell
# 设置数据库密码（只需一次）
$env:DB_PASSWORD="123456"

# 一键构建并启动 MySQL + 后端 + 前端
docker compose -f docker/docker-compose.yml up --build -d
```

### 3. 访问

| 服务 | 地址 |
| --- | --- |
| 前端 | <http://localhost:8081> |
| 后端 | <http://localhost:8080> |
| 接口文档 | <http://localhost:8080/doc.html> |
| MySQL | localhost:3306 |

默认账号：`admin / 123456`

### 4. 自动初始化说明

MySQL 容器**首次启动**会自动执行 `sql/` 目录下全部 SQL 文件（按文件名字母顺序）：
- `01_create_user_db.sql` → 建用户库
- `02_create_tourism_db.sql` → 建文旅库
- `03_hotel_extend.sql` → 酒店种子数据
- `03_seed_attractions.sql` → 景区种子数据
- `04_hotel_enhance.sql` → 酒店增强（设施/价格日历/评论）
- `04_import_5a_attractions.sql` → 5A 景区导入
- `05_update_5a_covers.sql` → 5A 景区封面
- `06_backfill_province.sql` → 回填省份
- `07_real_hotels.sql` → **高德POI 真实酒店数据 255 条**
- `08_meituan_prices.sql` → 52 条酒店真实价格回填
- `09_fix_hotel_calendar_reviews.sql` → **修复 07 号脚本 TRUNCATE 后价格日历/评论变孤儿数据的问题，为 255 家酒店补齐未来 30 天日历与示例评论**
- `13_import_4a_attractions.sql` → **4A 景区导入 5,089 条**
- `14_import_3a_attractions.sql` → **3A 景区导入 9,435 条**

无需手动导入，容器启动即就绪。

> 已运行的本地库若未执行过 `09_fix_hotel_calendar_reviews.sql`，无需手动导库：后端在打开酒店详情时会按需自动生成日历并落库；也可手动执行该脚本一次性补齐全部酒店。

### 5. 常用命令

```powershell
# 查看日志
docker compose -f docker/docker-compose.yml logs -f backend

# 停止
docker compose -f docker/docker-compose.yml down

# 停止并删除数据（重新初始化）
docker compose -f docker/docker-compose.yml down -v
```

> 容器内后端通过 `DB_HOST=mysql` 访问数据库，`local` profile 的 JDBC 地址已支持该环境变量。

## 七、LLM 接入

未配置 key 时，AI 接口返回中文降级提示，不会报 500。接入时只需修改以下文件：

| 文件 | 用途 |
| --- | --- |
| `backend/src/main/java/com/wenlv/config/LlmProperties.java` | 【LLM接入-配置属性】 |
| `backend/src/main/java/com/wenlv/ai/client/LlmClient.java` | 【LLM接入-统一客户端】 |
| `backend/src/main/java/com/wenlv/ai/service/AiChatService.java` | 【LLM接入-业务编排】 |
| `backend/src/main/java/com/wenlv/ai/controller/AiChatController.java` | 【LLM接入-接口层】 |
| `backend/src/main/java/com/wenlv/ai/prompt/SystemPrompts.java` | 【LLM接入-提示词】 |
| `backend/src/main/resources/application.yml` | 【LLM接入-配置项】 |
| `frontend/src/views/ai/AiChatView.vue` | 【LLM接入-前端对话页】 |
| `frontend/src/api/ai.ts` | 【LLM接入-前端接口封装】 |

配置方式（本地）：

```yaml
llm:
  api-key: "你的 MaaS API Key"
  base-url: "https://你的 MaaS 服务地址/v1"
  model: "deepseek-v4.1-flash-1017"
```

说明：`LlmClient` 默认按 OpenAI 兼容协议调用 `/chat/completions`；若 MaaS 协议不一致，只在该类内加适配分支。

## 八、华为云接入

详见 `docs/07_华为云接入确认表.md` 与 `docs/08_华为云部署说明.md`。

- 本期只提供配置占位、接口抽象与部署文档。
- 未开通、未购买、未调用任何华为云付费资源。
- 云端启动使用 `--spring.profiles.active=cloud`，所有密钥通过环境变量或 DEW 注入。

## 九、验收结果（本机实测）

| 验收项 | 结果 |
| --- | --- |
| 后端 `mvn -DskipTests package` | BUILD SUCCESS（54 个源文件） |
| 前端 `npm run build` | 成功（vue-tsc + vite） |
| 建表 | 4 + 9 = 13 张 |
| 景区种子 | 24 条 |
| `POST /api/v1/auth/login` | code=0，返回 token |
| 错误密码 | code=1001，非 500 |
| 未带 token 访问景区 | HTTP 401 + code=401 |
| `GET /api/v1/attractions?page=1&size=3` | total=24，分页正常 |
| 未配置 LLM 对话 | degraded=true，中文提示，非 500 |
| 文件上传 | 返回 `/uploads/...`，访问 HTTP 200 |
| admin 密码 | BCrypt `$2a$10$` 密文 |
| 前端路由 `/login`、`/`、`/ai` | HTTP 200，Vite 代理后端正常 |

## 十、已知限制

- 未配置 LLM key，AI 仅返回降级提示。
- OBS、Redis、CSS、Moderation、SIS 为接口与占位实现，未接真实云服务。
- 地图未接入，景区坐标仅作为数据字段展示。
- 酒店已实现性价比排行 + 携程预订链接 + AI 对话推荐卡片；酒店数据为**高德地图POI真实数据**（255 条，17 个城市），通过 `scripts/fetch_real_hotels.py` 从高德开放平台抓取，预订链接为携程 H5 搜索深链并预填酒店名（合法合规，不爬携程/美团）；价格由美团开放平台个人 Token 每日刷新（见 `docs/11`）；餐厅、门票、攻略仅建表与预留，未做业务闭环。
- 本期为单机 Demo，未实现多租户、审计报表与压测。

## 十一、安全说明

- 真实数据库密码只存在于 `scripts/.env.local` 与运行时环境变量。
- `application-local.yml` 不含真实密码，全部通过 `${DB_PASSWORD:}` 注入。
- 代码、文档、Docker 文件中不含 LLM Key、华为云 AK/SK。
- 生产环境请使用华为云 DEW 托管密钥，并通过 IAM 最小权限运行。
## 十二、快捷方式（双击入口）

项目根目录已生成三个入口：

| 文件 | 模式 | 用途 |
| --- | --- | --- |
| `一键启动并打开觅行云小游.lnk` | 传统模式 `local` | 本地文件存储；启动后端（8080）+ 前端（5173）并打开浏览器 |
| `双击启动觅行云小游-OBS模式.lnk` | OBS 模式 `local,obs` | 上传走华为云 OBS，图片用后端签名 URL 展示；同样启动前后端并打开浏览器 |
| `打开觅行云小游网站.url` | — | 直接打开 <http://localhost:5173>，需服务已在运行 |

说明：

- 两个 `.lnk` 都指向 Node 启动器（`scripts/launch-demo.mjs` / `scripts/launch-demo-obs.mjs`），不依赖 PowerShell 脚本。
- 传统模式日志：`scripts/launch-demo.log`；OBS 模式日志：`scripts/launch-demo-obs.log`。
- OBS 模式需要 `scripts/.env.cloud.local` 中的 OBS 配置完整；启动前会停止旧的文旅后端，避免端口复用导致仍是 local 模式。
- OBS 模式上传的对象存储在 `<你的 OBS 桶名>` 桶，私有桶直链 403 属预期，前端使用 `coverImageSigned` 展示。
- 如果快捷方式失效，执行 `powershell -ExecutionPolicy Bypass -File scripts/create-shortcut.ps1` 重新生成。
- 双击后如果浏览器未自动打开，手动访问 <http://localhost:5173> 即可。

## 十三、5A 景区数据集

- 来源：GitHub `tuansuwu/china-5a-scenic-areas`（CC BY-SA 4.0）
- 原始 373 条，跳过 11 条与现有数据重复，导入 362 条，共 **386 条景区**
- 数据文件位于 `dataset/china-5a/`，包含原始 CSV/JSON、LICENSE、SOURCE.md、清洗 CSV、导入 SQL
- OBS 备份路径：`dataset/china-5a/20261123/`（桶 `<你的 OBS 桶名>`）
- 新增数据封面留空、票价为 0、简介为事实性模板
- 按 CC BY-SA 4.0 保留 LICENSE 与 SOURCE.md，并相同方式共享

接口：

- `GET /api/v1/attractions/stats`
- `POST /api/v1/dataset/backup?date=yyyyMMdd`（仅 ADMIN）

## 十三·补、4A / 3A 景区数据集

- 4A 来源：维基百科《国家4A级旅游景区》（CC BY-SA 4.0），经 GitHub `lhai20262/china-scenic-mini-program`（MIT）整理
- 3A 来源：SOYOBUS 工具箱《全国旅游景点大全》公开 3A 筛选页，经同一仓库整理
- 4A 导入 5,089 条，3A 导入 9,435 条，合计 **14,524 条**
- 数据文件：`sql/13_import_4a_attractions.sql`、`sql/14_import_3a_attractions.sql`
- 来源说明与署名：`dataset/china-5a/SOURCE-4a-3a.md`
- 生成脚本：`scripts/gen_4a_3a_sql.py`；原始解析：`dataset/china-5a/raw/parse-data.js`
- 字段处理：province 全名、city 去末尾"市"（直辖市内区级回退为市名）、分类按名称关键词推断（兜底 `4A景区`/`3A景区`）、封面/坐标/票价/开放时间留空
- 前端分类筛选已新增 `4A景区`、`3A景区` 选项

## 十四、封面图片

- 全部 386 张已统一为 800×500 JPEG；11 号北京故宫也改为 `/covers/11.jpg`。

- 新增 362 条 5A 景区封面已全部补齐，本地路径 `/covers/{id}.jpg`
- 抓取规则：标题含景区关键词、优先可信来源、排除素材站、MD5 去重
- 统一压缩为 800×500 JPEG，单张约 60–150KB
- 来源记录：`dataset/china-5a/cover-progress.json`
- 维护脚本：`scripts/fetch-5a-covers.py`
- 图片来自公开搜索结果，仅用于 Demo 学习展示，正式上线需替换为授权图片
