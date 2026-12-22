"""P95出数行解析测试，使用合成JSONL，不依赖真机记录。"""
import json
import os
import tempfile
import unittest

from p95_report import load, row, verdict


class P95ReportTests(unittest.TestCase):
    def write(self, records):
        handle = tempfile.NamedTemporaryFile("w", suffix=".jsonl", delete=False, encoding="utf-8")
        for record in records:
            handle.write(json.dumps(record, ensure_ascii=False) + "\n")
        handle.close()
        self.addCleanup(os.unlink, handle.name)
        return handle.name

    def test_row_prefers_end_summary_and_last_sample_rates(self):
        path = self.write([
            {"type": "start", "time_utc_ms": 1765200000000, "terminal": "vivo V2520A", "conditions": "LAN 5GHz"},
            {"type": "sample", "receive_hz": 24.8, "compose_commit_hz": 24.6, "ack_successes_total": 600},
            {"type": "end", "ack_attempts_total": 1201, "ack_successes_total": 1200, "ack_failures_total": 1,
             "ack_p95_upper_ms": 45.0, "ack_max_ms": 88.0},
        ])
        start, last_sample, end = load(path)
        line = row(start, last_sample, end)
        self.assertIn("vivo V2520A", line)
        self.assertIn("| 1200 | 1 | 45 | 88 | 24.8 | 24.6 |", line)
        self.assertIn("P95达标但有失败", line)

    def test_missing_end_falls_back_to_last_sample(self):
        path = self.write([
            {"type": "start", "time_utc_ms": 1765200000000, "terminal": "vivo V2520A"},
            {"type": "sample", "ack_successes_total": 300, "ack_failures_total": 0,
             "ack_p95_upper_ms": 60.0, "ack_max_ms": 90.0, "receive_hz": 25.0, "compose_commit_hz": 25.0},
        ])
        start, last_sample, end = load(path)
        self.assertIsNone(end)
        self.assertIn("| 300 | 0 | 60 | 90 |", row(start, last_sample, end))

    def test_verdict_never_treats_missing_sample_as_pass(self):
        self.assertEqual("达标", verdict(60.0, 0))
        self.assertEqual("P95超标", verdict(101.0, 0))
        self.assertEqual("无有效样本", verdict(None, 0))

    def test_no_success_does_not_report_zero_max(self):
        line = row({"time_utc_ms": 1765200000000, "terminal": "vivo"}, None,
                   {"ack_attempts_total": 3, "ack_successes_total": 0, "ack_failures_total": 3, "ack_max_ms": 0.0})
        self.assertIn("| 0 | 3 | - | - |", line)
        self.assertIn("无有效样本", line)

    def test_missing_failures_is_unknown_not_zero(self):
        # 旧版或裁剪过的导出缺失败计数：不能静默按0算，否则“有失败”会被判成“达标”。
        line = row({"time_utc_ms": 1765200000000, "terminal": "vivo"}, None,
                   {"ack_attempts_total": 1200, "ack_successes_total": 1200, "ack_p95_upper_ms": 45.0,
                    "ack_max_ms": 88.0})
        self.assertIn("| 1200 | - | 45 | 88 |", line)
        self.assertIn("P95达标但失败数缺失", line)
        self.assertEqual("P95达标但失败数缺失", verdict(45.0, None))

    def test_missing_timestamp_does_not_print_1970(self):
        # 缺时间戳时不能落成1970，否则表里会出现看起来像真实记录的假日期。
        line = row({"terminal": "vivo"}, None, {"ack_attempts_total": 1, "ack_successes_total": 1,
                                                "ack_failures_total": 0, "ack_p95_upper_ms": 20.0})
        self.assertTrue(line.startswith("| - | vivo"), line)
        self.assertNotIn("1970", line)

    def test_broken_line_is_rejected_instead_of_silently_skipped(self):
        handle = tempfile.NamedTemporaryFile("w", suffix=".jsonl", delete=False, encoding="utf-8")
        handle.write('{"type":"start","time_utc_ms":1765200000000}\nnot-json\n')
        handle.close()
        self.addCleanup(os.unlink, handle.name)
        with self.assertRaises(ValueError):
            load(handle.name)


if __name__ == "__main__":
    unittest.main()
