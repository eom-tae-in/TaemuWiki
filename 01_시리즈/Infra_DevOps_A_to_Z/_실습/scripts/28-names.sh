# 28장: 같은 Service를 부르는 이름 넷과, 바깥 이름 하나에 DNS를 몇 번 묻나
. "$(dirname "$0")/../common.sh"; use_cluster lab; a=name-a-$$; b=name-b-$$; new_ns $b; new_ns $a; "$LAB/cluster" load python:3.12-alpine
for n in $a $b; do k -n $n create service clusterip ride-api --tcp=80:8080 > /dev/null; done
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null
#region resolv
k exec client -- cat /etc/resolv.conf
#endregion resolv
cat > "$TMP/dig.py" <<'P'
import socket, struct, sys
a, b = sys.argv[1:]; conf = open('/etc/resolv.conf').read().split('\n')
ns = next(l.split()[1] for l in conf if l.startswith('nameserver')); find = next(l.split()[1:] for l in conf if l.startswith('search'))
def one(name):                                                   # A 레코드 하나를 직접 물어요
    q = struct.pack('>HHHHHH', 7, 0x100, 1, 0, 0, 0) + b''.join(bytes([len(p)]) + p.encode() for p in name.rstrip('.').split('.')) + b'\0' + struct.pack('>HH', 1, 1)
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.settimeout(5); s.sendto(q, (ns, 53)); r = s.recv(4096); return struct.unpack('>H', r[6:8])[0] > 0
#region tries
def tries(name):                                # 풀이기가 물어보는 순서 그대로
    if name.endswith('.'): return [name]        # 점으로 끝나면 딱 그 이름만
    long = [f'{name}.{s}' for s in find]
    return [name] + long if name.count('.') >= 5 else long + [name]
#endregion tries
print('부른 이름', '물은 횟수', '찾은 이름', sep='\t')
for n in ('ride-api', f'ride-api.{b}', f'ride-api.{b}.svc.cluster.local', f'ride-api.{b}.svc.cluster.local.'):
    asked = 0; hit = '못 찾음'
    for t in tries(n):
        asked += 1
        if one(t): hit = t; break
    short = lambda x: x.replace(a, '내방').replace(b, '옆방')
    print(short(n), asked, short(hit), sep='\t')
for n in ('api.example.com', 'api.example.com.'): print(n, len(tries(n)), '(바깥 이름은 맨 마지막에)' if len(tries(n)) > 1 else '(바로)', sep='\t')
P
k cp "$TMP/dig.py" client:/dig.py > /dev/null; say; k exec client -- python /dig.py $a $b | table
