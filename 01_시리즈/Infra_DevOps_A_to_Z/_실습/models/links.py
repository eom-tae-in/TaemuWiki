"""여러 리소스가 서로 맞물리는지 봐요. 스키마 검사가 못 보는 것만 봐요: links.py rendered.yaml"""
import sys, yaml

#region links
def problems(items):
    pods = [d['spec']['template'] for d in items if d['kind'] == 'Deployment']
    names = {(d['kind'], d['metadata']['name']) for d in items}
    for s in (d for d in items if d['kind'] == 'Service'):
        want, port = s['spec']['selector'].items(), s['spec']['ports'][0]
        mine = [p for p in pods if want <= p['metadata']['labels'].items()]
        if not mine: yield 'Service가 고르는 Pod가 없어요'
        for p in mine:                               # 고른 Pod에 그 이름의 포트가 있나
            ports = [x for c in p['spec']['containers'] for x in c['ports']]
            if port['targetPort'] not in {x.get('name') for x in ports}:
                yield f"targetPort {port['targetPort']}라는 이름이 없어요"
    for p in pods:                                   # 가리키는 ConfigMap이 함께 있나
        for c in p['spec']['containers']:
            for e in c.get('envFrom', []):
                if ('ConfigMap', e['configMapRef']['name']) not in names:
                    yield f"ConfigMap {e['configMapRef']['name']}이 없어요"
#endregion links

if __name__ == '__main__':
    found = list(problems([d for d in yaml.safe_load_all(open(sys.argv[1])) if d])); print('\n'.join(found) or '맞물려요'); sys.exit(bool(found))
