# 觅行云小游

> 面向 AI 伴游场景的文旅全栈应用。基于 Vue 3 + Spring Boot 3 构建，集成 LLM 流式伴游对话、AI 行程助手与协作行程、行程提醒、语音伴游导览与语音输入、多主题界面（含深色主题）、景区检索与酒店性价比推荐，内置 **1.49 万条真实景区**（5A/4A/3A，392 城）与 **1.27 万家真实酒店**（432 城，全部直达携程详情页）数据，支持本地脚本与 Docker 一键部署。

> ### ⚠️ 分支与版本（下载前先看这里）
>
> | 分支 | 说明 | 该不该用 |
> | --- | --- | --- |
> | `main` | **最新稳定版**（12-09 已与 `hong` 同步：深色主题可见性修复、协作行程/酒店/账单多项修复、LLM 超时增强） | ✅ 用这个 |
> | `hong` | 开发主线（新功能先落这里，再快进/合并到 main） | 🔧 开发用 |
> | `wenlv-demo1` | 12-05 17:03「协作行程 → AI 行程助手」改造**之前**分叉出去的旧线，`TripView.vue` 还是旧的"分享码 / 成员投票 / 共识推荐"版本 | ❌ 已废弃，别下载 |
> | `susu` / `b` | 更早的备份分支 | ❌ 已废弃 |
>
> 如果打开"协作行程"看到的是**分享码 + 候选景点投票**那一套，说明拿的是旧包（`wenlv-demo1` 或 12-05 15:55 那个 ZIP）。
> 最新版"协作行程"已改为 **🤖 AI 行程助手**：出发地/目的地/天数 → AI 生成按天行程 → 地图景点图片标记 → 景点点击弹文化背景 → 保存为我的线路。

## 一、已实现功能

| 模块 | 状态 |
| --- | --- |
| 用户注册 / 登录 / JWT 鉴权 / 退出登录 | 已完成 |
| 用户信息、角色、登录日志入库 | 已完成 |
| 景区分页、筛选、详情、新增、编辑、逻辑删除 | 已完成 |
| 景区图片上传（本地存储） | 已完成 |
| AI 伴游普通对话 + SSE 流式对话 + 会话落库 | 已完成（未配置 key 时优雅降级） |
| AI 伴游内置语音导览（GPS 围栏自动讲解 + 语音提问 + 语音播报） | 已完成（浏览器 Geolocation + Web Speech API，在 AI 伴游页面一键开启） |
| 全站 AI 对话语音输入 | 已完成（`useSpeechRecognition` + 语音按钮组件，AI 伴游与行程助手输入框均可按住说话） |
| 多主题风格（10 套主题 + 元素自定义：卡通 / 机甲 / 未来霓虹 / 复古像素） | 已完成（右上角 🎨 切换，支持自定义主色、卡片风格、背景元素、圆角；独立主题引擎 `src/theme/`：注册表/预设/对比度校验/防抖过滤/跨标签页同步，深色主题全站自适配） |
| 工作台统计、城市分布图、景区 × 24 小时人流热力图 | 已完成（ECharts 按需引入，配色随主题切换自动刷新） |
| 人流阈值预警（利用率 ≥ 80% 或拥挤/爆满高亮 + 展开/收起） | 已完成（行底色随深浅主题自适配） |
| 协作行程 → 🤖 AI 行程助手 | 已完成（出发地/目的地/天数 → AI 生成按天行程 → 百度地图标记景点与图片 → 点击弹文化背景 → 保存为我的线路；AI 行程计划落库渲染） |
| 行程提醒（独立页面 + 顶栏 🔔 未读提醒） | 已完成（待办/通知状态统计、已读未读区分） |
| 消费账单（AA 记账 + 分组结算，一行一条转账） | 已完成 |
| 我的足迹（景区到访打卡 + 评论） | 已完成（`attraction_visit` / `attraction_review`） |
| 酒店详情页（30 天价格日历、真实评论过滤、携程直达预订） | 已完成（日历后端按需自动生成落库） |
| 实时天气接入 | 已完成（人流/景区详情联动展示） |
| 用户管理、个人中心改密、账户注销 | 已完成（普通用户可注销，管理员不可） |
| RBAC 角色权限（ADMIN / VISITOR） | 已完成 |
| 5A 景区数据集（362 条导入，共 384 条） | 已完成 |
| 4A / 3A 景区数据集（14,526 条导入，全库 14,910 条） | 已完成 |
| 景区评分 / 热度 / 封面 / 坐标 / 参考票价补齐（`sql/16`、`sql/18_ticket_price`） | 已完成（4A/3A 按等级+分类估算，5A 保留真实值；全库 14,910 条评分/坐标/封面 100% 补齐，票价 14,547 条） |
| 酒店性价比排行 + 携程预订链接 + AI 对话推荐卡片 | 已完成（高德POI真实数据 **12,750 家 / 432 城**，经携程公开联想接口反查 + 坐标距离 + 详情页标题三重校验，**全部直达携程详情页**） |
| 华为云 RDS / OBS / DCS / MaaS / LTS 等 | CodeArts 代码智能体 + auto-deploy Skill（Terraform 1.9.8）已完成 ECS/VPC/EIP 等 11 个资源的自动开通、部署与 6 项验证（2026-12-10，演示后一键销毁）；RDS/DCS/OBS/MaaS 配置化接入，切换 profile 即启用 |
| SIS / Moderation / CSS | 接口预留，本地有降级实现 |

