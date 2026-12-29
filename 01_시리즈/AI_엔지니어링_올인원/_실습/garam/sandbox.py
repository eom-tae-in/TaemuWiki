"""첨부 CSV를 분석하는 두 경로예요: 정해진 함수와 격리 실행."""
import csv
import io
import json
import os
import shutil
import signal
import subprocess
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

MAX_OUTPUT = 20_000  # 결과 파일의 최대 바이트예요


def hourly_mean(text):
    """정해진 분석이라면 이 함수로 충분해요. 격리도 모델도 필요 없어요."""
    groups, skipped = defaultdict(list), 0
    for r in csv.DictReader(io.StringIO(text)):
        try:
            groups[r["start_time"][11:13]].append(int(r["duration_min"]))
        except ValueError:
            skipped += 1
    return {"mean_minutes": {h: round(sum(v) / len(v), 2) for h, v in sorted(groups.items())},
            "skipped_rows": skipped}


# 모델이 썼다고 가정한 분석 코드예요. 입력은 input.csv, 결과는 out/result.json이에요.
GOOD_CODE = '''
import csv, json
from collections import defaultdict
groups, skipped = defaultdict(list), 0
with open("input.csv", encoding="utf-8") as f:
    for r in csv.DictReader(f):
        if r["duration_min"].strip():
            groups[r["start_time"][11:13]].append(int(r["duration_min"]))
        else:
            skipped += 1
result = {"mean_minutes": {h: round(sum(v) / len(v), 2) for h, v in sorted(groups.items())},
          "skipped_rows": skipped}
with open("out/result.json", "w") as f:
    json.dump(result, f)
'''


def _collect(work, status, detail=""):
    """약속한 결과 파일 하나만 꺼내고, 크기와 형식을 확인해요."""
    out = work / "out" / "result.json"
    if status != "ok":
        return {"status": status, "detail": detail[-300:]}
    if out.is_symlink() or not out.is_file():
        return {"status": "no_result"}
    if out.stat().st_size > MAX_OUTPUT:
        return {"status": "result_too_large"}
    try:
        return {"status": "ok", "result": json.loads(out.read_text("utf-8"))}
    except ValueError:
        return {"status": "bad_result"}


def _prepare(code, text):
    work = Path(tempfile.mkdtemp(prefix="garam-"))
    (work / "main.py").write_text(code, "utf-8")
    (work / "input.csv").write_text(text, "utf-8")
    (work / "out").mkdir()
    return work


def run_limited(code, text, seconds=5, memory_mb=256):
    """별도 프로세스에 자원 한도만 걸어요. 보안 경계가 아니에요.

    파일 읽기와 네트워크를 막지 못하므로 믿을 수 없는 코드에는 쓰지 마세요.
    메모리 한도(RLIMIT_AS)는 Linux에서만 확인했어요.
    """
    import resource

    def limits():
        # 두 한도가 같으면 어느 쪽이 먼저 걸릴지 몰라요. 시간 제한이 먼저 걸리게 1초를 더 둬요.
        resource.setrlimit(resource.RLIMIT_CPU, (seconds + 1, seconds + 1))
        resource.setrlimit(resource.RLIMIT_FSIZE, (1_000_000, 1_000_000))
        if sys.platform == "linux":
            size = memory_mb * 1024 * 1024
            resource.setrlimit(resource.RLIMIT_AS, (size, size))

    work = _prepare(code, text)
    try:
        p = subprocess.Popen([sys.executable, "-I", "main.py"], cwd=work, env={},
                             stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                             stderr=subprocess.PIPE, preexec_fn=limits, start_new_session=True)
        try:
            _, err = p.communicate(timeout=seconds)
        except subprocess.TimeoutExpired:
            os.killpg(p.pid, signal.SIGKILL)  # 자식 프로세스까지 함께 끝내요
            p.communicate()
            return _collect(work, "timeout")
        return _collect(work, "ok" if p.returncode == 0 else "failed",
                        err.decode("utf-8", "replace"))
    finally:
        shutil.rmtree(work, ignore_errors=True)


def docker_command(work, name, image="python:3.14-slim", memory_mb=128):
    """컨테이너에 거는 제한이에요. 각 줄이 막는 것은 11장의 표에 있어요."""
    return ["docker", "run", "--rm", "--name", name,
            "--network", "none",
            "--read-only",
            "--tmpfs", "/tmp:size=16m",
            "--memory", f"{memory_mb}m", "--memory-swap", f"{memory_mb}m",
            "--cpus", "0.5",
            "--pids-limit", "32",
            "--cap-drop", "ALL",
            "--security-opt", "no-new-privileges",
            "--user", "65534:65534",
            "-v", f"{work}/main.py:/job/main.py:ro",
            "-v", f"{work}/input.csv:/job/input.csv:ro",
            "-v", f"{work}/out:/job/out:rw",
            "-w", "/job", image, "python", "-I", "main.py"]


def run_in_docker(code, text, seconds=20, **kw):
    """네트워크와 호스트 파일까지 막는 경로예요. Docker가 필요해요."""
    work = _prepare(code, text)
    name = work.name
    try:
        os.chmod(work, 0o755)
        os.chmod(work / "out", 0o777)  # 컨테이너의 nobody 사용자가 결과를 쓸 수 있게 해요
        try:
            p = subprocess.run(docker_command(work, name, **kw), timeout=seconds,
                               stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                               stderr=subprocess.PIPE)
        except subprocess.TimeoutExpired:
            subprocess.run(["docker", "rm", "-f", name], capture_output=True)
            return _collect(work, "timeout")
        return _collect(work, "ok" if p.returncode == 0 else "failed",
                        p.stderr.decode("utf-8", "replace"))
    finally:
        shutil.rmtree(work, ignore_errors=True)
