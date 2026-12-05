"""Protocol tests: prevent incomplete runs or missing profiler data from passing the gate."""
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from benchmark_worldgen import SEEDS, benchmark_command, build_summary, evaluate, parse_arguments, time_metrics


def suite():
    return [dict(implementation=kind, seed=seed, run=run, measured_chunks=1089,
                 warmup_chunks=1089, warmup_failed_chunks=0, failed_chunks=0,
                 chunks_per_second=100 if kind == "vanilla" else 90,
                 profiler={"stages": [{"name": "noise", "p95_ms": 19, "total_ms": 200}], "features": []})
            for kind in ("vanilla", "agartha") for seed in SEEDS for run in range(1, 4)]


class BenchmarkProtocolTests(unittest.TestCase):
    def test_short_default_and_explicit_full_replay(self):
        args = parse_arguments([])
        self.assertTrue(args.diagnostic)
        self.assertFalse(args.full)
        self.assertFalse(args.historical)
        args = parse_arguments(["--full", "--historical"])
        self.assertTrue(args.full)
        self.assertFalse(args.diagnostic)
        self.assertTrue(args.historical)

    def test_incomplete_historical_replay_is_not_aggregated(self):
        rows = suite()
        rows.append(dict(rows[0], implementation="historical"))
        with patch("benchmark_worldgen.summarize", side_effect=lambda rs: {"runs": len(rs)}):
            summary = build_summary(rows, {"smoke": False, "diagnostic": False}, True)
        self.assertTrue(summary["performance_gate"]["passed"])
        self.assertNotIn("historical", summary["summary"])
        self.assertEqual(summary["incomplete_builds"]["historical"]["completed_runs"], 1)

    def test_macos_time_uses_the_same_report_units(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "time.txt"
            path.write_text("real 1.50\nuser 1.25\nsys 0.25\n2097152 maximum resident set size\n")
            self.assertEqual(time_metrics(path), {"elapsed": "1.50", "user_seconds": 1.25,
                                                  "system_seconds": 0.25, "max_rss_kb": 2048})

    def test_jvm_overrides_follow_moddev_argfile(self):
        command = benchmark_command(["java", "@vmargs.txt", "-cp", "classes", "Main"], "result.json", 0)
        self.assertGreater(command.index("-Dagartha.benchmark.radius=0"), command.index("@vmargs.txt"))
        self.assertLess(command.index("-Dagartha.benchmark.radius=0"), command.index("-cp"))

    def test_complete_run_passes(self):
        self.assertTrue(evaluate(suite(), True)["passed"])

    def test_preflight_is_separate_from_acceptance(self):
        rows = [r for r in suite() if r["seed"] == SEEDS[0] and r["run"] == 1]
        result = evaluate(rows, False)
        self.assertTrue(result["sample_passed"])
        self.assertFalse(result["eligible"])
        self.assertFalse(result["passed"])
        rows[-1]["chunks_per_second"] = 74
        self.assertFalse(evaluate(rows, False)["sample_passed"])

    def test_optional_recording_precedes_main_class(self):
        command = benchmark_command(["java", "-jar", "server.jar"], "result.json", 16, "sample.jfr")
        self.assertLess(command.index("-Dagartha.benchmark.jfr=sample.jfr"), command.index("-jar"))

    def test_incomplete_or_smoke_never_passes(self):
        self.assertFalse(evaluate(suite()[:-1], True)["passed"])
        self.assertFalse(evaluate(suite(), False)["passed"])

    def test_duplicate_run_never_passes(self):
        rows = suite()
        rows.append(dict(rows[-1]))
        self.assertFalse(evaluate(rows, True)["passed"])

    def test_invalid_throughput_never_passes(self):
        for value in (float("nan"), float("inf"), 0, -1):
            rows = suite()
            rows[-1]["chunks_per_second"] = value
            self.assertFalse(evaluate(rows, True)["passed"])
        rows = suite()
        for row in rows:
            row["chunks_per_second"] = 0
        self.assertFalse(evaluate(rows, True)["passed"])

    def test_failure_and_missing_stages_never_pass(self):
        for field in ("failed_chunks", "warmup_failed_chunks"):
            rows = suite()
            rows[-1][field] = 1
            self.assertFalse(evaluate(rows, True)["passed"])
        rows = suite()
        rows[-1]["profiler"] = None
        self.assertFalse(evaluate(rows, True)["passed"])

    def test_slow_stage_reports_top_names(self):
        rows = suite()
        rows[-1]["profiler"]["stages"][0]["p95_ms"] = 21
        gate = evaluate(rows, True)
        self.assertFalse(gate["passed"])
        self.assertEqual(gate["failing_runs"][0]["top_3_stages_or_features"][0]["name"], "noise")

    def test_slow_throughput_fails(self):
        rows = suite()
        for row in rows:
            if row["implementation"] == "agartha":
                row["chunks_per_second"] = 74
        self.assertFalse(evaluate(rows, True)["passed"])

    def test_unknown_p95_does_not_pass(self):
        rows = suite()
        rows[-1]["profiler"]["stages"][0]["p95_ms"] = -1
        self.assertFalse(evaluate(rows, True)["passed"])

    def test_gnu_time_indentation_and_colons(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "time.txt"
            path.write_text("\tUser time (seconds): 1.25\n\tSystem time (seconds): 0.5\n"
                            "\tElapsed (wall clock) time (h:mm:ss or m:ss): 1:02.30\n"
                            "\tMaximum resident set size (kbytes): 123456\n")
            values = time_metrics(path)
            self.assertEqual(values["elapsed"], "1:02.30")
            self.assertEqual(values["user_seconds"], 1.25)
            self.assertEqual(values["max_rss_kb"], 123456)


if __name__ == "__main__":
    unittest.main()
