"""17장: 만든 네트워크의 상태를 읽어 "여기서 저기까지 가나"를 판정해요. 진짜 AWS의 Reachability Analyzer가 하는 일을 작게 흉내 낸 모델이에요.
16-aws.sh가 남긴 .runtime/aws/state.json을 읽어요. 보는 것은 길(경로표), 공인 주소, 보안 그룹 셋이에요. NACL은 기본값(모두 허용)이라 안 봐요."""
import copy, ipaddress, json, pathlib, subprocess, sys
LAB = pathlib.Path(__file__).resolve().parent.parent; F = LAB / '.runtime/aws/state.json'
if not F.exists(): subprocess.run(['bash', str(LAB / 'scripts/16-aws.sh')], check=True, stdout=subprocess.DEVNULL)
BASE = json.loads(F.read_text())['values']['root_module']['resources']
sys.path.insert(0, str(LAB)); from table import flush

class Net:
    def __init__(self, change=None):
        self.r = copy.deepcopy(BASE)
        if change: change(self)
    def all(self, t): return [x for x in self.r if x['type'] == t]
    def one(self, t, name, key=None): return next(x['values'] for x in self.all(t) if x['name'] == name and (key is None or x.get('index') == key))
    #region route
    def route(self, subnet, dst):                       # 그 서브넷의 경로표에서 가장 좁게 맞는 줄 하나
        a = next((x['values'] for x in self.all('aws_route_table_association') if x['values']['subnet_id'] == subnet['id']), None)
        t = next(x['values'] for x in self.all('aws_route_table') if a and x['values']['id'] == a['route_table_id'])
        rows = [(ipaddress.ip_network('10.20.0.0/16'), 'local')] + [(ipaddress.ip_network(r['cidr_block']), r['gateway_id'] or r['nat_gateway_id']) for r in t['route']]
        hit = [r for r in rows if ipaddress.ip_address(dst) in r[0]]
        return max(hit, key=lambda r: r[0].prefixlen)[1] if hit else None
    #endregion route
    def allows(self, group, port, src_group=None):      # 보안 그룹에는 허용만 있어요. 맞는 줄이 하나라도 있으면 통과
        g = self.one('aws_security_group', group)['id']
        for x in self.all('aws_vpc_security_group_ingress_rule'):
            v = x['values']
            if v['security_group_id'] == g and v['from_port'] <= port <= v['to_port']:
                if v['cidr_ipv4'] == '0.0.0.0/0' or (src_group and v['referenced_security_group_id'] == self.one('aws_security_group', src_group)['id']): return True
        return False
    def out(self, name, zone, public_ip=False):         # 서브넷에서 인터넷으로 나가기
        s = self.one('aws_subnet', name, zone); hop = self.route(s, '203.0.113.10')
        if not hop: return False, '경로표에 바깥으로 가는 줄이 없어요'
        if hop.startswith('igw'): return (True, 'IGW로 바로') if public_ip else (False, 'IGW로 가지만 공인 주소가 없어 답이 못 와요')
        nat = next(x for x in self.all('aws_nat_gateway') if x['values']['id'] == hop); home = next(x['values'] for x in self.all('aws_subnet') if x['values']['id'] == nat['values']['subnet_id'])
        far = '' if home['availability_zone'] == s['availability_zone'] else '. 다른 영역의 NAT라 옮기는 값도 들어요'
        nxt = self.route(home, '203.0.113.10')
        return (True, f'NAT {nat["index"]}, 그다음 IGW' + far) if nxt and nxt.startswith('igw') else (False, 'NAT까지는 가는데 NAT가 나갈 길이 없어요')
    def web(self, name, group, port, public_ip):        # 인터넷에서 들어오기
        s = self.one('aws_subnet', name, 'a'); hop = self.route(s, '203.0.113.10')
        if not public_ip: return False, '공인 주소가 없어요. NAT는 들어오는 문이 아니에요'
        if not (hop and hop.startswith('igw')): return False, '공인 주소가 있어도 IGW로 가는 줄이 없어요'
        return (True, 'IGW, 보안 그룹 통과') if self.allows(group, port) else (False, f'보안 그룹 {group}에 {port}번이 없어요')
    def inside(self, a, b, port): return (True, '경로표의 local, 보안 그룹 통과') if self.allows(b, port, a) else (False, f'보안 그룹 {b}가 {a} 무리를 모르거나 {port}번이 없어요')

def show(title, rows):
    print(f'[{title}]'); flush([['어디서 어디로', '되나', '까닭']] + [[n, '됨' if ok else '막힘', why] for n, (ok, why) in rows]); print()

n = Net()
show('만든 그대로', [('인터넷 → ALB:443', n.web('public', 'alb', 443, True)), ('인터넷 → 앱:8080', n.web('private', 'app', 8080, False)), ('ALB → 앱:8080', n.inside('alb', 'app', 8080)),
     ('앱 → DB:5432', n.inside('app', 'db', 5432)), ('ALB → DB:5432', n.inside('alb', 'db', 5432)), ('앱 → 인터넷', n.out('private', 'a')), ('DB → 인터넷', n.out('data', 'a'))])
def no_igw(n): n.one('aws_route_table', 'public')['route'].clear()
def nat_inside(n): n.one('aws_nat_gateway', 'main', 'a')['subnet_id'] = n.one('aws_subnet', 'private', 'a')['id']
def one_nat(n): n.one('aws_route_table', 'private', 'c')['route'][0]['nat_gateway_id'] = n.one('aws_nat_gateway', 'main', 'a')['id']
def no_rule(n): n.r = [x for x in n.r if x['name'] != 'db_from_app']
show('하나씩 틀려 보면', [('공개 경로표에서 IGW 줄을 뺌: 인터넷 → ALB', Net(no_igw).web('public', 'alb', 443, True)), ('NAT를 사설 서브넷에 놓음: 앱 → 인터넷', Net(nat_inside).out('private', 'a')),
     ('NAT 하나만 씀: c의 앱 → 인터넷', Net(one_nat).out('private', 'c')), ('공개 서브넷, 공인 주소 없음: 인터넷으로', n.out('public', 'a', False)), ('DB 규칙을 지움: 앱 → DB', Net(no_rule).inside('app', 'db', 5432))])
