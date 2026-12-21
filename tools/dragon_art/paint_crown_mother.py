"""Rebuild just the Black Crown set using the common nine-material compiler."""
from argparse import ArgumentParser
from pathlib import Path
from uv_layout import ASSETS, prove_java
from paint_atlas import compile_set

if __name__=='__main__':
    a=ArgumentParser()
    a.add_argument('--out',type=Path,default=ASSETS/'textures/entity/dragon/crown_mother')
    prove_java()
    compile_set('crown_mother',a.parse_args().out)
