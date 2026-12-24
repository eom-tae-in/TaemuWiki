"""위키의 시리즈 목록에 Kafka A to Z를 더해요. 위키 저장소의 맨 위에서 불러요. 이미 올라온 시리즈 가운데 마지막 것 뒤에 넣어요."""
from pathlib import Path
BEFORE = (('시스템 설계 A to Z', 'System_Design_A_to_Z'), ('Redis A to Z', 'Redis_A_to_Z'), ('테스트 엔지니어링 A to Z', 'Testing_Engineering_A_to_Z'))
def tree(f):
    p = Path(f); s = p.read_text(encoding='utf-8')
    tail = next(' · ' + folder for _, folder in BEFORE if ' · ' + folder in s); assert s.count(tail) == 1, f
    p.write_text(s.replace(tail, tail + ' · Kafka_A_to_Z'), encoding='utf-8')
def line(f, shape, new):
    p = Path(f); rows = p.read_text(encoding='utf-8').split('\n')
    at = next(i for name, _ in BEFORE for i, x in enumerate(rows) if x.startswith(shape.format(name)))
    rows.insert(at + 1, new); p.write_text('\n'.join(rows), encoding='utf-8')
for f in ('README.md', 'CLAUDE.md', '99_가이드/위키_사용법.md'): tree(f)
line('README.md', '| {} |', '| Kafka A to Z | [KF_학습_로드맵](01_시리즈/Kafka_A_to_Z/KF_학습_로드맵.md) |')
line('00_TaemuWiki_홈.md', '| {} |', '| Kafka A to Z | "한 번 반납했는데 왜 두 번 지급됐을까"에서 Kafka를 도입할지 말지 근거로 정하기까지, 13부 52장과 직접 돌려 보는 실습 | [[KF_학습_로드맵\\|시작하기]] · [[Kafka_All_in_One\\|올인원 합본]] |')
line('99_가이드/위키_작성_규칙.md', '| {} |', '| Kafka A to Z | [[KF_작성_규칙]] · [[KF_집필_인계]]. 본문의 코드와 실행 결과, 합본은 `kf_book.py`가 채워요. 그림은 `_설계문서/그림/`의 코드로 그리고, 실습은 `_실습/`에 있어요 |')
line('CLAUDE.md', '   - {}:', '   - Kafka A to Z: `01_시리즈/Kafka_A_to_Z/_설계문서/KF_작성_규칙.md`, `KF_집필_인계.md`')
line('CLAUDE.md', '- {}의 본문', '- Kafka A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/kf_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/kf_book.py all`을 실행해요')
