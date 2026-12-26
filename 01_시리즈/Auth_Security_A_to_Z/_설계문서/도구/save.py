"""공유 폴더에 저장해요. 빌드 결과는 빼고, 바뀐 파일만 옮기고, 없앤 파일은 지워요(이 교재 폴더 안에서만)."""
import filecmp, os, shutil, sys
from pathlib import Path
S = Path(__file__).resolve().parents[2]; D = Path('/mnt/project-files/auth-security-a-to-z/Auth_Security_A_to_Z')
SKIP = {'build', 'target', '.gradle', '__pycache__', '.kotlin', 'node_modules', '.runtime'}
def files(root): 
    for d, ds, fs in os.walk(root):
        ds[:] = [x for x in ds if x not in SKIP and not x.startswith('.runtime')]
        for f in fs:
            if f != '.jqwik-database': yield (Path(d) / f).relative_to(root)
D.mkdir(parents=True, exist_ok=True)
src = set(files(S)); dst = set(files(D)); n = 0
for f in src:
    a, b = S / f, D / f
    if not b.exists() or a.stat().st_size != b.stat().st_size or a.read_bytes() != b.read_bytes():
        b.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(a, b); n += 1
        if os.access(a, os.X_OK): os.chmod(b, 0o755)
for f in dst - src: (D / f).unlink()
print(f'저장 {n}개, 지움 {len(dst - src)}개, 전체 {len(src)}개')
