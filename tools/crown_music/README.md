# Crown of Ash / Пепельная корона

Original encounter music and awakening sound for the Mother of Dragons. The game reads two rendered Ogg Vorbis files from `assets/drakebond/sounds`. Rebuilding the mod uses the checked-in files directly.

## Listening map

| Time | Part |
| --- | --- |
| 0:00 | The bell and low brass enter beneath the Mother's roar. |
| 0:15 | The horns state the main theme over an uneven 3 + 3 + 2 pulse. |
| 0:30 | The rising second theme moves into the violins. |
| 0:45 | Low brass and percussion trade short phrases. |
| 1:00 | The drums recede beneath the wordless choir. |
| 1:15 | The strings rebuild the pulse. |
| 1:30 | Full orchestra reprises the rising theme. |
| 1:45 | The opening call returns. Its unresolved dominant leads into the first bar. |

The score uses 64 bars of 4/4 at 128 BPM. The first downbeat includes the preceding bar's releases and reflections. A separate mono roar lets the game position the sound at the boss. The score plays in stereo with no distance attenuation.

## Re-rendering

Use Python 3.12 with NumPy 2.5.5, SciPy 1.18.1 and SoundFile 0.14.0. Use the [VSCO 2 Community Edition recordings](https://github.com/sgossner/VSCO-2-CE/tree/440300901dfe9275fd84e0b7763af1f8443ae62e) by Versilian Studios and contributors ([CC0](https://versilian-studios.com/vsco-community/)). Keep the library outside the mod. The section and percussion tables in `orchestra.py` specify the instrument folders and articulations. The choir, additional low drum voices and the entire roar are generated locally.

From the project root, replace the library path with the folder containing Brass, Strings and Percussion.

```sh
python tools/crown_music/awakening.py
python tools/crown_music/score.py "/path/to/VSCO-2-CE"
```

Each script replaces its own sound in the resource tree. The random seeds are fixed. Ogg stream IDs and encoded bytes may vary between renders. Check the packaged files with `src/test/verify-package.py` after building.
