# 云端复现部署指南（REDEPLOY.md）

> 云端资源已于 2026-12-10 销毁（11 个资源：ECS/VPC/子网/安全组/EIP/KPS 密钥对，费用归零）。
> 数据库备份保留在 `D:\ict\wenlv-demo-backup\wenlv_backup_20261210.sql`（107MB，含全部行程/用户/评论数据）。
> 按本文档可在 20~30 分钟内完整复现云端部署。
>
> 🔒 **安全约定（2026-12-10 起）**：本文件与整个仓库**不含任何明文密钥**。HW_ACCESS_KEY / HW_SECRET_KEY /
> MAAS_API_KEY / AMAP_KEY 全部在运行前以 PowerShell 环境变量注入（见第二节）。此前曾发生密钥明文入库事故，
> 已用 git-filter-repo 完成全历史改写；旧提交（c4ddd50）在 Gitee 服务端可能仍有悬挂对象、待其 GC。
> 涉事旧密钥**尚未轮换**，尽快在控制台完成轮换是唯一彻底兜底措施。

## 一、前置条件（本机一次性配置）

1. **auto-deploy skill**（含本会话的全部补丁）：
   `C:\Users\zs\.codearts\skills\auto-deploy\` —— 已安装，勿删
2. **terraform**：`C:\Users\zs\.codearts\bin\terraform.exe`（v1.9.8）—— 已安装
3. **Git Bash**：`C:\Users\zs\.workbuddy\binaries\PortableGit\versions\1.2.0\bin`（bash/ssh/scp）—— 已有
4. **AK/SK**：子用户 `auto-deploy`（IAM 权限：ECS/VPC/EVS 管理 + IMS/KMS 查询）
   - 在华为云 IAM 控制台生成新访问密钥后，只写入本机环境变量（见第二节），不写入任何文件
5. **gitee 代码**：https://gitee.com/zuimengmiexin/wenlv-demo.git（含全部修复：i18n/分段折叠/缓存头/amap/nginx 超时）

## 二、一键部署（PowerShell，整段粘贴执行）

### 推荐：deploy-cloud.ps1（自动注入 AMAP_KEY，防复发）

```powershell
$env:HW_ACCESS_KEY = "<你的HW_ACCESS_KEY>"        # 运行前手动填入，勿写进任何文件
$env:HW_SECRET_KEY = "<你的HW_SECRET_KEY>"
D:\ict\wenlv-demo\deploy-cloud.ps1 -DbPassword "你的数据库密码"
# 试运行（不实际部署，校验密钥是否齐全）：加 -DryRun
```

> ⚠️ **防复发（2026-12-15 起）**：曾发生 AMAP_KEY 只改了云端 .env、部署命令漏带
> `--env "AMAP_KEY=..."`，重新部署后问题复发。本脚本自动从 `scripts\.env.local`
> （已被 .gitignore 忽略，不入库）读取 AMAP_KEY / LLM_API_KEY 并以 `--env` 注入，
> **AMAP_KEY 缺失会直接报错中止**。若手动执行下方原版命令，必须保留
> `--env "AMAP_KEY=..."` 行，值取自 `scripts\.env.local`。

### 原版手动命令（备用）

```powershell
$env:PATH = "C:\Users\zs\.codearts\bin;C:\Users\zs\.workbuddy\binaries\PortableGit\versions\1.2.0\bin;$env:PATH"
$env:HW_ACCESS_KEY = "<你的HW_ACCESS_KEY>"        # 运行前手动填入，勿写进任何文件
$env:HW_SECRET_KEY = "<你的HW_SECRET_KEY>"
python C:\Users\zs\.codearts\skills\auto-deploy\scripts\auto_deploy.py `
  --repo D:\ict\wenlv-demo --app-name wenlv-demo --region cn-north-4 `
  --flavor-tier performance `
  --env "DB_PASSWORD=你的数据库密码" `
  --env "LLM_API_KEY=<你的MAAS_API_KEY>" `
  --env "LLM_BASE_URL=https://api.modelarts-maas.com/v2" `
  --env "AMAP_KEY=<你的AMAP_KEY>" --yes
```

预计 15~25 分钟。完成后：
- 前端：`http://<EIP>:8081`（8081 已在 Terraform 模板中自动开放）
- 后端：`http://<EIP>:8080`（根路径 401 属正常）

## 三、数据恢复（可选，恢复备份的行程/账号数据）

部署完成后，EIP 在输出里（`.auto-deploy\` 产物或部署日志）。执行：

```powershell
$EIP = "<新的EIP>"
# 1) 导入备份（两个库一起恢复，含 drop+create）
scp -i "D:\ict\wenlv-demo\.auto-deploy\keys\auto-deploy-key-wenlv-demo" `
  "D:\ict\wenlv-demo-backup\wenlv_backup_20261210.sql" root@$EIP:/tmp/restore.sql
ssh -i "D:\ict\wenlv-demo\.auto-deploy\keys\auto-deploy-key-wenlv-demo" root@$EIP `
  "sudo docker exec -i wenlv-mysql sh -c 'mysql --default-character-set=utf8mb4 -uroot -p`$MYSQL_ROOT_PASSWORD' < /tmp/restore.sql 2>/dev/null && echo RESTORED"
```

> ⚠️ 注意：备份内含历史账号口令 hash 与登录日志，仅限本机保存，勿公开传播；演示账号口令见本地备注。
> ⚠️ 若新部署的 DB_PASSWORD 与备份无关，恢复数据不影响（备份含建库语句）。

## 四、部署后验证清单

1. 侧栏底部有 `build 时间戳`（非缓存旧版本的标志）
2. dashboard 景区名中文正常（无乱码）
3. 协作行程页底部有 `📋 规划成果` 折叠条（内含章节分段下拉）
4. 酒店推荐点「携程预订」→ 打开**同名酒店**详情页
5. 设置出发日期 → 行程提醒页自动出现出发提醒
6. 点「AI 重新规划」不报 504（nginx 300s 超时）

## 五、再次销毁（停止计费）

```powershell
$env:PATH = "C:\Users\zs\.codearts\bin;C:\Users\zs\.workbuddy\binaries\PortableGit\versions\1.2.0\bin;$env:PATH"
$env:HW_ACCESS_KEY = "<你的HW_ACCESS_KEY>"        # 运行前手动填入，勿写进任何文件
$env:HW_SECRET_KEY = "<你的HW_SECRET_KEY>"
python C:\Users\zs\.codearts\skills\auto-deploy\scripts\destroy.py --workdir D:\ict\wenlv-demo\.auto-deploy\terraform
# 交互输入 yes；非交互环境直接运行：
# cd D:\ict\wenlv-demo\.auto-deploy\terraform; terraform apply "destroy.tfplan"
```

## 六、已知注意事项

- **前端部署**：改前端代码后，在 ECS 上用 node 容器构建 + compose up（见 docker-compose.yml frontend 挂载模式）；
  或直接重跑 auto_deploy.py（会重建镜像）
- **8081 安全组**：Terraform 模板已含（app_port=8080 时自动开 8081）
- **数据库重导乱码**：MySQL entrypoint 导入默认 latin1——本仓库 `docker/mysql-charset.cnf` 已挂载修复，无需处理
- **携程链接**：已改为实时反查（`/api/v1/hotels/{id}/ctrip-link`），存量错位数据不再影响
