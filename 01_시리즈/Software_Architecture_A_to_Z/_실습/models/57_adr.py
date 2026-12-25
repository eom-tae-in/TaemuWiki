"""결정문을 검사해요. 형식과 연결만 봐요. 결정이 좋은지는 사람이 읽어야 알아요.
   python3 models/57_adr.py            표본 넷
   python3 models/57_adr.py 파일.md …   다른 결정문"""
import re
import sys
from pathlib import Path

LAB = Path(__file__).resolve().parent.parent

def read(path):
    """제목, 머리의 줄, 절의 내용을 읽어요."""
    text = path.read_text(encoding='utf-8')
    parts = re.split(r'^## (.+)$', text, flags=re.M)
    head = parts[0]
    field = lambda k: (re.search(rf'^{k}: *(.+)$', text, re.M) or ['', ''])[1]
    return dict(no=re.search(r'ADR-\d+', head)[0], status=field('상태'), replaces=re.findall(r'ADR-\d+', field('대체한 결정')), owner=field('담당'),
                part={parts[i].strip(): parts[i + 1].strip() for i in range(1, len(parts), 2)})

def problems(d, everyone):
    p, out = d['part'], []
    #region rules
    options = re.findall(r'^- ', p.get('대안', ''), re.M)
    if len(options) < 2:
        out.append(f'대안이 {len(options)}개예요. 고르지 않은 것이 안 보여요')
    if len(p.get('불리한 결과', '')) < 10:
        out.append('불리한 결과가 비었어요')
    if not re.search(r'(>=|<=|>|<) *\d', p.get('재검토 조건', '')):
        out.append('재검토 조건에 잴 수 있는 숫자가 없어요')
    #endregion
    if not re.search(r'\d{4}-\d\d-\d\d', d['owner']):
        out.append('담당과 다음 점검일이 없어요')
    for f in p.get('증거', '').split('\n'):
        if not (LAB / f).is_file():
            out.append(f'증거 파일이 없어요: {f}')
    for old in d['replaces']:
        if f"대체됨 → {d['no']}" not in everyone[old]['status']:
            out.append(f"{old}에 '대체됨 → {d['no']}' 표시가 없어요")
    return out

if __name__ == '__main__':
    files = [Path(a) for a in sys.argv[1:]] or sorted((LAB / 'adr').rglob('ADR-*.md'), key=lambda f: f.name)
    docs = [read(f) for f in files]
    everyone = {d['no']: d for d in docs}
    for d in docs:
        bad = problems(d, everyone)
        print(f"{d['no']}  {d['status']}")
        for b in bad: print(f'   {b}')
        if not bad: print('   걸린 것 없음')
