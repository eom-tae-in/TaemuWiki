import os, secrets, shutil, socket, subprocess, tempfile
from pathlib import Path

base = Path(__file__).resolve().parent
bin_dir = Path(os.environ["PG_BIN"]).resolve()
jar = Path(os.environ["PG_JAR"]).resolve()
assert jar.is_file() and (base / "DesignProbe.java").is_file()

def run(*args, env=None, timeout=60):
    subprocess.run(list(map(str, args)), env=env, check=True, timeout=timeout)

def free_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]

with tempfile.TemporaryDirectory(prefix="design07-") as root:
    root = Path(root)
    primary, restore = root / "primary", root / "restore"
    pw = secrets.token_urlsafe(30)
    pwfile = root / "bootstrap-password"
    pwfile.write_text(pw + "\n")
    pwfile.chmod(0o600)
    run(bin_dir / "initdb", "-D", primary, "-U", "lab07",
        "--auth-local=reject", "--auth-host=scram-sha-256",
        "--pwfile", pwfile, "--no-locale", "--encoding=UTF8")
    pwfile.unlink()
    with (primary / "postgresql.conf").open("a") as f:
        f.write("\nlisten_addresses = '127.0.0.1'\nunix_socket_directories = ''\n")
    def phase(folder, mode):
        port = free_port()
        def ctl(*args):
            run(bin_dir / "pg_ctl", "-D", folder, "-w", "-t", "35", *args)
        ctl("-l", root / (mode + ".log"), "-o", f"-p {port}", "start")
        try:
            run("java", "-cp", jar, base / "DesignProbe.java", mode, port,
                env=dict(os.environ, LAB07_PASSWORD=pw), timeout=90)
        finally:
            ctl("-m", "fast", "stop")
    phase(primary, "initial")
    shutil.copytree(primary, restore)
    phase(primary, "later")
    phase(restore, "restored")
