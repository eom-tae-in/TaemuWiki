import base64
import contextlib
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
import uuid

home = Path(os.environ["KAFKA_HOME"]).resolve()
binary = home / "bin"
probe = Path(__file__).resolve().with_name("ReplicaProbe.java")

def new_id():
    while True:                       # -로 시작하면 명령줄 도구가 옵션으로 읽어요
        value = base64.urlsafe_b64encode(uuid.uuid4().bytes).decode().rstrip("=")
        if not value.startswith("-"):
            return value

def choose_ports():
    with contextlib.ExitStack() as stack:
        sockets = [stack.enter_context(socket.socket()) for _ in range(6)]
        for s in sockets:
            s.bind(("127.0.0.1", 0))
        return ["127.0.0.1:" + str(s.getsockname()[1]) for s in sockets]

def stop(p):
    if p.poll() is not None:
        return
    p.terminate()
    try:
        p.wait(timeout=25)
    except subprocess.TimeoutExpired:
        p.kill()
        p.wait(timeout=10)

with tempfile.TemporaryDirectory(prefix="lab06-g-") as tmp:
    root = Path(tmp)
    endpoints = choose_ports()
    bs = ",".join(endpoints[:3])
    ctrl = ",".join(endpoints[3:])
    cid = new_id()
    initial = ",".join(f"{i+1}@{endpoints[3+i]}:{new_id()}" for i in range(3))
    nodes = [root / f"node{i+1}" for i in range(3)]
    children = []
    env = dict(os.environ, KAFKA_HEAP_OPTS="-Xms96m -Xmx384m",
               KAFKA_OPTS=f"-XX:ActiveProcessorCount=3 -Djava.io.tmpdir={root}")

    def launch(d):
        with (d / "server.log").open("ab") as logs:
            p = subprocess.Popen(
                [binary / "kafka-server-start.sh", d / "node.properties"],
                stdout=logs, stderr=subprocess.STDOUT, env=dict(env, LOG_DIR=str(d / "log")))
        children.append(p)
        return p

    def check(stage):
        subprocess.run(["java", "-XX:ActiveProcessorCount=3",
                        "-Dlog4j2.configurationFile=" + str(home / "config/tools-log4j2.yaml"),
                        "-cp", str(home / "libs/*"), str(probe), bs, stage, cid],
                       env=env, check=True, timeout=155)

    try:
        for i, d in enumerate(nodes):
            d.mkdir()
            cfg = d / "node.properties"
            cfg.write_text(f"""process.roles=broker,controller
node.id={i+1}
controller.quorum.bootstrap.servers={ctrl}
listeners=PLAINTEXT://{endpoints[i]},CONTROLLER://{endpoints[i+3]}
advertised.listeners=PLAINTEXT://{endpoints[i]}
controller.listener.names=CONTROLLER
inter.broker.listener.name=PLAINTEXT
listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
log.dirs={d}/data
auto.create.topics.enable=false
offsets.topic.replication.factor=3
offsets.topic.num.partitions=3
transaction.state.log.replication.factor=3
transaction.state.log.min.isr=2
transaction.state.log.num.partitions=3
share.coordinator.state.topic.replication.factor=3
share.coordinator.state.topic.min.isr=2
""", encoding="utf-8")
            subprocess.run([binary / "kafka-storage.sh", "format",
                            "--initial-controllers", initial, "-t", cid, "-c", cfg],
                           check=True, timeout=45, env=dict(env, LOG_DIR=str(d / "log")))
        for d in nodes:
            launch(d)
        for i, address in enumerate(endpoints[:3]):
            until = time.monotonic() + 55
            while True:
                if children[i].poll() is not None or time.monotonic() >= until:
                    raise RuntimeError("broker did not start")
                try:
                    with socket.create_connection(("127.0.0.1", int(address.split(":")[1])), 0.3):
                        break
                except OSError:
                    time.sleep(0.2)
        check("before")
        stop(children[0])
        check("during")
        launch(nodes[0])
        check("after")
    except Exception:
        for d in nodes:
            path = d / "server.log"
            if path.exists():
                print(path.read_text(errors="replace")[-1200:])
        raise
    finally:
        for p in children:
            if p.poll() is None:
                p.terminate()
        for p in children:
            stop(p)
