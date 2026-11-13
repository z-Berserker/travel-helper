# VPC、OBS、MaaS 接入步骤

> 本文只描述操作步骤与配置项，不包含任何真实密钥。
> 云资源需在华为云控制台创建；创建前请确认 Region 与费用。

## 一、目标与顺序

```
创建 VPC（免费） → 创建 OBS 桶 → 开通 MaaS 并获取 Key → 填写环境变量 → cloud profile 验证
```

## 二、VPC

VPC 用于后续 ECS、RDS、DCS 与 OBS、MaaS 的网络规划，本身不收费。

1. 控制台进入「网络 → 虚拟私有云 VPC」。
2. 创建 VPC：名称 `wenlv-vpc`，网段 `192.168.0.0/16`。
3. 创建子网：`wenlv-subnet`，网段 `192.168.1.0/24`。
4. 创建安全组：`wenlv-sg`
   - 入方向：22（仅运维 IP）、80、443
   - 出方向：默认全部
5. 记录 Region、VPC ID、子网 ID，后续 ECS/RDS/DCS 选同一组。

> 只接 OBS 和 MaaS 时，VPC 可以先建好但不必创建 ECS；OBS 与 MaaS 通过公网访问。

## 三、OBS

### 1. 创建桶

1. 控制台进入「存储 → 对象存储服务 OBS → 创建桶」。
2. 桶名：`wenlv-demo-<你的唯一后缀>`。
3. Region：与后续 ECS 一致。
4. 桶策略：**私有读写**。
5. 记录桶名与 endpoint，例如：
   - `https://obs.cn-southwest-2.myhuaweicloud.com`

### 2. 创建访问凭据

1. 控制台进入「统一身份认证 IAM → 用户 → 创建用户」。
2. 只授予该桶的 `PutObject`、`DeleteObject`、`GetObject` 权限。
3. 创建访问密钥 AK/SK。
4. **AK/SK 不要发到聊天或提交到仓库**，建议直接写入 DEW 或本机环境变量。

### 3. 可选：公网访问

- 私有桶不能直接匿名访问图片。二选一：
  - 配置 CDN 回源 OBS，设置 `OBS_PUBLIC_URL` 为 CDN 域名；
  - 或后端改为返回带签名的临时 URL（需要额外改造）。
- 当前实现默认返回 `public-url + objectKey`；不配置 public-url 时按 `https://<bucket>.<endpoint-host>/<key>` 拼接。

### 4. 配置项

```bash
OBS_ENDPOINT=https://obs.cn-southwest-2.myhuaweicloud.com
OBS_BUCKET=wenlv-demo-xxxx
OBS_AK=<你的 AK>
OBS_SK=<你的 SK>
OBS_PUBLIC_URL=
```

代码位置：

- `backend/src/main/java/com/wenlv/storage/ObsFileStorage.java`（已实现 putObject/deleteObject）
- `backend/src/main/java/com/wenlv/config/ObsProperties.java`
- `backend/src/main/resources/application-cloud.yml`

## 四、MaaS

### 1. 开通模型

1. 控制台进入「人工智能 → MaaS 模型即服务 → 模型广场」。
2. 选择模型：`DeepSeek-V4.1-Flash-1017`，备选 `openPangu-2.0-Flash`。
3. 创建预置服务或按控制台提示开通推理服务。
4. 创建 API Key，记录推理端点与模型名。
5. 设置 Tokens 额度告警。

### 2. 先用 curl 验证

```bash
curl -X POST "$MAAS_BASE_URL/chat/completions" \
  -H "Authorization: Bearer $MAAS_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{"model":"'$MAAS_MODEL'","messages":[{"role":"user","content":"你好"}]}'
```

- 若返回 OpenAI 兼容结构（`choices[0].message.content`），项目无需改代码。
- 若 MaaS 使用 AK/SK 签名或不兼容路径，只修改 `LlmClient`，业务层不动。

### 3. 配置项

```bash
MAAS_API_KEY=<你的 API Key>
MAAS_BASE_URL=<控制台给出的推理端点，填写到 /v1>
MAAS_MODEL=deepseek-v4.1-flash-1017
```

## 五、启动与验证

启动方式二选一：

- 只验证 OBS 与 MaaS（数据库仍用本地 MySQL）：`--spring.profiles.active=local,obs`
- 完整云端（RDS + DCS + OBS + MaaS）：`--spring.profiles.active=cloud`

> `obs` profile 会让 `ObsFileStorage` 生效，`LocalFileStorage` 自动让位。

1. 临时设置环境变量（PowerShell）：

```powershell
$env:SPRING_PROFILES_ACTIVE="cloud"
$env:OBS_ENDPOINT="https://obs.cn-southwest-2.myhuaweicloud.com"
$env:OBS_BUCKET="wenlv-demo-xxxx"
$env:OBS_AK="..."
$env:OBS_SK="..."
$env:OBS_PUBLIC_URL=""
$env:MAAS_API_KEY="..."
$env:MAAS_BASE_URL="..."
$env:MAAS_MODEL="deepseek-v4.1-flash-1017"
```

