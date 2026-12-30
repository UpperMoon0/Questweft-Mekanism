"""Use a fresh directory for every test. Never start or write to the source server."""
from pathlib import Path
import hashlib
import shutil
import subprocess
import sys
import tempfile

source, core, adapter, generators, port, consent = sys.argv[1:]
if consent != '--accept-eula' or not 1024 <= int(port) <= 65535:
    raise SystemExit('Provide a local port and --accept-eula')
source = Path(source).resolve()
root = Path(tempfile.mkdtemp(prefix='weft-generators-', dir='.')).resolve()
print(root, flush=True)
(root/'libraries').symlink_to(source/'libraries')
mods = root/'mods'
mods.mkdir()
for pattern in ['architectury-*.jar', 'ftb-library-*.jar', 'ftb-quests-*.jar', 'ftb-teams-*.jar',
                'Mekanism-1.21.1-10.7.20.86.jar']:
    jar, = (source/'mods').glob(pattern)
    shutil.copy(jar, mods)
for jar in [core, adapter, generators]:
    shutil.copy(jar, mods)
for jar in sorted(mods.glob('*.jar')):
    print(hashlib.sha256(jar.read_bytes()).hexdigest(), jar.name)
(root/'eula.txt').write_text('eula=true\n')
(root/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=' + str(int(port))
        + '\nonline-mode=false\nenforce-secure-profile=false\nlevel-seed=714001\n'
          'level-type=minecraft:flat\nview-distance=3\nsimulation-distance=3\n')
build = root/'classes'
(build/'META-INF').mkdir(parents=True)
(build/'META-INF/neoforge.mods.toml').write_text("""modLoader="javafml"
loaderVersion="[4,)"
license="MIT"
[[mods]]
modId="weftgeneratorscheck"
version="0.0.1"
displayName="Disposable Generators retention test"
""")
cp = ':'.join(map(str, [*(source/'libraries').rglob('*.jar'), *mods.glob('*.jar')]))
subprocess.run(['javac', '-J-XX:ActiveProcessorCount=1', '-J-Xmx384m', '-proc:none', '-cp', cp, '-d', build,
                Path(__file__).with_name('GeneratorsCheck.java')], check=True)
subprocess.run(['jar', '--create', '--file', mods/'check.jar', '-C', build, '.'], check=True)
chapter = root/'config/ftbquests/quests/chapters/0000000000714001.snbt'
for phase in ['author', 'absent', 'restore']:
    if phase == 'absent':
        (mods/Path(generators).name).rename(root/'removed.jar')
    if phase == 'restore':
        (root/'removed.jar').rename(mods/Path(generators).name)
    log = root/(phase + '.log')
    with log.open('w') as out:
        subprocess.run(['java','-XX:ActiveProcessorCount=1','-XX:TieredStopAtLevel=1','-Xmx2g',
                        '-Dweft.phase=' + phase, '@libraries/net/neoforged/neoforge/21.1.240/unix_args.txt',
                        'nogui'], cwd=root, stdout=out, stderr=subprocess.STDOUT, timeout=360, check=True)
    line, = [s for s in log.read_text(errors='replace').splitlines() if 'GEN_CHECK phase=' + phase in s]
    digest = hashlib.sha256(chapter.read_bytes()).hexdigest()
    print(line, digest, flush=True)
    if phase == 'author':
        original = digest
    elif digest != original:
        raise RuntimeError('Chapter changed ' + phase)
