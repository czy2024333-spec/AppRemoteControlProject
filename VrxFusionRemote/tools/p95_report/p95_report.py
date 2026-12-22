"""从APP导出的flight-diagnostics JSONL提取P95出数行，避免人工抄写错位。

只读导出文件，不连接后端、不修改记录；判据与PERF-001一致（P95≤100ms）。
"""
import argparse
import json
import sys
from datetime import datetime

P95_LIMIT_MS = 100.0


def load(path):
    """返回(start, last_sample, end)。坏行直接报错，不能静默丢样本。"""
    start = last_sample = end = None
    with open(path, encoding="utf-8") as handle:
        for number, line in enumerate(handle, 1):
            line = line.strip()
            if not line:
                continue
            try:
                record = json.loads(line)
            except json.JSONDecodeError as error:
                raise ValueError(f"第{number}行不是合法JSON：{error}") from error
            kind = record.get("type")
            if kind == "start":
                start = record
            elif kind == "sample":
                last_sample = record
            elif kind == "end":
                end = record
    if start is None:
        raise ValueError("缺少start记录，可能不是本APP导出的诊断文件")
    return start, last_sample, end


def verdict(p95, failures):
    """无样本不能算达标；有失败不能只报成功P95；失败数缺失也不能按0算。"""
    if p95 is None:
        return "无有效样本"
    if p95 > P95_LIMIT_MS:
        return "P95超标"
    if failures is None:
        return "P95达标但失败数缺失"
    return "达标" if not failures else "P95达标但有失败"


def row(start, last_sample, end):
    """end缺失或为旧版导出时退回最后一次采样，数值来源由调用方另行提示。"""
    summary = end if end and "ack_attempts_total" in end else (last_sample or {})
    p95 = summary.get("ack_p95_upper_ms")
    # 缺失就是未知，不能默认为0：否则“有失败”会被算成“达标”，掩盖问题。
    failures = summary.get("ack_failures_total")
    successes = summary.get("ack_successes_total")
    # 无成功样本时max是初始值0，必须显示“-”，不能让人误读成“最大时延0ms”。
    max_ms = summary.get("ack_max_ms") if p95 is not None else None
    receive = (last_sample or {}).get("receive_hz")
    compose = (last_sample or {}).get("compose_commit_hz")

    def num(value, digits=0):
        return "-" if value is None else format(value, f".{digits}f")

    def text(value, limit=48):
        return (value or "-").replace("|", "/")[:limit] or "-"

    # 没有时间戳时显示“-”，不能落到1970，否则表里会出现看起来像真实记录的假日期。
    stamp_ms = start.get("time_utc_ms")
    stamp = datetime.fromtimestamp(stamp_ms / 1000).strftime("%Y-%m-%d %H:%M") if stamp_ms else "-"
    cells = [stamp, text(start.get("terminal")), text(start.get("conditions")), num(successes), num(failures),
             num(p95), num(max_ms), num(receive, 1), num(compose, 1), verdict(p95, failures)]
    return "| " + " | ".join(cells) + " |"


def main(argv=None):
    parser = argparse.ArgumentParser(description="从导出的诊断JSONL生成P95出数行")
    parser.add_argument("jsonl", help="APP导出的 flight-diagnostics-*.jsonl")
    parser.add_argument("--row-only", action="store_true", help="只输出可直接粘贴的表格行")
    args = parser.parse_args(argv)
    start, last_sample, end = load(args.jsonl)
    print(row(start, last_sample, end))
    if not args.row_only:
        if end is None:
            print("注意：文件没有end记录，数值取自最后一次10秒采样，按未正常结束处理。", file=sys.stderr)
        elif end.get("ack_attempts_total") is None:
            print("注意：end记录缺少P95汇总（旧版APP导出），数值取自最后一次采样。", file=sys.stderr)
        elif end.get("ack_failures_total") is None:
            print("注意：end记录缺少失败计数，表中失败数按“-”显示，不能当作0失败。", file=sys.stderr)
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError) as error:
        print(f"失败：{error}", file=sys.stderr)
        sys.exit(1)
