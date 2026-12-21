# P95 出数提取

从 APP 导出的 `flight-diagnostics-*.jsonl` 生成一行 Markdown 表格，直接粘贴到
[P95 出数说明](../../P95出数_面板与落盘_使用与复测_v0.9.3.md) 的出数记录表，避免人工抄写错位。

## 用法

```powershell
python p95_report.py flight-diagnostics-20261208.jsonl
python p95_report.py flight-diagnostics-20261208.jsonl --row-only
```

只读导出文件，不连接后端、不修改记录、不需要 Android 环境。

## 取数口径

- 样本、失败、P95、最大取自 `end` 记录（v0.9.3 P95 出数版起）。
- 文件没有 `end`，或 `end` 是旧版 APP 导出（无 P95 汇总）时，退回最后一次 10 秒采样，并在 stderr 提示。
- 接收 Hz、提交 Hz 取自最后一次 `sample`，不是屏幕 GPU 帧率。
- 判据：P95 ≤ 100 ms 且失败为 0 记“达标”；有失败记“P95达标但有失败”，须逐条说明；失败数缺失记“P95达标但失败数缺失”，不按 0 失败算达标；无样本记“无有效样本”，不算达标。
- 缺 `time_utc_ms` 时日期列显示 `-`，不落成 1970。
- 坏行直接报错退出，不静默跳过，避免少算样本。

## 自测

```powershell
python test_p95_report.py
```
