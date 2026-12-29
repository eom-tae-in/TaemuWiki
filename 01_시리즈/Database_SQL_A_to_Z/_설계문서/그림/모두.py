"""모든 장의 그림을 다시 그려요"""
import pathlib, runpy, sys
here = pathlib.Path(__file__).resolve().parent; sys.path.insert(0, str(here))
for f in sorted(here.glob('그림_*.py')): runpy.run_path(str(f))
