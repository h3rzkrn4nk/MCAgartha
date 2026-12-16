#!/usr/bin/env python3
"""Quick paired vanilla/Agartha benchmark; use --full for acceptance, --historical for replay."""
import argparse
import fcntl
import signal
import hashlib
import io
import json
import math
import os
from pathlib import Path
import platform
import shutil
import statistics
import subprocess
import tarfile
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
BASELINE = "338ece330bbdbbd9202bbff1e98668afcce0af1a"
SEEDS = [12345, 24680, 37015]
FLAGS = ["-Xms4G", "-Xmx4G", "-XX:ActiveProcessorCount=4", "-Djava.awt.headless=true",
         "-Dfile.encoding=UTF-8", "-Duser.country=US", "-Duser.language=en", "-Duser.variant",
         "--enable-native-access=ALL-UNNAMED",
         "--add-opens=java.base/java.lang.invoke=ALL-UNNAMED",
         "--add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming"]
EXPORT_TASK = """
tasks.register('prepareWorldgenBenchmark') {
    def serverTask = tasks.named('runServer')
    dependsOn provider { serverTask.get().taskDependencies.getDependencies(serverTask.get()) }
    doLast {
        def run = serverTask.get()
        def command = [run.javaLauncher.get().executablePath.asFile.absolutePath]
        command.addAll(run.allJvmArgs)
        command.addAll(['-cp', (run.classpath + run.classpathProvider).asPath, run.mainClass.get()])
        command.addAll(run.args)
        file('build/worldgen-benchmark-command.json').text = groovy.json.JsonOutput.toJson(command)
    }
}
"""


def digest(path, algorithm="sha256"):
    with open(path, "rb") as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def get_json(url):
    with urllib.request.urlopen(url, timeout=60) as response:
        return json.load(response)


MINECRAFT_VERSION = "1.21.1"
NEOFORGE_VERSION = "21.1.268"
JAVA_MAJOR = "21"


