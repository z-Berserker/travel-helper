# 主题风格系统 · 扩展接入指引

本目录是「主题风格系统」的视觉能力层：风格定义、校验、令牌生成、装饰器与应用编排。新增风格或元素风格不需要改动核心渲染逻辑。

## 一、风格定义 Schema

一个风格由四类视觉维度共同定义，见 `src/types/style.ts` 的 `StyleDefinition`：

| 字段 | 说明 |
| --- | --- |
| `styleId` | 唯一稳定标识，小写字母/数字/下划线，≤20 字符 |
| `name` / `description` | 名称与一句话描述 |
| `groupId` | `classic`（经典配色组）或 `visual`（视觉风格组） |
| `scheme` | `light` / `dark` 明暗基调 |
| `palette` | 主色 / 强调色 / 页面底色 / 卡片底色 / 文字色 / 边框色，正文对比度须 ≥4.5:1 |
| `texture` | 纹理类型（纯色、点阵、网格、光晕、噪点、金属拉丝、装甲分割、像素块、渐变光带、纸纹）与参数 |
| `image` | 图像呈现方式、图标风格、装饰图形规则 |
| `form` | 圆角、边框、阴影、字体族、材质感 |
| `thumbnail` | 缩略预览色板与预览标识 |
| `applicableScenes` / `pros` / `cons` | 适用场景、优点、缺点说明 |
| `decorators` | 引用的装饰器 key 列表 |

## 二、新增一个风格

1. 在 `src/theme/presets.ts` 的 `BUILTIN_STYLE_DEFINITIONS` 中追加一个完整定义。
2. 视觉风格组的新风格必须与同组每个已有风格在 ≥2 个视觉维度存在可辨识差异，否则 `StyleValidator` 会以 `DEF_COLOR_ONLY` 拒绝注册。
3. 运行 `npm run dev` 或 `npm run build`：`scripts/gen-theme-manifest.mjs` 会自动生成首屏清单到 `public/theme-manifest.js`，`index.html` 无需手改。
4. 运行时注册自定义风格可使用 `styleRegistry.register(definition)`，校验通过后调用 `setEnabled(id, true)` 自动上架到对应分组。

## 三、新增一个装饰器（复杂特效）

1. 在 `src/theme/decorators.ts` 的 `BUILTIN_DECORATORS` 中登记 `[key, className]`。
2. 在 `src/styles/themes.css` 中为对应 `html.<className>` 编写视觉规则。
3. 在风格定义的 `decorators` 数组中引用该 key。

## 四、新增一个元素风格

- 卡片风格 / 背景元素 / 圆角：扩展 `src/types/style.ts` 的枚举常量，补齐 `src/theme/validator.ts` 白名单与 `src/styles/themes.css` 对应 `data-*` 规则。
- 自定义主色：由 `ContrastChecker` 统一执行对比度校验与自动校正。

## 五、验证命令

```bash
npm run test    # 单元测试（校验器 / 差异化 / 对比度 / 令牌 / 注册 / 降级 / 视觉资产）
npm run build   # 类型检查 + 生产构建（构建前自动生成首屏清单）
```

## 六、视觉差异验收清单

| 页面 / 元素 | 配色 | 图案与纹理 | 图像与插画 | 形态与质感 |
| --- | --- | --- | --- | --- |
| 登录 / 注册页 | 背景渐变与主色 | `#app::before` 纹理 + 登录页装饰图形 | logo 与图片滤镜 | 登录卡片描边 / 切角 / 发光 / 像素化 |
| 侧边栏 / 顶栏 | 主色与明暗 | 金属拉丝、网格、霓虹光带 | 品牌字效与图标风格 | 分割线、发光、切角、字距 |
| 表格 | 表头底色 | 描边、网格、斑马纹 | — | 圆角 / 边框宽度 / 阴影 |
| 表单控件 | 聚焦色 | 内发光 / 网格 | — | 圆角、边框、材质 |
| 弹窗 / 抽屉 | 标题色 | 光晕 / 纸纹 | — | 描边、切角、投影 |
| 标签 / 分页 | 主色 | — | — | 圆角 / 块状 / 像素阴影 |
| 卡片 / 图表容器 | 主色与底色 | 材质纹理 | 图片滤镜 | 圆角、边框、阴影、字体 |

量化验收：纹理不透明度 0.06~0.18；正文对比度 ≥4.5:1；风格切换 <200ms；过渡动画 <300ms；切换前后无白屏与元素错位。