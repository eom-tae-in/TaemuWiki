"""학습 로드맵(IF_학습_로드맵.md)을 만들어요. 목차와 장의 링크는 부의 원고에서 읽고, 나머지는 여기에 적어요.
돌리는 때: 장의 제목이나 색인을 고친 뒤.  python3 _설계문서/도구/road.py  다음에 if_book.py all"""
import re
from pathlib import Path
B = Path(__file__).resolve().parents[2]
SAY = {1: '서버 하나. 무엇이 돌고 있고, 죽으면 무엇이 남나', 2: '주소, 인증서, 앞문. 숫자 셋이 어디서 나오나', 3: '커밋에서 JAR까지. 같은 파일, 다른 설정', 4: '이미지, 네트워크, 볼륨. 어디서 켜도 같게', 5: '빌린 컴퓨터. 들어오는 길과 나가는 길', 6: '클릭 대신 파일. 바뀔 것을 먼저 읽기',
       7: '적은 대로 되어 있나를 끝없이 견주는 것들', 8: '켜진 Pod에 요청이 가게. 준비됐다는 말의 뜻', 9: '크기를 재고, 늘리고, 막히는 곳 찾기', 10: '검사, 이미지의 번호, 비밀번호 없는 올리기', 11: '병합하면 배포. 손으로 고친 것은 되돌아가요', 12: '겹치는 시간, 일부 먼저, 표 바꾸기, 되돌리기',
       13: '지표, 경보, 추적. 이용자가 겪은 것부터', 14: '권한, 비밀, 벽, 되살리기', 15: '사고의 첫 15분, 점검, 청구서, 다시 안 나게', 16: '모두 켜고, 부수고, 남에게 넘기기'}
