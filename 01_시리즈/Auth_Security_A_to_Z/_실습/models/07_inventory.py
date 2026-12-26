"""개인정보 목록표를 읽고, 빈칸과 어긋난 줄을 찾아요. 값은 모두 연습용이에요."""
# #region table
TABLE = '''
항목      | 목적        | 출처   | 저장 위치    | 볼 사람     | 없애는 때 | 근거
외부 번호 | 로그인 연결 | 제공자 | member       | 회원 모듈   | 탈퇴      | 약관
별명      | 화면 표시   | 제공자 | member, 캐시 | 본인        | 탈퇴      | 약관
이메일    |             | 제공자 | member       | 모두        |           |
대여 위치 | 요금 계산   | 자전거 | rental       | 본인, 지역  | 정할 것   | 계약
생일      | 혹시 몰라서 | 제공자 | member       | 모두        | 탈퇴      | 약관
'''
VAGUE = ('혹시', '나중에', '통계용', '기타')


def problems(names, row):
    found = [f'{n} 칸이 비었어요' for n, v in zip(names, row) if not v]
    if any(word in row[1] for word in VAGUE):
        found.append('목적이 "언젠가"예요')
    if row[4] == '모두':
        found.append('누구나 볼 수 있어요')
    if '정할 것' in row[5]:
        found.append('없애는 때를 아직 안 정했어요')
    return found
# #endregion


names, *rows = [[c.strip() for c in line.split('|')] for line in TABLE.strip().splitlines()]
for row in rows:
    found = problems(names, row)
    print(row[0] + (':' if found else ': 괜찮아요'))
    for p in found:
        print(f'  - {p}')
