"""11장: 분석 결과와 자원 한도예요. Docker가 없으면 컨테이너 시험은 건너뛰어요."""
import os
import shutil
import subprocess
import sys
import unittest

from garam.fixtures import DATA_DIR
from garam.sandbox import GOOD_CODE, docker_command, hourly_mean, run_in_docker, run_limited

TEXT = (DATA_DIR / "rides.csv").read_text("utf-8")
WANT = {"mean_minutes": {"08": 25.0, "09": 35.0, "18": 60.0}, "skipped_rows": 1}


def docker_ready():
    if os.environ.get("GARAM_DOCKER") != "1" or not shutil.which("docker"):
        return False
    return subprocess.run(["docker", "image", "inspect", "python:3.14-slim"],
                          capture_output=True).returncode == 0


@unittest.skipUnless(os.name == "posix", "resource 모듈이 필요해요")
class Limited(unittest.TestCase):
    def test_same_result_as_plain_function(self):
        self.assertEqual(hourly_mean(TEXT), WANT)
        self.assertEqual(run_limited(GOOD_CODE, TEXT), {"status": "ok", "result": WANT})

    def test_infinite_loop_is_stopped(self):
        self.assertEqual(run_limited("while True: pass", TEXT, seconds=1)["status"], "timeout")

    @unittest.skipUnless(sys.platform == "linux", "RLIMIT_AS는 Linux에서만 확인했어요")
    def test_memory_limit(self):
        out = run_limited("x = bytearray(2_000_000_000)", TEXT)
        self.assertEqual(out["status"], "failed")

    def test_only_the_promised_file_is_collected(self):
        self.assertEqual(run_limited("print('hi')", TEXT)["status"], "no_result")
        link = "import os; os.symlink('/etc/passwd', 'out/result.json')"
        self.assertEqual(run_limited(link, TEXT)["status"], "no_result")
        self.assertEqual(run_limited("open('out/result.json','w').write('{')", TEXT)["status"],
                         "bad_result")


class Container(unittest.TestCase):
    def test_command_has_every_limit(self):
        cmd = " ".join(docker_command("/tmp/x", "n"))
        for flag in ("--network none", "--read-only", "--memory 128m", "--pids-limit",
                     "--cap-drop ALL", "no-new-privileges", "--user 65534:65534"):
            self.assertIn(flag, cmd)

    @unittest.skipUnless(docker_ready(), "GARAM_DOCKER=1과 Docker 이미지가 필요해요")
    def test_container_blocks_network_and_host(self):
        self.assertEqual(run_in_docker(GOOD_CODE, TEXT)["result"], WANT)
        net = "import socket; socket.create_connection(('192.0.2.1', 80), timeout=2)"
        self.assertEqual(run_in_docker(net, TEXT)["status"], "failed")
        self.assertEqual(run_in_docker("open('/job/x', 'w')", TEXT)["status"], "failed")


if __name__ == "__main__":
    unittest.main()