def vanilla_jar(out):
    """The official server and its Mojang mappings: the 1.21.1 server is obfuscated, and the
    agent maps the workload's Mojang names through server.txt."""
    manifest = get_json("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
    entry = next(v for v in manifest["versions"] if v["id"] == MINECRAFT_VERSION)
    version = get_json(entry["url"])
    download = version["downloads"]["server"]
    supplied = os.environ.get("VANILLA_SERVER_JAR")
    jar = Path(supplied).resolve() if supplied else out / f"minecraft_server.{MINECRAFT_VERSION}.jar"
    if not supplied:
        with urllib.request.urlopen(download["url"], timeout=120) as response, jar.open("wb") as stream:
            shutil.copyfileobj(response, stream)
    if digest(jar, "sha1") != download["sha1"]:
        raise ValueError(f"Vanilla server does not match Mojang's pinned {MINECRAFT_VERSION} SHA-1")
    mappings_download = version["downloads"]["server_mappings"]
    mappings = out / f"server-mappings.{MINECRAFT_VERSION}.txt"
    with urllib.request.urlopen(mappings_download["url"], timeout=120) as response, mappings.open("wb") as stream:
        shutil.copyfileobj(response, stream)
    if digest(mappings, "sha1") != mappings_download["sha1"]:
        raise ValueError(f"Server mappings do not match Mojang's pinned {MINECRAFT_VERSION} SHA-1")
    (out / "vanilla-version.json").write_text(json.dumps(version, indent=2))
    return jar, mappings, {"minecraft_version": MINECRAFT_VERSION, "neoforge_version": NEOFORGE_VERSION,
                           "jar": str(jar), "sha256": digest(jar), "official_sha1": download["sha1"],
                           "url": download["url"], "mappings_sha1": mappings_download["sha1"]}


def build(root, tasks, log, env):
    with log.open("w") as stream:
        subprocess.run([str(root / "gradlew"), *tasks, "--console=plain"], cwd=root,
                       env=env, stdout=stream, stderr=subprocess.STDOUT, check=True)


def time_metrics(path):
    result = {}
    labels = {"User time (seconds)": "user_seconds", "System time (seconds)": "system_seconds",
              "Maximum resident set size (kbytes)": "max_rss_kb"}
    for line in path.read_text().splitlines():
        line = line.strip()
        if line.startswith("Elapsed (wall clock) time"):
            result["elapsed"] = line.split("): ", 1)[1]
        # BSD time on macOS reports RSS in bytes; keep the report's kB unit.
        fields = line.split()
        if len(fields) == 2 and fields[0] in ("real", "user", "sys"):
            key = {"real": "elapsed", "user": "user_seconds", "sys": "system_seconds"}[fields[0]]
            result[key] = fields[1] if key == "elapsed" else float(fields[1])
        if line.endswith("maximum resident set size") and fields[0].isdigit():
            result["max_rss_kb"] = int(fields[0]) // 1024
        for label, key in labels.items():
            if line.startswith(label + ":"):
                result[key] = float(line.split(":", 1)[1])
    if len(result) != 4:
        raise ValueError(f"Incomplete /usr/bin/time output: {path}")
    return result


def summarize(rows):
    metrics = ["chunks_per_second", "measured_wall_ms", "average_chunk_ms", "p95_chunk_ms",
               "startup_wall_ms", "warmup_wall_ms", "heap_peak_bytes", "heap_retained_delta_bytes"]
    result = {"runs": len(rows)}
    for metric in metrics:
        values = [r[metric] for r in rows]
        result[metric] = {"median": statistics.median(values), "minimum": min(values),
                          "maximum": max(values), "standard_deviation": statistics.pstdev(values)}
    return result


def build_summary(rows, environment, canonical, preflight=None):
    result = {"schema": "agartha-worldgen-benchmark-summary-v2", "environment": environment,
              "runs": rows, "summary": {}, "per_seed": {}, "preflight": preflight,
              "incomplete_builds": {}, "performance_gate": evaluate(rows, canonical,
                                                                     environment.get("repetitions", 3))}
    expected = 1 if environment.get("smoke") or environment.get("diagnostic") else \
        len(SEEDS) * environment.get("repetitions", 3)
    for kind in ("vanilla", "historical", "agartha"):
        group = [r for r in rows if r["implementation"] == kind]
        if not group:
            continue
        if len(group) < expected:
            result["incomplete_builds"][kind] = {"completed_runs": len(group), "expected_runs": expected}
            if kind == "historical":
                continue  # Preserve raw rows, but never aggregate an incomplete historical replay.
        result["summary"][kind] = summarize(group)
        result["per_seed"][kind] = {str(seed): summarize([r for r in group if r["seed"] == seed])
                                    for seed in sorted({r["seed"] for r in group})}
    return result


MINIMUM_THROUGHPUT_RATIO = 0.85


def evaluate(rows, canonical, repetitions=3):
    vanilla = [r for r in rows if r["implementation"] == "vanilla"]
    agartha = [r for r in rows if r["implementation"] == "agartha"]
    expected = {(seed, run) for seed in SEEDS for run in range(1, repetitions + 1)}
    complete = all(len(group) == len(expected) and
                   {(r["seed"], r["run"]) for r in group} == expected
                   for group in (vanilla, agartha))
    valid = all(r["measured_chunks"] == 1089 and r["warmup_chunks"] == 1089
                and r["failed_chunks"] == 0 and r["warmup_failed_chunks"] == 0
                and math.isfinite(r["chunks_per_second"]) and r["chunks_per_second"] > 0
                for r in rows)
    stage_rows = [s for r in agartha for s in (r.get("profiler") or {}).get("stages", [])]
    stages_valid = bool(agartha) and all((r.get("profiler") or {}).get("stages") for r in agartha)
    stages_valid = stages_valid and all(math.isfinite(s["p95_ms"]) and s["p95_ms"] >= 0
                                            for s in stage_rows)
    ratio = (statistics.median(r["chunks_per_second"] for r in agartha) /
             statistics.median(r["chunks_per_second"] for r in vanilla)) if vanilla and agartha and all(
                 math.isfinite(r["chunks_per_second"]) and r["chunks_per_second"] > 0
                 for r in vanilla + agartha) else None
    failed_seeds = []
    for row in agartha:
        peers = [r["chunks_per_second"] for r in vanilla if r["seed"] == row["seed"]]
        stages = (row.get("profiler") or {}).get("stages", [])
        features = (row.get("profiler") or {}).get("features", [])
        if (row["failed_chunks"] or row["warmup_failed_chunks"] or
                (peers and row["chunks_per_second"] < MINIMUM_THROUGHPUT_RATIO * statistics.median(peers)) or
                any(s["p95_ms"] > 20 for s in stages)):
            failed_seeds.append({"seed": row["seed"], "run": row["run"],
                                 "top_3_stages_or_features": sorted(stages + features,
                                     key=lambda s: s["total_ms"], reverse=True)[:3]})
    eligible = canonical and complete and valid and stages_valid
    sample_passed = bool(valid and stages_valid and ratio is not None and ratio >= MINIMUM_THROUGHPUT_RATIO
                        and all(0 <= s["p95_ms"] <= 20 for s in stage_rows))
    return {"eligible": bool(eligible), "passed": bool(eligible and sample_passed),
            "sample_passed": sample_passed,
            "agartha_to_vanilla_median_throughput": ratio, "minimum_ratio": MINIMUM_THROUGHPUT_RATIO,
            "maximum_stage_p95_ms": 20, "failing_runs": failed_seeds}


def benchmark_command(command, report, radius, recording=None):
    # ModDev puts JVM properties in an @argfile. Place overrides AFTER that file,
    # immediately before the classpath or jar entry, so smoke radius/output win.
    split = next(i for i, arg in enumerate(command) if arg in ("-cp", "-classpath", "--class-path", "-jar"))
    profiling_flags = ([f"-Dagartha.benchmark.jfr={recording}", "-XX:FlightRecorderOptions:stackdepth=512"]
                       if recording else [])
    command = [*command[:split], *FLAGS, *profiling_flags, f"-Dagartha.benchmark.radius={radius}",
               f"-Dagartha.benchmark.out={report}", "-Dagartha.benchmark.discard=true", *command[split:]]
    return command


def run_server(kind, seed, repeat, out, command, env, radius, timeout, profile=False):
    base = out / f"{kind}_{seed}_{repeat}"
    base.mkdir()  # Never reuse a world, even after an interrupted run.
    (base / "eula.txt").write_text("eula=true\n")
    (base / "server.properties").write_text(
        f"level-seed={seed}\nlevel-name=world\nlevel-type=minecraft:normal\n"
        "online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\n"
        "view-distance=2\nsimulation-distance=2\nspawn-protection=0\nmax-tick-time=-1\n")
    report = base / "result.json"
    # The command is prepared exactly as runServer, then measured without Gradle.
    command = benchmark_command(command, report, radius, base / "generation.jfr" if profile else None)
    (base / "command.json").write_text(json.dumps(command, indent=2))
    print(f"{kind}: seed={seed}, repetition={repeat}, radius={radius}", flush=True)
    with (base / "server.log").open("w") as stream:
        time_flags = ["-lp"] if platform.system() == "Darwin" else ["-v"]
        process = subprocess.Popen(["/usr/bin/time", *time_flags, "-o", str(base / "time.txt"), *command],
                                   cwd=base, env=env, stdin=subprocess.DEVNULL, stdout=stream,
                                   stderr=subprocess.STDOUT, start_new_session=True)
        try:
            code = process.wait(timeout=timeout)
            if code:
                raise subprocess.CalledProcessError(code, command)
        except (subprocess.TimeoutExpired, KeyboardInterrupt):
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=30)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait()
            raise
    row = json.loads(report.read_text())  # Missing report invalidates run, even on a clean server exit.
    if row["actual_seed"] != seed:
        raise ValueError(f"Server seed mismatch: {report}")
    row.update(implementation=kind, seed=seed, run=repeat, log=str(base / "server.log"),
               time=str(base / "time.txt"), time_metrics=time_metrics(base / "time.txt"))
    row["chunks_per_second"] = row["measured_chunks"] * 1000 / row["measured_wall_ms"]
    report.write_text(json.dumps(row, indent=2))
    # Keep failed rows for the gate and top-three diagnostics. They can never
    # establish acceptance, but dropping them would hide the reason for stopping.
    return row