## 二、技术栈

- 后端：Spring Boot 3.5.6、Java 17、MyBatis-Plus 3.5.9、dynamic-datasource 4.3.1、Spring Security + JWT、springdoc 2.8.6 + Knife4j 4.5.0。
- 前端：Vue 3.5、Vite 6、TypeScript 5.7、Element Plus 2.9、Pinia、Vue Router、Axios、ECharts。
- 数据库：MySQL 8.0，`utf8mb4`。

## 三、目录

```
wenlv-demo/
├─ docs/       设计文档（11 份，含 VPC/OBS/MaaS 接入步骤与数据更新方案）
├─ sql/        建库建表与种子脚本（32 个，按文件名顺序幂等执行）
├─ dataset/    数据集（china-5a 景区数据、ctrip-match 携程反查进度）
├─ backend/    Spring Boot 后端
├─ frontend/   Vue 3 前端（含 src/theme 主题引擎）
├─ docker/     Docker 编排
└─ scripts/    初始化、部署与数据抓取脚本
```

## 四、数据库

| 连接名 | 物理库名 | 表数 |
| --- | --- | --- |
| 文旅用户信息 | `wenlv_user_info` | 4（用户 / 角色 / 关联 / 登录日志） |
| 文旅景区数据 | `wenlv_tourism` | 25（景区/酒店基础 + 酒店评论/价格日历、人流/预测、行程协同、行程提醒/通知、账单/结算、景区评论/到访、AI 会话/消息等） |

**数据规模（2026-12-09 实库统计）**：景区 14,910 条 / 392 城（5A 384、4A 5,091、3A 9,435；评分、坐标、封面 100% 补齐，参考票价 14,547 条）；酒店 12,750 家 / 432 城，100% 携程详情页直达。

景区种子数据 24 条，脚本幂等。`sql/` 下 32 个脚本按文件名顺序执行即可完成全量建库。

## 五、部署给其他人（队友 / 评委机）

> 目标：**装 3 个软件 → 双击 1 个脚本 → 打开浏览器**。不需要读代码、不需要手工改配置。
> 全流程实测：全新克隆 → 一键脚本 → 服务就绪，约 5~8 分钟（首次要下依赖）。

### 1. 前置软件（只有这三个，装一次）

