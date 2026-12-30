"""공개 층에 배스천을 하나 더 놓고, 배스천과 app, db, redis에 진짜 sshd를 띄워요.  jump.py"""
import os, subprocess

os.umask(0o022)      # sshd는 남이 고칠 수 있는 폴더의 열쇠를 믿지 않아요


def sh(line): subprocess.run(line, shell=True, check=True)


def on(host, line): sh(f"ip netns exec {host} unshare --uts sh -c 'hostname {host}; {line}'")


# 배스천의 선: 공개 층의 다리에 꽂아요
sh("ip netns add bastion; ip -n bastion link set lo up; mkdir -p /etc/netns/bastion; cp /etc/netns/web/hosts /etc/netns/bastion/hosts")
sh("ip link add eth0 netns bastion type veth peer name to-bastion netns fw; ip -n fw link set to-bastion master public up")
sh("ip -n bastion link set eth0 up; ip -n bastion addr add 10.0.0.60/24 dev eth0; ip -n bastion route add default via 10.0.0.1")
sh("ip -n fw addr add 198.51.100.24/32 dev wan; ip netns exec fw nft insert rule ip nat pre iifname wan ip daddr 198.51.100.24 dnat to 10.0.0.60")
for h in ("office", "stranger"): open(f"/etc/netns/{h}/hosts", "a").write("198.51.100.24 bastion\n")

# mina의 열쇠는 사무실 노트북(office)에만 있어요. 서버에는 공개키만 둬요
sh("useradd -m -s /bin/bash -p '*' mina; mkdir -p /office /srv/keys; install -d -m 755 /run/sshd; ssh-keygen -q -t ed25519 -N '' -C mina -f /office/mina; cp /office/mina.pub /srv/keys/mina")
for h, extra in (("bastion", open("/ex/28-02/bastion.conf").read()), ("app", ""), ("db", ""), ("redis", "")):
    sh(f"ssh-keygen -q -t ed25519 -N '' -C {h} -f /srv/{h}.key")
    open(f"/srv/{h}.conf", "w").write(f"Port 22\nAddressFamily inet\nHostKey /srv/{h}.key\nPidFile none\nAuthorizedKeysFile /srv/keys/%u\nPasswordAuthentication no\nKbdInteractiveAuthentication no\nPermitRootLogin no\nLogLevel VERBOSE\n{extra}")
    if h != "bastion": subprocess.run(["pkill", "-f", f"serve.py {h} "])
    ports = {"app": "8080 9090", "db": "3306", "redis": "6379"}.get(h)
    if ports: subprocess.Popen(["ip", "netns", "exec", h, "python3", "/ex/28-01/serve.py", h, *ports.split()])
    on(h, f"exec /usr/sbin/sshd -f /srv/{h}.conf -E /srv/{h}.log")
with open("/office/config", "w") as f:
    f.write("Host *\n  User mina\n  IdentityFile /office/mina\n  UserKnownHostsFile /office/known\n  StrictHostKeyChecking accept-new\n  ConnectTimeout 2\n  LogLevel ERROR\n")