# 증상 | 처음 볼 증거 | 장 | 실습 | 복구 절차
SYM = '''**배포는 성공했는데 이용자는 503** | 이용자의 주소로 부른 답의 코드, 본문, 버전 | 00 07 42 | B01 H03 | run-release 되돌리고 묻기
**Service에 연결된 Pod가 없어요** | `kubectl get endpointslice`의 주소 수 | 28 | E01 E03 | run-target 이름표 맞추기
Pod는 켜졌는데 요청이 안 와요 | `READY 0/1`과 준비 검사의 답 | 31 27 | E05 | run-ready 준비가 안 돼요
**Pod를 늘렸더니 DB 대기가 늘어요** | Pod 수 × 풀, 기다리는 연결 | 33 44 | D05 F06 | run-pool 연결을 기다려요
**Git에 병합했는데 한참 안 바뀌어요** | Application의 커밋과 도는 digest | 40 42 | H05 | run-drift 저장소와 달라요
손으로 고친 값이 원래대로 돌아가요 | `selfHeal`, 누가 필드의 주인인가 | 43 25 | H05 | run-drift 저장소와 달라요
**앱을 되돌렸는데 포인트가 안 맞아요** | 원장의 줄과 사건의 번호 | 46 47 62 | J02 J03 | run-books 맞대는 법
404, 502, 503, 504 가운데 하나 | 앞문의 기록에서 앱까지 갔나 | 07 29 | B06 | run-50x 502, 503, 504
배포할 때마다 몇 건씩 끊겨요 | 끝내라는 신호 뒤의 요청 | 11 31 44 | A06 E06 | run-50x 502, 503, 504
이미지를 못 받아요 | `kubectl describe pod`의 이벤트 | 37 38 | | run-image 이미지를 못 받아요
Pod가 계속 `Pending`이에요 | 스케줄러의 까닭 한 줄 | 27 34 | F04 | run-node 자리가 없어요
Pod가 되풀이해 죽어요 (`OOMKilled`) | 앞 컨테이너의 끝난 코드와 로그 | 03 27 32 | A06 | run-node 자리가 없어요
로컬에서는 되는데 CI에서 깨져요 | 새로 받은 폴더에서의 빌드 | 09 | A01 |
설정을 바꿨는데 옛값이 나와요 | 그 프로세스가 읽은 값 | 10 30 | A03 A04 |
컨테이너에서 `localhost`의 DB에 못 붙어요 | 부르는 쪽이 어느 네트워크인가 | 14 | C03 |
컨테이너를 다시 만들었더니 자료가 사라졌어요 | 마운트의 종류 | 14 15 19 | C04 C05 |
도메인을 바꿨는데 옛 서버로 가요 | 남은 TTL과 응답한 주소 | 05 | |
`terraform plan`에 지운다고 나와요 | `-/+`와 까닭 줄, 상태의 주소 | 21 22 | D02 D03 |
둘이 함께 적용하다 상태가 잠겼어요 | 잠금의 주인과 시각 | 22 | D06 |
CI는 초록인데 운영에서 깨져요 | 배포할 설정으로 켜 본 적이 있나 | 37 42 61 | G04 | run-release 배포하는 날
옛 커밋이 새 배포를 덮었어요 | 배포 설정의 커밋 차례 | 39 | G06 | run-release 배포하는 날
표를 바꾸는 동안 서비스가 멈췄어요 | 잠금을 기다리는 질의 | 46 | H06 | run-pool 연결을 기다려요
경보가 안 오거나 그래프가 비어요 | `up`과 Watchdog | 49 50 | I04 | run-blind 경보가 안 와요
경보가 너무 자주 와요 | 이용자가 아팠나, 할 일이 있나 | 50 | I02 I03 |
오류율은 낮은데 이용자는 못 써요 | 길마다, 지역마다 나눈 분모 | 49 51 | I01 I05 |
한 서비스가 폭주하자 옆이 느려요 | 노드의 이웃과 할당량 | 35 54 | F05 F06 | run-node 자리가 없어요
백업은 있는데 못 되살려요 | 되살려 본 날짜와 걸린 시간 | 55 | J05 | run-drill 되살리기 연습
되살렸더니 장부가 달라요 | 바깥 기록과 맞댄 줄 수 | 55 62 | J03 J05 | run-restore 되살린 뒤
노드 점검이 끝나지 않아요 | PDB가 허락하는 수 | 57 44 | |
청구액이 갑자기 늘었어요 | 늘어난 항목과 그날의 변경 | 58 | |'''
TECH = '''리눅스, 프로세스, systemd | 02 | 03 | 03
Nginx, 로드 밸런서 | 06 | 18 | 07
DNS, TLS | 04 | 05 | 05
Maven, Gradle, 실행 JAR | 08 | 09 | 09
Docker 이미지와 Dockerfile | 12 | 13 | 03
Compose | 14 | 15 | 15
AWS VPC, 서브넷, NAT | 16 | 17 | 17
ALB, EC2, RDS | 18 | 19 | 18
Terraform | 20 | 21 22 | 22
Pod, Deployment, 컨트롤러 | 24 | 25 26 | 27
Service, Gateway | 28 | 29 | 28 29
ConfigMap, Secret, 볼륨 | 30 | 30 53 | 30
프로브와 종료 | 31 | 31 44 | 31
요청량, HPA | 32 | 33 | 33
노드, EKS, 자동 증설 | 34 | 35 57 | 34
GitHub Actions | 36 | 39 | 36
이미지 창고, digest, 서명 | 37 | 38 | 37
Kustomize, Helm | 41 | 41 | 41
Argo CD | 40 | 43 | 42
롤링, 카나리, 블루그린 | 44 | 45 | 47
DB 이행과 되돌리기 | 46 | 47 | 46
Prometheus, Alertmanager | 49 | 50 | 50
로그, OpenTelemetry, Grafana | 48 | 51 | 48
RBAC, Pod Identity | 52 | 52 | 52
NetworkPolicy, 할당량 | 54 | 54 | 54
백업, 시점 복구 | 55 | 62 | 55'''
nums = lambda s: ', '.join('{{%s}}' % n for n in s.split())
sym = []
for l in SYM.splitlines():
    a, b, c, d, e = [x.strip() for x in (l + ' ').split(' |')]; e = e.split(' ', 1)
    sym.append(f"| {a} | {b} | {nums(c)} | {nums(d) or '장의 실험'} | " + (f'[[IF_운영_안내서#^{e[0]}\\|{e[1]}]]' if e[0] else '장의 **고친 뒤**') + ' |')
tech = [f'| {a} | {nums(b)} | {nums(c)} | {nums(d)} |' for a, b, c, d in ([x.strip() for x in l.split('|')] for l in TECH.splitlines())]
toc = []
for n in range(1, 17):
    f = next(B.glob(f'IF-{n}부_*.md')); s = f.read_text(encoding='utf-8'); title = re.search(r'^# \d+부\. (.+?) \^part', s, re.M)[1]
    toc += [f'### [[{f.stem}|{n}부. {title}]]', '', SAY[n], '', '| 장 | 질문 |', '|---|---|'] + ['| {{%s}} | %s |' % m for m in re.findall(r'^## (\d\d)장\. (.+?) \^if-\d\d$', s, re.M)] + ['']
t = (B / '_설계문서/도구/IF_road.md').read_text(encoding='utf-8')
for k, v in (('SYM', sym), ('TECH', tech), ('TOC', toc)): t = t.replace(f'@@{k}@@', '\n'.join(v).strip())
(B / 'IF_학습_로드맵.md').write_text(t, encoding='utf-8'); print('로드맵', len(t), '증상', len(sym), '장', sum(x.startswith('| {{') for x in toc))