| 软件 | 版本要求 | 下载地址 |
| --- | --- | --- |
| JDK | **17 或更高** | <https://adoptium.net/zh-CN/temurin/releases/?version=17> |
| Node.js | **18+（推荐 20 LTS）** | <https://nodejs.org/zh-cn/download> |
| MySQL | **8.0** | <https://dev.mysql.com/downloads/mysql/> |

装完确认三个命令都能用：`java -version`、`node -v`、`mysql --version`。
MySQL 安装时设置的 **root 密码要记住**，第 2 步会问一次。

### 2. 拿到代码

```bash
git clone https://gitee.com/zuimengmiexin/wenlv-demo.git
```

也可以网页上 Download ZIP 后解压（ZIP 没有 git 历史，只能看不能提交）。
**建议路径不含中文和空格**，例如 `D:\wenlv-demo`。

### 3. 双击一键部署

Windows 上双击项目根目录的 **`一键本地部署.cmd`**；或者在该目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\deploy-local.ps1
```

脚本会自动完成六件事，中途只需要输入一次 MySQL root 密码：

| 步骤 | 做了什么 |
| --- | --- |
| 1 | 检查 JDK / Node 版本，缺了直接告诉你装哪个 |
| 2 | 生成 `scripts\.env.local` 与 `backend\config\application-local.yml`（后者不入库，避免密钥外泄） |
| 3 | 建库并导入 `sql\` 下 **全部 32 个脚本**（14,910 条景区 / 392 城、12,750 家酒店 / 432 城，全部酒店携程详情页直达） |
| 4 | 打包后端 jar；机器上没有 Maven 时**自动下载**一份到 `.tools\maven` |
| 5 | 启动后端 8080、前端 5173，等 `/api/v1/health` 真返回 `database:UP` |
| 6 | 打开浏览器 <http://localhost:5173/> |

### 4. 访问

| 入口 | 地址 |
| --- | --- |
| 前端 | <http://localhost:5173/> |
| 后端 | <http://localhost:8080> |
| 接口文档 | <http://localhost:8080/doc.html> |
| 默认账号 | `admin / 123456` |

### 5. 密钥与能力对照（**不填也能跑**，只是对应能力降级）

`.env.local` 里的密钥全部可选，脚本不会因为缺 key 报错：

| 变量 | 不填的后果 |
| --- | --- |
| `DB_PASSWORD` | **必填**，脚本会问你 |
| `LLM_API_KEY` / `LLM_BASE_URL` | AI 伴游对话返回中文降级提示，其余功能正常 |
| `AMAP_KEY` | 批量抓取酒店数据的脚本不可用，前台展示不受影响 |
| `MEITUAN_TOKEN` | 定时刷新参考价的脚本不可用，前台展示不受影响 |
| OBS 配置（`.env.cloud.local`） | 图片上传走本地磁盘，不影响体验 |

> **要给队友完整 AI 效果**：把 `LLM_API_KEY` / `LLM_BASE_URL` 私下发给他，让他填进自己的 `.env.local`。
> **不要**把密钥提交到 git，也别贴在群公告里——Gitee 仓库是公开的。

### 6. 常用参数与停止服务

```powershell
# 改过后端代码，强制重新打包
powershell -ExecutionPolicy Bypass -File scripts\deploy-local.ps1 -Rebuild

# 清空并重建数据库（会丢数据）
powershell -ExecutionPolicy Bypass -File scripts\deploy-local.ps1 -ResetDb

