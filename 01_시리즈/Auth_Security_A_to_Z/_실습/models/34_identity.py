"""사람을 가리키는 값들이 어디까지 같은지 세어 봐요. 사람과 값은 모두 지어냈어요.

CI와 DI를 만드는 진짜 방법이 아니에요. 재료가 무엇인지만 흉내 냈어요.
"""
import hashlib
import hmac
import secrets

SHARED = secrets.token_bytes(32)                 # 본인확인기관끼리만 아는 값
APP = {'우리': secrets.token_bytes(32), '이웃': secrets.token_bytes(32)}


def mix(key, *parts):
    return hmac.new(key, '|'.join(parts).encode(), hashlib.sha256).hexdigest()


# #region make
def ci(person, site):
    return mix(SHARED, person['주민번호'])               # 사이트가 안 들어가요


def di(person, site):
    return mix(SHARED, person['주민번호'], site)         # 사이트가 들어가요


def sub(person, site):
    return mix(APP[site], person['제공자 회원'])         # 앱마다 다른 제공자


def phone(person, site):
    return person['전화']


def inside(person, site):
    return ID.setdefault((person['이름'], site), secrets.token_hex(8))
# #endregion


ID = {}
people = [{'이름': f'p{i}', '주민번호': secrets.token_hex(6), '제공자 회원': f'k{i}', '전화': f'010-0000-000{i}'} for i in range(1, 4)]
one = people[0]
moved = dict(one, 전화='010-0000-0009')                   # 번호를 바꾼 p1
heir = dict(people[1], 전화=one['전화'])                  # 그 번호를 새로 받은 p2
WAYS = [('연계정보(CI)', ci), ('중복가입 방지정보(DI)', di), ('제공자의 sub', sub), ('전화번호', phone), ('우리가 만든 번호', inside)]


def pad(text, width):
    return text + ' ' * (width - sum(2 if ord(c) > 0x1100 else 1 for c in text))


def yes(flag, words=('같음', '다름')):
    return words[0] if flag else words[1]


print(pad('p1을 가리키는 값', 24) + pad('이웃 서비스와', 16) + pad('번호를 바꾸면', 16) + '남이 물려받나')
for name, make in WAYS:
    print(pad(name, 24) + pad(yes(make(one, '우리') == make(one, '이웃')), 16)
          + pad(yes(make(one, '우리') == make(moved, '우리')), 16)
          + yes(make(one, '우리') == make(heir, '우리'), ('물려받음', '아님')))

# #region leak
def matched(key):
    """두 서비스의 회원표가 함께 새면 몇 명이 이어지나."""
    ours = {key(p, '우리') for p in people}
    theirs = {key(p, '이웃') for p in people}
    return len(ours & theirs)
# #endregion


print()
print('회원표 두 개가 함께 새면' + ' ' * 8 + '이어지는 사람')
print(pad('CI를 회원 번호로 씀', 32) + f'{matched(ci)}명 / {len(people)}명')
print(pad('DI를 회원 번호로 씀', 32) + f'{matched(di)}명 / {len(people)}명')
print(pad('우리가 만든 번호, CI는 따로', 32) + f'{matched(inside)}명 / {len(people)}명')
