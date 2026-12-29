import os, secrets, socket, subprocess as sp, tempfile, time

guard = """
local old = redis.call('HGET', KEYS[1], 'v')
if old and tonumber(old) > tonumber(ARGV[1]) then return 'OLDER' end
if old and tonumber(old) == tonumber(ARGV[1]) then
  if redis.call('HGET', KEYS[1], 'state') == ARGV[2] then return 'SAME' end
  return 'CONFLICT'
end
redis.call('HSET', KEYS[1], 'v', ARGV[1], 'state', ARGV[2])
redis.call('EXPIRE', KEYS[1], 60)
return 'APPLIED'
"""
with tempfile.TemporaryDirectory(prefix="sd07-") as d:
    with socket.socket() as s:
        s.bind(("127.0.0.1",0))
        port = str(s.getsockname()[1])
    pw = secrets.token_urlsafe(30)
    proc = sp.Popen(["redis-server","--bind","127.0.0.1","--port",port,
                     "--requirepass",pw,"--dir",d,"--save","",
                     "--appendonly","no","--daemonize","no"],
                    stdout=sp.DEVNULL, stderr=sp.DEVNULL)
    def call(*args):
        return sp.check_output(["redis-cli","-h","127.0.0.1","-p",port,"--raw",*args],
                               text=True,timeout=4,env=dict(os.environ,REDISCLI_AUTH=pw)).strip()
    try:
        until = time.monotonic()+5
        while True:
            if proc.poll() is not None or time.monotonic() > until:
                raise RuntimeError("Redis did not start")
            try:
                with socket.create_connection(("127.0.0.1",int(port)),0.3):
                    break
            except OSError:
                time.sleep(0.02)
        assert call("PING") == "PONG"
        assert f"process_id:{proc.pid}" in call("INFO","server").splitlines()
        a,b = "sd07:A:B17","sd07:B:B17"
        def put(key,v,state):
            return call("EVAL",guard,"1",key,str(v),state)
        assert put(a,7,"AVAILABLE") == put(b,7,"AVAILABLE") == "APPLIED"
        assert put(a,8,"HELD") == "APPLIED"
        assert put(a,7,"AVAILABLE") == "OLDER"
        assert put(a,8,"HELD") == "SAME"
        assert put(a,8,"AVAILABLE") == "CONFLICT"
        assert call("HGET",a,"v") == "8" and call("HGET",b,"v") == "7"
        print("old=OLDER equal=SAME mismatch=CONFLICT A=8 B=7")
        assert call("DEL",a) == "1"
        assert put(a,7,"AVAILABLE") == "APPLIED"
        print("after_key_loss=" + call("HGET",a,"v"))
        authoritative = (8,"HELD")
        assert put(a,*authoritative) == "APPLIED"
        assert call("HGET",a,"state") == "HELD"
        print("after_rebuild=" + call("HGET",a,"v"))
    finally:
        if proc.poll() is None:
            proc.terminate()
        proc.wait(timeout=8)
