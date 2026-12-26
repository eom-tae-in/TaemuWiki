"""25장: 원하는 수를 맞추는 고리를 직접 만들어요. 소식을 놓쳐도 결국 맞는지 봐요."""
import pathlib, random, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent)); from table import flush

class World:                                   # 클러스터 흉내. 지금 있는 Pod의 이름만 들고 있어요
    def __init__(self): self.pods, self.made = set(), 0
    def create(self): self.made += 1; self.pods.add(f'ride-{self.made}'); return 'created'
    def delete(self, name): self.pods.discard(name); return 'deleted'

#region event
def by_news(world, want, news):                # 소식 하나에 한 일 하나. 소식을 놓치면 영영 몰라요
    for what in news:
        if what == 'deleted': world.create()
#endregion event

#region loop
def reconcile(world, want):       # 무슨 일이 있었는지는 안 물어요. 지금 수만 봐요
    have = len(world.pods)
    for _ in range(want - have): world.create()
    if have > want:
        for name in sorted(world.pods)[want:]: world.delete(name)
#endregion loop

def run(kind, lost, want=4, rounds=200, seed=7):
    rnd, w, off = random.Random(seed), World(), 0
    for _ in range(want): w.create()
    for _ in range(rounds):
        news = []
        if rnd.random() < 0.3 and w.pods: w.delete(rnd.choice(sorted(w.pods))); news.append('deleted')
        news = [n for n in news if rnd.random() >= lost]          # 소식이 가끔 사라져요
        by_news(w, want, news) if kind == '소식대로' else reconcile(w, want)
        off += len(w.pods) != want
    return len(w.pods), off

if __name__ == '__main__':
    rows = [['방식', '사라진 소식', '끝났을 때의 Pod (원하는 수 4)', '어긋나 있던 바퀴 / 200']]
    for kind in ('소식대로', '지금을 보고'):
        for lost in (0, 0.1): n, off = run(kind, lost); rows.append([kind, f'{lost:.0%}', f'{n}개', str(off)])
    flush(rows)