def historical_source(out, agent):
    dest = out / "historical-source"
    dest.mkdir()
    archive = subprocess.check_output(["git", "archive", BASELINE], cwd=ROOT)
    with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
        tar.extractall(dest, filter="data")
    with (dest / "build.gradle").open("a") as stream:
        stream.write(EXPORT_TASK)
        stream.write("\nneoForge.runs.server { jvmArguments.addAll " +
                     "'-Xms4G', '-Xmx4G', '-XX:ActiveProcessorCount=4', " +
                     "'" + f"-javaagent:{agent}" + "', " +
                     "'-Dagartha.benchmark.dimension=agartha', '-Dagartha.benchmark=true' }\n")
    return dest


def write_record(out, summary):
    environment = summary["environment"]
    lines = ["### Benchmark evidence " + out.name, "",
             "Performance gate: " + json.dumps(summary["performance_gate"]), "",
             f"Commit: `{environment['commit']}`; historical replay: `{BASELINE}`.",
             "Working tree status and exact source SHA-256 inventory: [environment.json](../../" +
             str(out.relative_to(ROOT)) + "/environment.json). Current work is an uncommitted development candidate.",
             f"Official Minecraft {MINECRAFT_VERSION} server SHA-256: `" + environment["versions"]["sha256"] + "`.",
             f"NeoForge {NEOFORGE_VERSION}; Java: `" + environment["java_version"].splitlines()[0] + "`.",
             "JVM flags: `" + " ".join(FLAGS) + "`; CPU affinity: `" + str(environment["affinity"]) + "`.",
             "CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.",
             "Warmup center (4096,4096); measured center (8192,4096); " +
                 environment["measurement"]["shape"] + ", sequential FULL completion.",
             "Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.",
             "Raw [summary.json](../../" + str(out.relative_to(ROOT)) + "/summary.json) and per-run server.log/time.txt/result.json remain gitignored.",
             "", "| Build | Metric | Median | Minimum | Maximum | Population stddev |",
             "| --- | --- | ---: | ---: | ---: | ---: |"]
    if summary.get("incomplete_builds"):
        lines[2:2] = ["Incomplete run sets: `" + json.dumps(summary["incomplete_builds"]) +
                      "`. Historical aggregates are excluded when incomplete.", ""]
    for kind, metrics in summary["summary"].items():
        for name, stats in metrics.items():
            if name != "runs":
                lines.append("| " + " | ".join([kind, name, *[f"{v:.4f}" for v in stats.values()]]) + " |")
    lines += ["", "| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |",
              "| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |"]
    for row in summary["runs"]:
        cpu = row["time_metrics"]
        lines.append(f"| {row['implementation']} | {row['seed']} | {row['run']} | {row['measured_chunks']} | "
                     f"{row['failed_chunks']} | {row['chunks_per_second']:.3f} | {row['average_chunk_ms']:.3f} | "
                     f"{row['p95_chunk_ms']:.3f} | {cpu['user_seconds']}/{cpu['system_seconds']} | {cpu['elapsed']} |")
    block = "\n".join(lines) + "\n"
    (out / "record.md").write_text(block)
    if not environment["smoke"] and not environment.get("diagnostic"):
        with (ROOT / "docs/testing/agartha-validation-test-record.md").open("a") as record:
            record.write("\n" + block)


