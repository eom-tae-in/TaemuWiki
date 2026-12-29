import importlib
import sys
from kit import HERE

want = sys.argv[1:]
for p in sorted(HERE.parent.glob("p[0-9][0-9].py")):
    if not want or p.stem[1:] in want:
        importlib.import_module(p.stem); print("그렸어요:", p.stem)