# 跳过密码询问（CI / 演示机）
powershell -ExecutionPolicy Bypass -File scripts\deploy-local.ps1 -DbPassword 123456
```

停止服务：双击 `scripts\stop-local.cmd`（只停 8080 / 5173，不动 MySQL）。

### 7. 常见问题

| 现象 | 原因 / 处理 |
| --- | --- |
| `未找到 java` | JDK 没装或没进 PATH，重装后**重开终端** |
| 后端起来又挂，日志报 `Access denied` | MySQL root 密码填错：删掉 `scripts\.env.local` 里的 `DB_PASSWORD` 那行后重跑 |
| 打包卡在下载依赖 | 网络到 `maven.aliyun.com` 不通；可先设代理，或让对方提供 `.m2` 缓存 |
| 5173 打不开 | 端口占用：`scripts\stop-local.cmd` 后重跑；或手工 `cd frontend && npm run dev` 看报错 |
| 页面能开但没数据 | 数据库没导入：`-ResetDb` 重跑（会清库） |
| 地图空白 | `frontend/index.html` 里的百度地图 Key 需自己的域名白名单，浏览器控制台会有提示 |

### 8. 手工部署（不用脚本时）

```powershell
copy scripts\.env.local.example scripts\.env.local   # 填 DB_PASSWORD
powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1
cd backend; mvn -s maven-settings.xml -DskipTests package; cd ..
powershell -ExecutionPolicy Bypass -File scripts\start-local.ps1
cd frontend; npm install --registry=https://registry.npmmirror.com; npm run dev
```

## 六、Docker 一键部署（推荐）

> **别人电脑只需装 Docker Desktop（免费），不用本地装 MySQL / JDK / Node.js。**
> Docker Desktop 个人免费，商业用途 50+ 员工企业才需付费订阅。

### 1. 前置条件

- 安装 [Docker Desktop](https://www.docker.com/products/docker-desktop/)（Windows/Mac 免费）
- 启动 Docker Desktop，等待左下角图标变绿

### 2. 一键启动

```powershell
# 首次：把数据库密码写进 docker\.env（只需一次，文件已被 gitignore）
"DB_PASSWORD=123456" | Out-File -Encoding ascii docker\.env

