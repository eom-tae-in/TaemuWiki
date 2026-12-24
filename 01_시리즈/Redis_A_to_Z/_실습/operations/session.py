"""한 사용자로 들어간 연결 하나를 열어 두고 명령을 쳐요. 비밀값은 실행할 때 만들고 화면에는 가려서 보여 줘요."""
import secrets
from ops import *

def secret(): return secrets.token_hex(16)

class Session:
    def __init__(self, port, name, user=None, password=None, wire=None):
        self.name, self.wire = name, wire or Wire(port)
        if user:
            v = self.shape(self.wire.ask('AUTH', user, password))
            print(f"{name}> AUTH {user} ********\n{'' if v == 'OK' else '(error) '}{v}")
    @staticmethod
    def shape(v):
        if v is None: return '(nil)'
        if isinstance(v, int): return f'(integer) {v}'
        if isinstance(v, list): return '\n'.join(f'{i}) {Session.shape(x)}' for i, x in enumerate(v, 1)) or '(empty array)'
        return v if re.match(r'(OK|PONG|QUEUED|[A-Z]+ .+)$', v) else f'"{v}"'
    def type(self, *lines):
        for line in lines:
            print(f'{self.name}> {line}')
            try: v = self.shape(self.wire.ask(*shlex.split(line)))
            except (ConnectionError, OSError): v = '(연결이 끊겼어요)'
            print(('(error) ' if re.match(r'(NOPERM|WRONGPASS|ERR|NOAUTH)', v) else '') + v)
        return v
