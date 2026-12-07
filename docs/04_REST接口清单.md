# REST 接口清单（/api/v1）

> 统一响应：`{ "code": 0, "msg": "ok", "data": ... }`；鉴权头：`Authorization: Bearer <token>`。

## 一、认证

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | `/auth/register` | 注册普通用户（默认 VISITOR 角色）并自动登录 | 否 |
| POST | `/auth/login` | 账号密码登录，返回 token 与用户信息 | 否 |
| GET | `/auth/me` | 当前用户信息 | 是 |
| POST | `/auth/change-password` | 修改密码（含首次登录强制改密） | 是 |
| POST | `/auth/logout` | 退出登录（token 加入黑名单） | 是 |
| POST | `/auth/deactivate` | 账户注销（仅普通用户；逻辑删除账号并清理名下业务数据，用户名释放可重新注册） | 是 |

## 二、用户管理

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| GET | `/users` | 用户分页查询 | 是（管理员） |
| PUT | `/users/{id}/status` | 启用/禁用用户 | 是（管理员） |

## 三、景区

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| GET | `/attractions` | 分页 + 关键字 + 城市 + 等级筛选 | 是 |
| GET | `/attractions/{id}` | 景区详情 | 是 |
| POST | `/attractions` | 新增景区 | 是 |
| PUT | `/attractions/{id}` | 编辑景区 | 是 |
| DELETE | `/attractions/{id}` | 逻辑删除 | 是 |

分页参数：`page`（默认 1）、`size`（默认 10，最大 100）、`keyword`、`city`、`level`。

## 四、文件

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | `/files/upload` | 上传图片，返回可访问 URL | 是 |
| DELETE | `/files` | 删除文件（按 URL） | 是 |

## 五、AI 伴游

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | `/ai/chat` | 普通对话 | 是 |
| POST | `/ai/chat/stream` | SSE 流式对话 | 是 |
| GET | `/ai/sessions` | 我的会话列表 | 是 |
| GET | `/ai/sessions/{id}/messages` | 会话消息 | 是 |

## 六、系统

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/health` | 健康检查，返回应用与数据库状态 |

## 七、错误码

| code | 含义 |
| --- | --- |
| 0 | 成功 |
| 400 | 参数错误 |
| 401 | 未登录或 token 失效 |
| 403 | 无权限 |
| 404 | 资源不存在 |
| 500 | 服务异常 |
| 1001 | 用户名或密码错误 |
| 1002 | 账号已禁用 |
| 1003 | LLM 未配置 |

## 八、角色权限

| 角色 | 权限 |
| --- | --- |
| ADMIN | 用户管理、景区新增/编辑/删除、文件上传/删除，以及全部只读功能 |
| VISITOR | 景区浏览、景区详情、AI 伴游、个人中心改密；不能管理用户、不能修改景区、不能上传文件 |

说明：

- 注册用户默认分配 `VISITOR` 角色。
- 后端通过 Spring Security `hasRole("ADMIN")` 限制用户管理与景区写操作。
- 前端按 `user.roles` 隐藏「用户管理」菜单和景区新增/编辑/删除按钮。
- 普通用户直接访问 `/users` 或调用写接口，后端返回 403。

## 九、景区统计与数据集备份

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| GET | `/attractions/stats` | 景区总数、城市数、5A 数、收费景区均价、城市分布 | 是 |
| POST | `/dataset/backup?date=yyyyMMdd` | 把项目 dataset 目录上传到 OBS | 是（仅 ADMIN） |
