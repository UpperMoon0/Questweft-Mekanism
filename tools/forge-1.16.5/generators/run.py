"""Three installed, offline Forge 36.2.42 boots of the same disposable save."""
from hashlib import sha256
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time

if not __debug__ or len(sys.argv)!=8:
    raise SystemExit("python3 -B run.py TEMPLATE NEW_RUN CORE_JAR ADAPTER_JAR GENERATORS_JAR OBSERVER_JAR CORE_REPO")
template,out,core,adapter,generators,probe,repo=[Path(v).resolve() for v in sys.argv[1:]]
sys.path.insert(0,str(repo/'tools/forge-1.16.5'))
sys.path.insert(0,str(repo/'tools/forge-1.16.5/absence'))
from flat import seed_world,verify_world
from audit import snbt
java=Path(os.environ['JAVA8'])/'bin/java'
assert 'eula=true' in (template/'eula.txt').read_text().splitlines()
assert not (template/'world').exists() and not out.is_relative_to(template)
assert core.name=='questweft-forge-1.16.5-0.0.1.jar' and adapter.name=='questweft-mekanism-forge-1.16.5-0.0.1.jar'
assert generators.name=='Mekanism-1.16.5-10.1.2.457-generators.jar'
out.mkdir()
server=out/'server'
server.mkdir()
seed_world(server/'world')
mods=server/'mods'
mods.mkdir()
proof=out/'evidence'
proof.mkdir()
for name in ('eula.txt','forge-1.16.5-36.2.42.jar','minecraft_server.1.16.5.jar'):
    shutil.copy(template/name,server)
(server/'libraries').symlink_to((template/'libraries').resolve(),target_is_directory=True)
(server/'disposable-only').touch()
(server/'server.properties').write_text('''server-ip=127.0.0.1
server-port=0
online-mode=false
view-distance=3
level-type=default
generate-structures=false
spawn-protection=0
allow-nether=false
enable-rcon=false
enable-query=false
''')
for pattern in ('architectury*jar','ftb-library*jar','ftb-quests*jar','ftb-teams*jar','item-filters*jar','Mekanism.jar'):
    src,=(template/'mods').glob(pattern)
    shutil.copy(src,mods)
for src in (core,adapter,probe,generators):
    shutil.copy(src,mods)
config=server/'config/ftbquests/quests'
chapter=config/'chapters/0000000000767000.snbt'
chapter.parent.mkdir(parents=True)
metrics=Path(__file__).with_name('generators.txt').read_text().splitlines()
assert len(set(metrics))==len(metrics)==28
keys=['questweft_mekanism:'+key for key in metrics]+['questweft_mekanism:machine_active','questweft:items']
tasks=[]
for i,key in enumerate(keys):
    # One intentionally stale nonempty filter proves that raw legacy values survive an absent provider.
    value={0:'mekanismgenerators:fission_reactor_casing',28:'mekanism:energized_smelter',29:'minecraft:bread'}.get(i,'')
    tasks.append(f'''{{
id: "{0x767100+i:016X}"
type: "{key}"
scope: "LINKED"
aggregation: "SUM"
filter: "{value}"
threshold: {100+i}L
duration: {1200+i}
comparison: "MINIMUM"
}}''')
chapter.write_text('''{
id: "0000000000767000"
filename: "0000000000767000"
group: ""
title: "Generator retention"
quests: [{
id: "0000000000767001"
title: "Do not discard unavailable machines"
tasks: [
'''+'\n'.join(tasks)+'\n]\n}]\n}\n')
shutil.copy(chapter,proof/'seed.snbt')
owner=server/'world/ftbquests/7bbdb0b1-1967-335b-be5d-3c1a10fe3328.snbt'
for stage in ('present','absent','restored'):
    while os.environ.get("Q16_LIMIT") and int(Path("/sys/fs/cgroup/memory.stat").read_text().splitlines()[0].split()[1])>=int(os.environ["Q16_LIMIT"]):
        time.sleep(10)
    if stage=='absent':
        (mods/generators.name).rename(out/generators.name)
    elif stage=='restored':
        (out/generators.name).rename(mods/generators.name)
    hashes={p.name:sha256(p.read_bytes()).hexdigest() for p in sorted(mods.glob('*.jar'))}
    if stage=='present':
        baseline=hashes
    assert hashes=={k:v for k,v in baseline.items() if stage!='absent' or k!=generators.name}
    (proof/(stage+'.sha256')).write_text(''.join(v+'  '+k+'\n' for k,v in hashes.items()))
    (config/'data.snbt').write_text('{version: 12}\n')
    log=out/(stage+'.log')
    with log.open('wb') as stream:
        process=subprocess.Popen([java,'-XX:ActiveProcessorCount=2','-XX:TieredStopAtLevel=1','-Xmx960m',
            '-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=1','-Dq16.phase='+stage,
            '-jar','forge-1.16.5-36.2.42.jar','nogui'],cwd=server,stdin=subprocess.PIPE,stdout=stream,stderr=subprocess.STDOUT)
        try:
            deadline=time.monotonic()+480
            while 'Q16_SAVED '+stage not in log.read_text(errors='replace'):
                if process.poll() is not None or time.monotonic()>deadline:
                    raise RuntimeError('Observer failed: '+str(log))
                time.sleep(0.5)
            process.communicate(b'save-all flush\nstop\n',timeout=120)
            assert process.returncode==0
        finally:
            if process.poll() is None:
                process.kill()
                process.wait()
    lines=log.read_text().splitlines()
    assert sum('Q16_LOADED' in x for x in lines)==30 and any('Saved the game' in x for x in lines)
    assert not any('AssertionError' in x or '/FATAL]' in x for x in lines)
    selected=[x for x in lines if any(k in x for k in ('Q16_','Starting Minecraft server on','Reloading ResourceManager','/ERROR]','Saved the game','Stopping server','Loaded 1 chapter groups'))]
    (proof/(stage+'.txt')).write_text(verify_world(server/'world')+'\n'+'\n'.join(selected)+'\n')
    assert 'version: 13' in (config/'data.snbt').read_text()
    shutil.copy(chapter,proof/(stage+'-chapter.snbt'))
    shutil.copy(owner,proof/(stage+'-owner.snbt'))
    saved=snbt(chapter)
    progress=snbt(owner)
    for initial,after in zip(snbt(proof/'seed.snbt')['quests'][0]['tasks'],saved['quests'][0]['tasks']):
        assert initial.items()<=after.items(),(initial,after)
    assert len(saved['quests'][0]['tasks'])==30
    assert progress['task_progress']=={f'{0x767100+i:016X}':str(i+1) for i in range(30)}
    if stage=='present':
        expected=saved,progress
    assert expected==(saved,progress)
    print(stage, '30 task identities, full settings and progress preserved',flush=True)
