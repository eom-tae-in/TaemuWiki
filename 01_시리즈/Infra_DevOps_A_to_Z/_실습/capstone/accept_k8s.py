"""accept.py의 시나리오를 쿠버네티스에서. 요청은 Gateway로 들어가고, 장치와 AI에는 API 서버를 지나 물어요."""
import os, re, subprocess
HERE = os.path.dirname(os.path.abspath(__file__)); LAB = os.path.dirname(HERE)
ENV = dict(os.environ, KUBECONFIG=f'{LAB}/.runtime/lab/config', PATH=f'{LAB}/.tools:{os.environ["PATH"]}')

class K8s:
    headers = {'Host': 'api.moduta.example'}; where = 'k8s'
    def __init__(self): self.edge = self.run('door').stdout.strip()
    def run(self, *a, **k): return subprocess.run([f'{HERE}/kcap', *a], capture_output=True, text=True, env=ENV, **k)
    def k(self, *a, **k): return subprocess.run(['kubectl', '-n', 'moduta', *a], capture_output=True, text=True, env=ENV, **k)
    def sql(self, q): return self.run('sql', q).stdout.strip()
    def inside(self, who, path, method='GET'):
        raw = f'/api/v1/namespaces/moduta/services/{who}:8080/proxy{path}'
        return (self.k('create', '--raw', raw, '-f', '/dev/null') if method == 'POST' else self.k('get', '--raw', raw)).stdout.strip()
    def faults(self): pass                                    # 실습 설정(overlays/lab)이 이미 켜 둬요
    def start(self, who): pass                                # 죽은 앱은 쿠버네티스가 다시 켜요
    def restart(self, who): self.k('delete', 'pod', '-l', f'app={who}', '--grace-period=0', '--force')
