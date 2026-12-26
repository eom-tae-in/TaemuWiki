"""59장: 한 달의 배포 기록으로 DORA의 다섯 지표를 셈해요. 무엇을 배포와 실패로 치느냐에 따라 값이 달라져요. 기록은 지어낸 것이에요."""
import pathlib, statistics, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent)); from table import flush
# 날, 커밋부터 운영까지(시간), 바로 손을 대야 했나, 되찾기까지(분), 사고 때문에 급히 낸 배포인가, 종류
D = [(1, 20, 0, 0, 0, '기능'), (2, 26, 0, 0, 0, '기능'), (3, 5, 0, 0, 0, '설정'), (4, 30, 1, 22, 0, '기능'), (4, 1, 0, 0, 1, '되돌리기'), (5, 3, 0, 0, 1, '고침'),
     (8, 18, 0, 0, 0, '기능'), (9, 4, 0, 0, 0, '설정'), (10, 50, 0, 0, 0, '기능'), (11, 22, 0, 0, 0, '기능'), (15, 6, 1, 8, 0, '설정'), (15, 1, 0, 0, 1, '되돌리기'),
     (16, 24, 0, 0, 0, '기능'), (17, 140, 0, 0, 0, '기능'), (18, 5, 0, 0, 0, '설정'), (22, 28, 0, 0, 0, '기능'), (23, 21, 0, 0, 0, '기능'), (24, 3, 0, 0, 0, '설정'), (25, 19, 0, 0, 0, '기능'), (28, 23, 0, 0, 0, '기능')]
#region dora
def dora(d, days=28):
    failed = [x for x in d if x[2]]
    return {'변경이 나가기까지 (가운데값)': f'{statistics.median(x[1] for x in d):.0f}시간',
            '배포 횟수': f'일주일에 {len(d) / days * 7:.1f}번',
            '실패한 배포를 되찾기까지': f'{statistics.median(x[3] for x in failed):.0f}분' if failed else '-',
            '바로 손대야 했던 배포': f'{len(failed) / len(d):.0%} ({len(failed)}/{len(d)})',
            '사고 때문에 낸 배포': f'{sum(x[4] for x in d) / len(d):.0%} ({sum(x[4] for x in d)}/{len(d)})'}
#endregion dora
if __name__ == '__main__':
    a, b = dora(D), dora([x for x in D if x[5] == '기능']); hrs = [x[1] for x in D]
    flush([['지표', '모든 배포', '기능 배포만 세면']] + [[k, a[k], b[k]] for k in a]); print(f'\n변경이 나가기까지의 평균은 {statistics.mean(hrs):.0f}시간이에요. 가운데값은 {statistics.median(hrs):.0f}시간, 가장 긴 하나는 {max(hrs)}시간이에요')
