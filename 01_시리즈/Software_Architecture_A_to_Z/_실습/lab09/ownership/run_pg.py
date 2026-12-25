from pathlib import Path
from tempfile import TemporaryDirectory
import os
import secrets
import socket
import subprocess
import sys

if sys.argv[1:] not in ([], ["--suite"]):
    raise SystemExit("usage: python3 ownership/run_pg.py [--suite]")

source = Path(__file__).resolve().with_name("RoleProbe.java")
pg = Path(os.environ["PG_BIN"]).resolve()
jar = Path(os.environ["PG_JAR"]).resolve()
if not (source.is_file() and jar.is_file() and (pg / "initdb").is_file()
        and (pg / "pg_ctl").is_file()):
    raise SystemExit("check PG_BIN, PG_JAR and RoleProbe.java")
if hasattr(os, "geteuid") and os.geteuid() == 0:
    raise SystemExit("run as an unprivileged local user")
base_env = {k: v for k, v in os.environ.items() if not k.startswith("PG")}


def run(*cmd, env=base_env, timeout=90):
    subprocess.run([str(arg) for arg in cmd], env=env, check=True, timeout=timeout)


with TemporaryDirectory(prefix="arch09-") as root:
    root = Path(root)
    data, pwfile = root / "db", root / "init.pw"
    password = secrets.token_urlsafe(32)
    pwfile.write_text(password + "\n", encoding="utf-8")
    pwfile.chmod(0o600)
    run(pg/"initdb", "-D", data, "-U", "lab09", "--no-locale", "--encoding=UTF8",
        "--auth-local=reject", "--auth-host=scram-sha-256", "--pwfile", pwfile)
    pwfile.unlink()
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    with (data/"postgresql.conf").open("a", encoding="utf-8") as f:
        f.write("\nlisten_addresses='127.0.0.1'\nunix_socket_directories=''\n")
        f.write(f"port={port}\n")
    ctl = [pg/"pg_ctl", "-D", data, "-w", "-t", 45]
    try:
        run(*ctl, "-l", root/"lab.log", "start")
        suite_env = dict(base_env, LAB09_RENT=secrets.token_hex(24),
                         LAB09_POINTS=secrets.token_hex(24), LAB09_DRIVER=str(jar))
        run("java", "-cp", jar, source, port, *sys.argv[1:],
            env=dict(suite_env, LAB09_PW=password))
        if sys.argv[1:]:
            from pg_suite import verify
            verify(root / "work", port, suite_env)
    finally:
        if (data/"postmaster.pid").exists():
            run(*ctl, "-m", "fast", "stop")
