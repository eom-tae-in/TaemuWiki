"""본문의 바깥 링크를 모아 '참고자료' 절을 다시 만들어요. python3 _설계문서/도구/refs.py"""
import collections, re, sys
from pathlib import Path
from urllib.parse import urlparse
ROOT = Path(__file__).resolve().parents[2]; sys.path.insert(0, str(ROOT / '_설계문서')); sys.dont_write_bytecode = True
import rd_book as b
seen = collections.OrderedDict()
for p in b.PARTS:
    for c in re.split(r'^## (?=\d\d장)', (ROOT / (b.part_file(p) + '.md')).read_text(encoding='utf-8'), flags=re.M)[1:]:
        for name, url in re.findall(r'(?<!!)\[([^\]]+)\]\((https?://[^)\s]+)\)', c):
            u = url.split('#')[0]; seen.setdefault(u, [name, []])
            if c[:2] not in seen[u][1]: seen[u][1].append(c[:2])
def group(u):
    h, path = urlparse(u).netloc, urlparse(u).path
    if h == 'redis.io': return 'Redis 명령' if '/commands/' in path else 'Redis 설명'
    return '드라이버와 Spring' if 'spring.io' in h or 'lettuce' in u or 'caffeine' in u or 'redisson' in h or 'resilience4j' in h or 'HikariCP' in u else 'DB, 메시지, 표준, 글'
lists = collections.defaultdict(list)
for u, (name, ch) in seen.items():
    name = re.sub(r'^Redis, ', '', name); name = urlparse(u).path.rstrip('/').split('/')[-1].upper().replace('-', ' ') if group(u) == 'Redis 명령' else name
    lists[group(u)].append(f'[{name}]({u}) ' + ', '.join('{{%s}}' % x for x in ch))
text = f'본문이 근거로 든 바깥 글 {len(seen)}개예요. 뒤의 숫자는 그 글을 쓴 장이에요.\n'
for g in ('Redis 설명', 'Redis 명령', '드라이버와 Spring', 'DB, 메시지, 표준, 글'):
    text += f'\n> [!note]- {g} {len(lists[g])}개\n' + ''.join(f'> - {x}\n' for x in sorted(lists[g], key=str.lower))
f = ROOT / 'RD_검증_기록과_참고자료.md'; t = f.read_text(encoding='utf-8')
head = '<!-- 참고자료: _설계문서/도구/refs.py가 만들어요 -->\n'
assert t.count(head) == 1
f.write_text(t[:t.index(head) + len(head)] + '\n' + text, encoding='utf-8'); print(len(seen), '개')
