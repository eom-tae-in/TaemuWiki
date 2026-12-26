"""48장: 추적을 모두 남기면 비싸요. 먼저 뽑기와 다 보고 뽑기는 무엇을 남기나."""
import pathlib, random, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from table import flush

def requests(n, seed=7):                                    # 1,000번에 5번 실패, 10번 느림
    r = random.Random(seed); kinds = ['실패'] * (n * 5 // 1000) + ['느림'] * (n * 10 // 1000); kinds += ['정상'] * (n - len(kinds)); r.shuffle(kinds); return kinds

#region sample
def head(kinds, share, r): return [k for k in kinds if r.random() < share]                      # 시작할 때 동전 던지기. 결과를 몰라요
def tail(kinds, share, r): return [k for k in kinds if k != '정상' or r.random() < share]        # 끝난 뒤에 골라요. 실패와 느림은 다 남겨요
#endregion sample

if __name__ == '__main__':
    K = requests(100_000); rows = [('뽑는 방법', '남긴 추적', '그중 실패 (500번 가운데)', '그중 느림 (1,000번 가운데)')]
    for n, got in (('모두 남김', K), ('먼저 뽑기 10%', head(K, .1, random.Random(1))), ('먼저 뽑기 1%', head(K, .01, random.Random(1))), ('다 보고 뽑기 (정상은 1%)', tail(K, .01, random.Random(1)))):
        rows.append((n, f'{len(got):,}', f"{got.count('실패'):,}", f"{got.count('느림'):,}"))
    flush([list(r) for r in rows])