def parse_arguments(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--smoke", action="store_true", help="one chunk/seed/repetition; never a performance result")
    mode.add_argument("--diagnostic", action="store_true",
                      help="short default: one paired 33x33 run; never full acceptance")
    mode.add_argument("--full", action="store_true", help="opt in to all three seeds (three repetitions each by default)")
    parser.add_argument("--historical", action="store_true", help="also replay 338ece3 (off by default)")
    parser.add_argument("--jfr", action="store_true", help="record measured-phase JFR (requires --diagnostic)")
    parser.add_argument("--skip-historical", action="store_true", help="omit 338ece3 replay; historical comparison unavailable")
    parser.add_argument("--complete-on-gate-failure", action="store_true",
                        help="finish all requested measurements after a failed sample gate; the reported gate still fails")
    parser.add_argument("--repetitions", type=int, default=3,
                        help="runs per seed with --full (default 3; more runs reduce variance)")
    parser.add_argument("--timeout", type=int, default=3600, help="maximum seconds per JVM")
    parser.add_argument("--seeds", help="comma-separated seeds for --full (default: " + ",".join(map(str, SEEDS)) + ")")
    args = parser.parse_args(argv)
    args.diagnostic = args.diagnostic or not (args.full or args.smoke)
    if args.historical and args.skip_historical:
        parser.error("--historical and --skip-historical cannot be combined")
    if args.repetitions < 1 or (args.repetitions != 3 and not args.full):
        parser.error("--repetitions requires --full and must be at least 1")
    if args.jfr and not args.diagnostic:
        parser.error("--jfr requires --diagnostic; profiling runs cannot establish acceptance")
    return args


def main():
    args = parse_arguments()
    if args.seeds:
        global SEEDS
        SEEDS = [int(seed) for seed in args.seeds.split(",")]
    stamp = time.strftime("%Y%m%dT%H%M%SZ", time.gmtime()) + f"_{os.getpid()}"
    out = ROOT / "run" / "validation" / f"benchmark_{stamp}"
    out.mkdir(parents=True)
    print(f"Evidence directory: {out}", flush=True)
    lock = (out.parent / ".benchmark.lock").open("w")
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    env = dict(os.environ)
    for name in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS", "AGARTHA_VALIDATE"):
        env.pop(name, None)
    java = shutil.which("java", path=str(Path(env["JAVA_HOME"]) / "bin") if env.get("JAVA_HOME") else None)
    if not java:
        raise RuntimeError(f"Java {JAVA_MAJOR} required; set JAVA_HOME or PATH")
    java_version = subprocess.check_output([java, "-version"], stderr=subprocess.STDOUT, text=True)
    if f'version "{JAVA_MAJOR}' not in java_version:
        raise RuntimeError(f"Java {JAVA_MAJOR} required: {java_version}")
    env["JAVA_HOME"] = str(Path(java).resolve().parent.parent)
    env["PATH"] = str(Path(java).parent) + os.pathsep + env["PATH"]
    env["LC_ALL"] = "C"
    affinity = None
    if hasattr(os, "sched_getaffinity"):
        affinity = sorted(os.sched_getaffinity(0))[:4]
        os.sched_setaffinity(0, affinity)
    elif args.full:
        raise RuntimeError("Full acceptance runs require Linux CPU affinity; use --smoke or --diagnostic on macOS")
    if not Path("/usr/bin/time").is_file():
        raise RuntimeError("/usr/bin/time required")
    jar, mappings, version = vanilla_jar(out)
    environment = {"commit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
                   "historical_commit": BASELINE, "git_status": subprocess.check_output(
                       ["git", "status", "--short"], cwd=ROOT, text=True),
                   "os": platform.platform(),
                   "cpu": Path("/proc/cpuinfo").read_text() if Path("/proc/cpuinfo").exists() else
                       subprocess.check_output(["sysctl", "-n", "machdep.cpu.brand_string"], text=True).strip(),
                   "ram": Path("/proc/meminfo").read_text() if Path("/proc/meminfo").exists() else
                       subprocess.check_output(["sysctl", "-n", "hw.memsize"], text=True).strip(),
                   "affinity": affinity,
                   "disk": subprocess.check_output(["df", "-k", str(out)], text=True),
                   "java_version": java_version, "jvm_flags": FLAGS, "versions": version,
                   "cache_policy": "New process and new world per run; OS page cache retained consistently. "
                       "Measured region checked unloaded; centers 4096 chunks apart; no existing worlds.",
                   "warmup": {"center": [4096, 4096], "shape": "33x33 chunks"},
                   "measurement": {"center": [8192, 4096], "shape": "33x33 chunks", "status": "FULL",
                                   "order": "x then z, sequential completion",
                                   "shutdown": "halt JVM after closing report; disposable worlds are not saved"},
                   "smoke": args.smoke, "diagnostic": args.diagnostic, "jfr": args.jfr,
                   "historical": args.historical, "repetitions": args.repetitions if args.full else 1}
    if args.smoke:
        environment["warmup"]["shape"] = environment["measurement"]["shape"] = "1x1 chunk (smoke only)"
    environment["java_binary_sha256"] = digest(java)
    files = [*ROOT.joinpath("src").rglob("*"), ROOT / "build.gradle", ROOT / "gradle.properties",
             *ROOT.joinpath("tools").glob("*.py"), *ROOT.joinpath("tools").glob("*.sh"),
             *ROOT.joinpath("dev/generators").glob("*.py")]
    environment["source_sha256"] = {str(p.relative_to(ROOT)): digest(p) for p in files if p.is_file()}
    (out / "environment.json").write_text(json.dumps(environment, indent=2))
    # Compile only the dependency-free instrument before vanilla. No Agartha build yet.
    build(ROOT, ["benchmarkAgentJar"], out / "instrument-build.log", env)
    agent = out / "worldgen-benchmark-agent.jar"
    shutil.copyfile(ROOT / "build/libs/worldgen-benchmark-agent.jar", agent)
    shutil.copyfile(ROOT / "build/libs/worldgen-benchmark-bridge.jar", out / "worldgen-benchmark-bridge.jar")
    seeds, repeats, radius = ([12345], 1, 0) if args.smoke else (
        ([12345], 1, 16) if args.diagnostic else (SEEDS, args.repetitions, 16))
    rows = []
    def suite(kind, command, first_only=False):
        # Gradle toolchain discovery can select another installed Java. Pin the
        # measured runtime to the same executable used for the vanilla baseline.
        command = [java, *command[1:]]
        for seed in seeds:
            for repeat in range(1, repeats + 1):
                if any(r["implementation"] == kind and r["seed"] == seed and r["run"] == repeat
                       for r in rows):
                    continue
                rows.append(run_server(kind, seed, repeat, out, command, env, radius, args.timeout, args.jfr))
                if (kind == "agartha" and not args.smoke and not args.complete_on_gate_failure
                        and not evaluate(rows, False)["sample_passed"]):
                    return
                if first_only:
                    return
    vanilla_command = [java, f"-javaagent:{agent}={mappings}", "-jar", str(jar), "--nogui"]
    suite("vanilla", vanilla_command, first_only=True)
    build_env = dict(env, AGARTHA_BENCHMARK="true", AGARTHA_BENCHMARK_DIR=str(out / "prepare-only"))
    build(ROOT, ["build", "prepareWorldgenBenchmark"], out / "agartha-build.log", build_env)
    command = json.loads((ROOT / "build/worldgen-benchmark-command.json").read_text())
    suite("agartha", command, first_only=True)
    preflight = evaluate(rows, False)
    if not args.diagnostic and (args.smoke or preflight["sample_passed"] or args.complete_on_gate_failure):
        suite("vanilla", vanilla_command)
        suite("agartha", command)
    elif not args.smoke and not preflight["sample_passed"]:
        print("Preflight failed: stopping before the full suite. Identify the top costs and optimize first.",
              flush=True)
    # Historical replay is explicit and runs only after acceptable current performance.
    if args.historical and (args.smoke or evaluate(rows, False)["sample_passed"]):
        historical = historical_source(out, agent)
        build(historical, ["prepareWorldgenBenchmark"], out / "historical-build.log", env)
        suite("historical", json.loads((historical / "build/worldgen-benchmark-command.json").read_text()))
    summary = build_summary(rows, environment, not args.smoke and not args.diagnostic, preflight)
    (out / "summary.json").write_text(json.dumps(summary, indent=2))
    write_record(out, summary)
    print(json.dumps(summary["performance_gate"], indent=2), flush=True)
    print(f"Complete: {out / 'summary.json'}", flush=True)
    if not args.smoke and not args.diagnostic and not summary["performance_gate"]["passed"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