# 一键构建并启动 MySQL + 后端 + 前端
docker compose -f docker/docker-compose.yml up --build -d
```

> 第一次会拉取 4 个镜像（mysql / maven / jre / node / nginx），按网速 5~15 分钟。
> 国内网络慢可先给 Docker Desktop 配镜像加速器。

### 3. 访问

| 服务 | 地址 |
| --- | --- |
| 前端 | <http://localhost:8081> |
| 后端 | <http://localhost:8080> |
| 接口文档 | <http://localhost:8080/doc.html> |
| MySQL | localhost:3306 |

默认账号：`admin / 123456`

### 4. 自动初始化说明

MySQL 容器**首次启动**会自动执行 `sql/` 目录下全部 SQL 文件（按文件名字母顺序，共 32 个）：
- `01_create_user_db.sql` → 建用户库
- `02_create_tourism_db.sql` → 建文旅库
- `03_hotel_extend.sql` → 酒店表扩展
- `03_seed_attractions.sql` → 景区种子数据
- `04_hotel_enhance.sql` → 酒店增强（设施/价格日历/评论）
- `04_import_5a_attractions.sql` → 5A 景区导入
- `05_update_5a_covers.sql` → 5A 景区封面
- `06_backfill_province.sql` → 回填省份
- `07_real_hotels.sql` → **高德POI 真实酒店数据 255 条**
- `08_meituan_prices.sql` → 52 条酒店真实价格回填
- `09_fix_hotel_calendar_reviews.sql` → 为 255 家酒店补齐未来 30 天日历与示例评论
- `10_crowd_data.sql` → 人流/热度数据
- `11_trip_collaboration.sql` → 行程协同表
- `12_expense.sql` → 记账/结算表
- `13_import_4a_attractions.sql` → **4A 景区导入 5,091 条**
- `14_import_3a_attractions.sql` → **3A 景区导入 9,435 条**
- `15_ctrip_hotels.sql` → **220 家酒店携程 ID / 直达详情页链接**
- `16_enrich_attractions.sql` → 4A/3A 评分、热度、封面、坐标补齐 + 重建人流
- `16_trip_reminder.sql` → 行程提醒 / 用户通知表
- `17/18/19_more_hotels.sql` → **高德POI 累计新增 13,720 家酒店（17 号 2,360 家/59 城、18 号 1,760 家/44 城、19 号 9,600 家/240 城）**
- `18_ticket_price.sql` → 4A/3A 门票参考价
- `19_ctrip_ids_more.sql` → **新增 1788 家酒店携程 ID（详情页标题已回验）**
- `21_purge_hotels_without_ctrip.sql` → 删除（软删）携程查不到门店的酒店，保证列表内预订按钮全部直达
- `22_more_cities_hotels.sql` → **新增 3,996 家酒店，覆盖全部 392 个景区所在城市**
- `22_nonheritage_category.sql` → 景区"非遗"分类
- `23/26/27_ctrip_*.sql` → 携程链接批量反查、库内更新，并逻辑删除反查未命中项（最终 **12,750 家 / 432 城，100% 直达携程详情页**；配套 `dataset/ctrip-match/` 进度文件）
- `24_trip_plan_markdown.sql` → AI 行程计划 Markdown 落库
- `30_attraction_review_visit.sql` → 景区评论 / 到访打卡表

无需手动导入，容器启动即就绪。后端容器会等 MySQL 健康检查通过后才启动，避免首次连接失败。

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

- 2026-12-10 已通过 CodeArts 代码智能体 + auto-deploy Skill（Terraform 1.9.8）在华为云自动开通 ECS/VPC/子网/安全组/EIP/KPS 等 11 个资源，完成应用部署与 6 项部署后验证，演示后一键销毁、费用归零（复现步骤见 `REDEPLOY.md`）。
- RDS / DCS / OBS / MaaS 通过环境变量与「接口 + 双实现」抽象接入，切换 `--spring.profiles.active=cloud` 即启用云上资源，业务代码零改动。
- 所有密钥只经环境变量注入，不入仓库、不入文档、不入聊天。

## 九、验收结果（本机实测）

| 验收项 | 结果 |
| --- | --- |
| 后端 `mvn -DskipTests package` | BUILD SUCCESS（110 个源文件） |
| 前端 `npm run build` | 成功（vue-tsc + vite） |
| 建表 | 4 + 25 = 29 张 |
| 景区种子 | 24 条（全量数据由 `sql/13`、`14` 等脚本扩充至 14,910 条） |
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
- 地图使用百度地图 GL（需在 `frontend/index.html` 配置自己的 Key 与域名白名单）；餐厅、门票、攻略仅建表与预留，未做业务闭环。
- 酒店已实现性价比排行 + 携程预订链接 + AI 对话推荐卡片 + 30 天价格日历；酒店数据为**高德地图POI真实数据**（**12,750 家 / 432 城，全部经携程公开联想接口反查（坐标距离硬约束 + 详情页标题回验）直达携程详情页**），通过 `scripts/fetch_real_hotels.py`、`scripts/fetch_ctrip_db.js` 等脚本抓取，仅调用公开接口、不爬携程/美团（合法合规）；价格由美团开放平台个人 Token 每日刷新（见 `docs/11`）。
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
- 4A 导入 5,091 条，3A 导入 9,435 条，合计 **14,526 条**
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

## 十五、更新日志

- **2026-12-09**：`main` 与 `hong` 同步。修复深色主题下人流预警行、行程提醒、酒店价格日历文字不可见的问题；README 数据规模全面刷新（景区 14,910 条 / 392 城，酒店 12,750 家 / 432 城，全部携程详情页直达）。
- **2026-12-08**：协作行程 / 酒店 / 主题 / 账单多项修复，LLM 调用超时增强；酒店扩充至 240+ 城（+11,360 家）并完成携程链接批量反查、逻辑删除未匹配项。
- **2026-12-07**：合并 `susu`（主题系统、AI 语音、MySQL 自启动与部署增强，保留 `hong` 全部功能）。
