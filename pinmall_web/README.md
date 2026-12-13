# pinmall_web

拼汇商城（PinMall）前端工程，基于 Vue 3 + Vite + Element Plus。

## 技术栈

- Vue 3（`<script setup>`）
- Vite
- Vue Router / Pinia
- Element Plus（组件按需引入，命令式 API 样式手动引入）
- Axios

## 本地开发

```bash
npm install
npm run dev
```

默认访问 `http://localhost:5173`，开发服务器已将 `/api` 与 `/uploads` 代理到 `http://localhost:8080`。

## 构建

```bash
npm run build
npm run preview
```

## 样式规范

- 设计令牌统一在 `src/style.css`：品牌色 `--color-brand`、语义色、8pt 间距 `--space-*`、圆角 `--radius-*`、动效 `--motion-*` 与 `--ease-out`
- Element Plus 主题变量已在 `:root` 覆盖，组件无需单独改色
- 页面样式一律使用令牌变量，禁止硬编码色值（如 `#e02e24`）和装饰性渐变
- 可交互元素触控目标不小于 44px，过渡时长 150–300ms，并遵循 `prefers-reduced-motion`
- 路由切换动画类 `.page-*` 定义在全局样式，页面无需重复实现

## 目录结构

- `src/api`：接口封装，按 admin（管理端）/ merchant（商家端）/ buyer（买家端）划分
- `src/views`：页面组件，按三端划分
- `src/layouts`：三端布局
- `src/router`：路由配置
- `src/stores`：Pinia 状态
- `src/utils`：请求封装与工具函数
- `src/components`：通用组件