2. 启动时仍需数据库与 Redis；若暂未开通 RDS/DCS，可先只验证 OBS/MaaS 的客户端连通性，不要启动完整应用。

3. 完整启动后验证：

| 项 | 请求 | 预期 |
| --- | --- | --- |
| AI 配置 | `GET /api/v1/ai/config` | `configured=true`，model 正确 |
| AI 对话 | `POST /api/v1/ai/chat` | `degraded=false` |
| 文件上传 | `POST /api/v1/files/upload` | 返回 OBS URL |
| 文件访问 | 浏览器打开返回的 URL | 200（私有桶需 CDN 或签名） |

## 六、费用与安全

- VPC、子网、安全组：0 元。
- OBS 空桶：0 元；存储、请求、公网下行流量收费。
- MaaS：按 Tokens 计费，调用才产生费用。
- OBS 桶保持私有，不要设置匿名公共读。
- AK/SK 只写入 DEW、环境变量或本机 gitignore 配置，禁止提交。
- 同 Region 访问 OBS 优先走内网，减少流量费。
## 七、本项目网络参数记录

> 以下 ID 不属于密钥，可记录在文档中；AK/SK 与 API Key 仍只放在本机被 gitignore 的文件里。

| 项 | 值 | 备注 |
| --- | --- | --- |
| Region | 华南-广州（cn-south-1） | 以控制台为准；需与 OBS、MaaS 可用区一致 |
| VPC | `<你的 VPC ID>` | 建议名称 `wenlv-vpc` |
| 子网 | `<你的子网 ID>` | 建议名称 `wenlv-app-subnet`，网段以控制台为准 |
| 安全组 | `<你的安全组 ID>` | 截图中对应 `default` 安全组，建议改名 `wenlv-sg` |
| 路由表 | 默认 | 暂不需要 NAT |
| IPv6 | 未启用 | 可删除 `::/0` 入方向规则 |

安全组当前应满足：

- 入方向：`22`（仅本机公网 IP/32）、`80`（`0.0.0.0/0`）、`443`（`0.0.0.0/0`）。
- 出方向：IPv4 全部协议 `0.0.0.0/0`。
- 禁止保留 `0.0.0.0/0` 或 `::/0` 的全端口规则。
- 当前无 ECS，安全组暂不关联实例，规则用于后续绑定。

## 八、OBS 验证记录

2026-11-11 实测通过：

- 启动方式：`--spring.profiles.active=local,obs`
- 上传接口：`POST /api/v1/files/upload`
- 返回：`code=0`，URL 形如 `https://<你的 OBS 桶名>.obs.cn-south-1.myhuaweicloud.com/wenlv/202611/<uuid>.png`
- 对象前缀：`wenlv/年月/`
- 私有桶直链访问返回 403，属预期；前端展示需 CDN 回源或后端签名 URL。
- 桶策略需同时允许对象动作与 `GetBucketLocation`（SDK 预检），否则会返回 403 AccessDenied。

待办：MaaS 尚未验证；前端图片展示方案待定。

## 九、OBS 签名 URL

私有桶不能匿名访问，已实现后端签名 URL 用于前端展示：

- 接口：`GET /api/v1/files/signed?url=<原始OBS URL>`，返回 `{ "url": 原始URL, "signedUrl": 签名URL }`。
- 签名有效期：3600 秒。
- 景区接口（分页与详情）额外返回 `coverImageSigned` 字段，前端优先用它显示封面；`coverImage` 仍保留原始 URL 用于编辑保存。
- 非 OBS 域名（例如种子数据的 picsum 外链）不会被签名，原样返回。
- 签名 URL 会过期，禁止写回数据库。

2026-11-11 实测：

| 项 | 结果 |
| --- | --- |
| 上传对象 | `wenlv/202611/<uuid>.png` |
| 签名接口 | 返回带签名的 URL |
| 签名 URL 访问 | HTTP 200 |
| 景区分页 | `coverImageSigned` 为 picsum 原 URL（未误签名） |
| 后端日志 | 无异常 |

涉及文件：

- `backend/src/main/java/com/wenlv/storage/FileStorageService.java`
- `backend/src/main/java/com/wenlv/storage/ObsFileStorage.java`
- `backend/src/main/java/com/wenlv/module/file/controller/FileController.java`
- `backend/src/main/java/com/wenlv/module/attraction/entity/Attraction.java`
- `backend/src/main/java/com/wenlv/module/attraction/service/AttractionService.java`
- `frontend/src/api/attraction.ts`
- `frontend/src/views/attraction/AttractionListView.vue`
- `frontend/src/views/attraction/AttractionDetailView.vue`

## 十、OBS 模式双击入口

- 快捷方式：`双击启动文旅Demo-OBS模式.lnk`
- 启动器：`scripts/launch-demo-obs.mjs`
- 行为：读取 `.env.local` + `.env.cloud.local`，以 `local,obs` 启动后端，上传走 OBS；启动前会停止旧的文旅后端，避免端口复用。
- 日志：`scripts/launch-demo-obs.log`
- 已实测：2026-11-11 双击入口启动成功，上传返回 `https://<你的 OBS 桶名>.obs.cn-south-1.myhuaweicloud.com/...`。
