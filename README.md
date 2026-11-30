# 旋翼遥控与无人机仿真协作仓库

**PR #4 进度截至 2026-11-29；本次文档同步日期为 2026-11-30。** 本 PR 包含 Android v0.9.3 HUD 和三机独立操控后端；后端运行代码以 `288f764` 为准，实际飞机参数未确认，三机统一使用 RotorPy 默认 Crazyflie 模型。PR 尚未合并 main。

- [11.23—11.29 完成任务](docs/reviews/后端进度对齐与功能清单_20261129.md#上周完成任务)
- [当前问题与后续任务](docs/reviews/后端进度对齐与功能清单_20261129.md#当前问题与后续任务)
- [完整后端功能与评审清单](docs/reviews/后端进度对齐与功能清单_20261129.md) · [11.29 验证摘要](docs/validation/后端默认机型对齐_20261129_验证摘要.json)

11/28 完成两份候选交付包复核；11/29 完成默认模型约束、专项回归、三控八路 SSE 负载复测及进度对齐。局部 GNSS、回放和 UE 接口是 11/21 已有能力，继续保留。参数、任务和新调度保护策略仍留评审，未纳入运行。

2026-11-03 是目录整理的历史日期，不代表本 PR 当前的功能截止日。

## 按职责进入工程

| 负责内容 | 工程目录 | 首先阅读 | 启动/开发入口 |
| --- | --- | --- | --- |
| 前端 B：手机界面、摇杆、地图和状态展示 | [VrxFusionRemote/](VrxFusionRemote/) | [三机使用说明](VrxFusionRemote/使用与三机联调_v0.9.0.md) | Android Studio 打开此目录 |
| 后端 A：动力学、三机控制权、状态服务和安全校验 | [backend/](backend/) | [后端说明](backend/README.md) | VS Code 打开此目录；run_backend.py |
| UE C：场景画面、坐标转换和渲染接入 | 甲方/UE 端工程另行提供 | [协作分工](docs/仓库目录与分工.md) | backend/core/ue/ 仅是历史桥接源码与骨架 |
| 前后端联调、测试及交接 | [docs/](docs/) | [联调快速开始](docs/联调快速开始.md) | 统一地址 HTTP + SSE |

```text
AppRemoteControlProject/
├── VrxFusionRemote/     Android 前端，保留原工程路径
├── backend/             当前独立操控后端，含三维核心与回归用例
├── docs/                协作目录、接口入口、联调与历史验证摘要
└── CONTRIBUTING.md      提交与协作约定
```

## 当前如何联调

在仓库根目录的终端执行：

```powershell
cd backend
python run_backend.py --doctor
python run_backend.py --mode independent --host 0.0.0.0 --port 8765
```

前端工程用 Android Studio 打开 `VrxFusionRemote`；新环境依照各自说明安装依赖。三台手机和只读端填同一个 `http://后端电脑IPv4:8765`，分别选择操纵端 1/2/3 或只读观察。

每个操纵端只控制自己绑定的飞机，但所有端都能看到三机位置与状态；位置单位 m。只读凭据的写入由服务器拒绝。当前是仿真系统，尚无真实飞机/指环/语音硬件或 UE 视频验收结论。

## 接口与协作入口

- [前后端接口与三机联调](backend/前端对接_三机独立操控.md)
- [当前 OpenAPI](backend/openapi_independent.json)
- [配置样例](backend/cluster_config.json) · [公开开发凭据样例](backend/independent_credentials.json)
- [目录、负责人和历史文件说明](docs/仓库目录与分工.md)
- [提交约定](CONTRIBUTING.md) · [验证记录索引](docs/README.md)

`VrxFusionRemote/server/` 和旧 WebSocket 协议文档属于历史工具；当前三机联调只启动 `backend/` 的 independent 服务。不要同时在同一端口运行历史 server.py。

旧 single/cluster/unified 模式和旧版文档保留供兼容回归。其他分支中的 `vertical_dynamics/` 是旧竖直模块，不代替 main 中的当前三维后端。

## 验证基线

2026-11-29：默认模型专项 4 项通过；后端 191 项中 190 通过、1 项 `CONFIG_SAVE_FAILED` 错误，临时配置替换时的 WinError 5 尚未解决；动力学 26 项通过、1 项历史产物检查按条件跳过。30 秒本机混合负载收到 1,784 条运动回执，逐机 HTTP 往返 P95 5.32–5.74 ms，八路 SSE 各 25 Hz；最大客户端接收间隔约 71.16 ms，仍需跟踪尾部抖动。详见 [验证摘要](docs/validation/后端默认机型对齐_20261129_验证摘要.json)。

以上是本机仿真结果，手机局域网、实际 HUD 刷新、UE/外设和长时运行仍待联合验收。2026-11-03 目录整理、10-20 后端测试和 [v0.9.0 前端报告](VrxFusionRemote/验证报告_v0.9.0.md)保留为历史记录，不替代本轮结果。2026-11-30 只同步文档，未重新执行上述测试。
