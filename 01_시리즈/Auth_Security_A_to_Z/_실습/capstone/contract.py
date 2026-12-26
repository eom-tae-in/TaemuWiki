"""계약 문서(openapi/rental-api.yaml)와 진짜 문을 견줘요.
1) 문서에 적힌 문을 토큰 없이 두드려요.
2) 코드에 있는데 문서에 없는 문을 찾아요.
"""
import http.client
import re
import socket
import ssl
import sys
import urllib.parse
from os import environ
from pathlib import Path

import yaml

ROOT = Path(__file__).parent
HERE = Path(environ['RIDE_DIR'])


class Here(http.client.HTTPSConnection):
    """이름은 그대로 두고 이 컴퓨터로만 이어요. 인증서의 이름과 발급자를 모두 확인해요."""
    def connect(self):
        raw = socket.create_connection(('127.0.0.1', self.port), timeout=5)
        self.sock = self._context.wrap_socket(raw, server_hostname=self.host)


def hit(method, path):
    """토큰 없이 두드려서 답의 번호만 받아요."""
    url = urllib.parse.urlsplit(environ['RIDE_APIURL'])
    trust = ssl.create_default_context(cafile=str(HERE / 'ca.crt'))
    door = Here(url.hostname, url.port, context=trust)
    door.request(method.upper(), path, body=None if method == 'get' else '{}',
                 headers={'Content-Type': 'application/json'})
    return door.getresponse().status


def in_code():
    """컨트롤러에 적힌 문. 서비스끼리 쓰는 문은 공개 계약이 아니라서 빼요."""
    found = set()
    for f in (ROOT / 'src/main/java/capstone/rental').glob('*.java'):
        for verb, args in re.findall(r'@(Get|Post|Put|Delete)Mapping\(([^)]*)\)', f.read_text(encoding='utf-8')):
            path = re.search(r'"(/[^"]*)"', args)[1]
            if not path.startswith('/internal/'):
                found.add((verb.lower(), path))
    return found


def main():
    doc = yaml.safe_load((ROOT / 'openapi/rental-api.yaml').read_text(encoding='utf-8'))
    written, wrong = set(), 0
    for path, item in doc['paths'].items():
        for method in ('get', 'post', 'put', 'delete'):
            if method not in item:
                continue
            written.add((method, path))
            wanted = 200 if item[method].get('security') == [] else 401
            got = hit(method, re.sub(r'\{\w+\}', 'A', path))
            ok = got == wanted and str(wanted) in item[method]['responses']
            wrong += not ok
            print(f'{method.upper():5}{path:48}{got}{"" if ok else f"   <- 문서: {wanted}"}')
    code = in_code()
    print('\n코드에만 있는 문:', sorted(code - written) or '없음')
    print('문서에만 있는 문:', sorted(written - code) or '없음')
    scopes = set(doc['components']['securitySchemes']['ride']['flows']['authorizationCode']['scopes'])
    java = (ROOT / 'src/main/java/capstone/contract/Contract.java').read_text(encoding='utf-8')
    used = set(re.findall(r'"((?:rental|work|region)\.\w+)"', java))
    print('범위 이름이 같은가:', scopes == used)
    return 1 if wrong or code != written or scopes != used else 0


if __name__ == '__main__':
    sys.exit(main())
