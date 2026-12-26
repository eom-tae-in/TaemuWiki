import json, os, re, signal, socket, subprocess as sp, tempfile, time
from pathlib import Path
from urllib.request import build_opener, ProxyHandler
from urllib.error import HTTPError

jar = Path(__file__).resolve().parent / "demo/target/ride-api.jar"
if not jar.is_file():
    raise SystemExit("Run Maven verify first")
http = build_opener(ProxyHandler({}))
route = "/api/bikes/B17"

def get(port, path):
    try:
        with http.open(f"http://127.0.0.1:{port}{path}", timeout=3) as r:
            return r.status, r.read().decode()
    except HTTPError as e:
        with e:
            return e.code, e.read().decode()

def wait(proc, probe, seconds=60):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if proc.poll() is not None:
            raise RuntimeError("child process exited")
        try:
            result = probe()
            if result:
                return result
        except OSError:
            pass
        time.sleep(0.15)
    raise TimeoutError("expected state not reached")

def stop(proc, sig):
    if proc is not None and proc.poll() is None:
        proc.send_signal(sig)
        try:
            proc.wait(timeout=25)
        except sp.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=10)

def config(target):
    return f"""worker_processes 1;
pid lab.pid;
error_log error.log notice;
events {{ worker_connections 128; }}
http {{
    access_log access.log;
    client_body_temp_path body;
    proxy_temp_path proxy;
    fastcgi_temp_path fastcgi;
    uwsgi_temp_path uwsgi;
    scgi_temp_path scgi;
    server {{
        listen 127.0.0.1:{edge};
        location = /api/bikes/B17 {{
            proxy_connect_timeout 1s;
            proxy_read_timeout 3s;
            proxy_set_header Host $host;
            proxy_pass http://127.0.0.1:{target};
        }}
        location / {{ return 404; }}
    }}
}}
"""

def switch(target, expected):
    global proxy
    candidate = tmp / "next.conf"
    candidate.write_text(config(target))
    check = ["nginx", "-e", "stderr", "-p", str(tmp)+"/", "-c"]
    sp.run(check + [str(candidate), "-t"], check=True, capture_output=True)
    candidate.replace(tmp / "lab.conf")
    if proxy is None:
        proxy = sp.Popen(check + [str(tmp / "lab.conf"), "-g", "daemon off;"])
    else:
        proxy.send_signal(signal.SIGHUP)
    wait(proxy, lambda: get(edge, route) == expected, 12)
    print("edge", *expected)

with tempfile.TemporaryDirectory(prefix="infra08-") as folder:
    tmp = Path(folder)
    children, ports = [], []
    proxy = None
    try:
        for release, enabled in [("r1","true"),("r2","false")]:
            log = tmp / (release + ".log")
            with log.open("wb") as out:
                p = sp.Popen(["java","-Xmx256m","-XX:ActiveProcessorCount=2",
                              "-jar",str(jar),"--server.address=127.0.0.1",
                              "--server.port=0"], cwd=tmp, stdout=out, stderr=sp.STDOUT,
                             env=dict(os.environ, RELEASE_ID=release, MAP_ENABLED=enabled))
            children.append(p)
            found = wait(p,lambda: re.search(r"Tomcat started on port (\d+)",log.read_text()))
            port = int(found.group(1))
            ports.append(port)
            wait(p, lambda: get(port,"/readyz")[0] == 200)
            for path in ("/livez","/readyz"):
                code, body = get(port,path)
                assert code == 200 and json.loads(body)["status"] == "UP"
            print(release, "live=200 ready=200")
        with socket.socket() as s:
            s.bind(("127.0.0.1",0))
            edge = s.getsockname()[1]
        good = (200,"r1 A:B17 AVAILABLE v7")
        bad = (503,"r2 MAP_UNAVAILABLE")
        switch(ports[0],good)
        assert get(edge,"/actuator/prometheus")[0] == 404
        switch(ports[1],bad)
        code,metrics = get(ports[1],"/actuator/prometheus")
        assert code == 200 and any(line.startswith("lab_map_requests_total{")
             and 'outcome="failed"' in line and float(line.split()[-1]) >= 1
             for line in metrics.splitlines())
        print("failed counter present, public metrics=404")
        switch(ports[0],good)
        candidate = get(ports[1],route)
        assert candidate == bad and get(edge,route) == good
        print("candidate blocked, serving=r1")
    except Exception:
        for f in tmp.glob("*.log"):
            print(f.name, f.read_text(errors="replace")[-900:])
        raise
    finally:
        stop(proxy,signal.SIGQUIT)
        for p in children:
            stop(p,signal.SIGTERM)
