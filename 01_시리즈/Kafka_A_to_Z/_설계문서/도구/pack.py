"""전체 묶음(zip)을 만들어요. 한글 이름은 UTF-8로, 실행 권한은 그대로 담고, 풀어서 원본과 같은지까지 봐요."""
import os, sys, tempfile, zipfile
from pathlib import Path
S = Path(__file__).resolve().parents[2]
OUT = Path(sys.argv[1] if len(sys.argv) > 1 else '/mnt/project-files/kafka-a-to-z/묶음/Kafka_A_to_Z_전체묶음.zip')
SKIP = {'build', '.gradle', '__pycache__', '.kotlin', 'node_modules', '.runtime'}
files = []
for d, ds, fs in os.walk(S):
    ds[:] = sorted(x for x in ds if x not in SKIP)
    files += [Path(d) / f for f in sorted(fs)]
with tempfile.TemporaryDirectory() as t:
    z = Path(t) / 'a.zip'
    with zipfile.ZipFile(z, 'w', zipfile.ZIP_DEFLATED) as out:
        for f in files:
            i = zipfile.ZipInfo.from_file(f, f'{S.name}/{f.relative_to(S)}')
            i.compress_type = zipfile.ZIP_DEFLATED
            out.writestr(i, f.read_bytes())
    with zipfile.ZipFile(z) as back:
        assert back.testzip() is None
        for f in files: assert back.read(f'{S.name}/{f.relative_to(S)}') == f.read_bytes(), f
    OUT.parent.mkdir(parents=True, exist_ok=True); OUT.write_bytes(z.read_bytes())
print(f'파일 {len(files)}개, {OUT.stat().st_size / 1e6:.1f}MB → {OUT}')
