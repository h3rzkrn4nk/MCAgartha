#!/usr/bin/env python3
"""Run the configured NeoForge server validator in a new disposable world per seed.
Never overwrites development worlds or properties. See validate_seed.sh.
"""
import argparse
import json
import os
from pathlib import Path
import subprocess
import shutil
import time

ROOT=Path(__file__).resolve().parents[1]

def freeze_runtime(destination, resources=None):
    destination.mkdir(parents=True, exist_ok=True)
    for name,source in [('classes', ROOT/'build/classes/java/main'), ('resources', resources or ROOT/'build/resources/main')]:
        target=destination/name
        if target.exists(): shutil.rmtree(target)
        shutil.copytree(source,target)
    command=json.loads((ROOT/'build/headless-validation-command.json').read_text())
    for index,value in enumerate(command):
        value=value.replace(str(ROOT/'build/classes/java/main'), str(destination/'classes'))
        value=value.replace(str(ROOT/'build/resources/main'), str(destination/'resources'))
        if value.startswith('@') and Path(value[1:]).is_file():
            target=destination/Path(value[1:]).name
            target.write_text(Path(value[1:]).read_text())
            value='@'+str(target)
        command[index]=value
    (destination/'command.json').write_text(json.dumps(command,indent=2))
    return command

def run_full(args, base, env):
    """Use separate worlds so startup-time validation cannot retain the whole suite's chunks."""
    have_runtime = bool(args.resume) and (base/'runtime/command.json').is_file()
    if not args.skip_build and not have_runtime:
        with (base/'build.log').open('w') as stream:
            subprocess.run([str(ROOT/'gradlew'),'prepareHeadlessValidation','--console=plain'],cwd=ROOT,
                           env=env,stdout=stream,stderr=subprocess.STDOUT,check=True)
    if not have_runtime: freeze_runtime(base/'runtime', args.resources)
    names = sorted(p.stem for p in (base/'runtime/resources/data/agartha/worldgen/biome').glob('*.json')) if args.biomes == 'all' else args.biomes.split(',')
    plan = [('biomes', ','.join(names), [])]
    plan += [(f'shrines-{row+3}', 'shrines', ['--shrine-row', str(row)]) for row in range(-3,4)]
    plan += [(name, 'climate', ['--'+flag]) for name,flag in [
        ('leylines','leylines'), ('farming','deepwheat'), ('crust','crust'),
        ('structures','structures'), ('compass','compass'), ('census','census')]]
    if args.seed == 12345: plan += [('saplings', 'flora', [])]
    aggregate = {'seed': args.seed, 'dimension': 'agartha:agartha', 'radius_chunks': args.radius,
                 'complete': False, 'biomes': {}, 'parts': {}}
    for number,(name,biomes,flags) in enumerate(plan,1):
        part = base/name
        command = ['python3', str(Path(__file__).resolve()), str(args.seed), biomes,
                   str(args.radius), str(args.search_radius), '--evidence-dir', str(part),
                   '--timeout', str(args.timeout), *flags]
        command += ['--skip-build', '--runtime-root', str(base/'runtime')]
        if args.resources: command += ['--resources', str(args.resources.resolve())]
        print(f'[{number}/{len(plan)}] {name}', flush=True)
        if name != 'saplings': command.append('--skip-flora')
        if name not in ('crust', 'compass'): command.append('--flat-overworld')
        if not (part/'result.json').exists():
            if part.exists(): part.rename(base/(name+'-incomplete-'+str(int(time.time()))))
            subprocess.run(command, cwd=ROOT, env=env, check=True)
        else:
            print('Reusing completed part:', part, flush=True)
        result = json.loads((part/'result.json').read_text())
        if result['seed'] != args.seed: raise RuntimeError('Seed mismatch in resumed part: '+name)
        aggregate['parts'][name] = str(part/'result.json')
        aggregate['biomes'].update(result.get('biomes',{}))
        for key,value in result.items():
            if key == 'shrines':
                combined=aggregate.setdefault('shrines',{'nodes_checked':0,'shrines_found':0,'shrines_blocked_above':0,'problems':[]})
                for count in ['nodes_checked','shrines_found','shrines_blocked_above']: combined[count] += value[count]
                combined['problems'].extend(value['problems'])
            elif key not in ('seed','dimension','radius_chunks','biomes','generated_at','elapsed_ms','feature_placements'):
                aggregate[key]=value
        (base/'partial-result.json').write_text(json.dumps(aggregate,indent=2))
    aggregate['complete']=True
    (base/'result.json').write_text(json.dumps(aggregate,indent=2))
    print('Report:',base/'result.json',flush=True)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('seed',type=int);p.add_argument('biomes');p.add_argument('radius',type=int,nargs='?',default=2)
    p.add_argument('search_radius',type=int,nargs='?',default=24000)
    p.add_argument('--resources',type=Path,help='Disposable processed resource tree for controlled before/after comparisons')
    p.add_argument('--leylines',action='store_true',help='Also survey vegetation on and off a leyline near a forested node');p.add_argument('--deepwheat',action='store_true',help='Also count natural deepwheat and grow test crops');p.add_argument('--crust',action='store_true',help='Also check the Overworld Crustglass floor and Crustglass-hole cave landings');p.add_argument('--structures',action='store_true',help='Also find, generate and check the phase 5 structures and place Elder Ilsa');p.add_argument('--skip-build',action='store_true');p.add_argument('--label',default='phases')
    p.add_argument('--shrines', action='store_true', help='Check leyline-node Wayshrine generation')
    p.add_argument('--compass', action='store_true', help='Check predicted Maw sites against generated chunks')
    p.add_argument('--census', action='store_true', help='Survey cave-biome coverage')
    p.add_argument('--full', action='store_true', help='Run all functional checks in separate disposable worlds (no benchmarks)')
    p.add_argument('--evidence-dir', type=Path, help=argparse.SUPPRESS)
    p.add_argument('--resume', type=Path, help='Resume a --full evidence directory using its completed reports')
    p.add_argument('--skip-flora', action='store_true', help=argparse.SUPPRESS)
    p.add_argument('--flat-overworld', action='store_true', help=argparse.SUPPRESS)
    p.add_argument('--runtime-root', type=Path, help=argparse.SUPPRESS)
    p.add_argument('--shrine-row', type=int, choices=range(-3,4), help='Check one of the seven shrine rows')
    p.add_argument('--timeout', type=int, default=7200, help='Maximum server runtime in seconds')
    args=p.parse_args()
    env=dict(os.environ)
    if env.get('JAVA_HOME'): env['PATH']=env['JAVA_HOME']+'/bin:'+env['PATH']
    env.pop('AGARTHA_BENCHMARK', None)
    env.pop('AGARTHA_VALIDATE', None)
    base=args.resume or args.evidence_dir or ROOT/'run/validation'/(args.label+'_'+str(args.seed)+'_'+time.strftime('%Y%m%dT%H%M%SZ',time.gmtime()))
    base.mkdir(parents=True,exist_ok=bool(args.resume))
    if args.full:
        run_full(args, base, env)
        return
    if not args.skip_build:
        with (base/'build.log').open('w') as stream:
            subprocess.run([str(ROOT/'gradlew'),'prepareHeadlessValidation','--console=plain'],cwd=ROOT,env=env,stdout=stream,stderr=subprocess.STDOUT,check=True)
    command=json.loads((args.runtime_root/'command.json').read_text()) if args.runtime_root else freeze_runtime(base/'runtime', args.resources)
    split=next(i for i,v in enumerate(command) if v in ('-cp','-classpath','--class-path','-jar'))
    report=base/'result.json'
    flags=['-Xms1G','-Xmx4G','-XX:ActiveProcessorCount=4','-Dagartha.benchmark=',f'-Dagartha.validate={args.biomes}',f'-Dagartha.validate.radius={args.radius}',
       f'-Dagartha.validate.search_radius={args.search_radius}','-Dagartha.validate.stop=true','-Dagartha.validate.discard=true',f'-Dagartha.validate.out={report}']
    if args.skip_flora: flags.append('-Dagartha.validate.skip_flora=true')
    if args.leylines or args.full: flags.append('-Dagartha.validate.leylines=true')
    if args.deepwheat or args.full: flags.append('-Dagartha.validate.deepwheat=true')
    if args.crust or args.full: flags.append('-Dagartha.validate.crust=true')
    if args.structures or args.full: flags.append('-Dagartha.validate.structures=true')
    if args.shrines or args.full: flags.append('-Dagartha.validate.shrines=true')
    if args.shrine_row is not None: flags.append(f'-Dagartha.validate.shrine_row={args.shrine_row}')
    if args.compass or args.full: flags.append('-Dagartha.validate.compass=true')
    if args.census or args.full: flags.append('-Dagartha.validate.census=true')
    command[split:split]=flags
    (base/'command.json').write_text(json.dumps(command,indent=2))
    (base/'eula.txt').write_text('eula=true\n')
    (base/'server.properties').write_text(f'level-seed={args.seed}\nlevel-name=world\nonline-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nview-distance=2\nsimulation-distance=2\nmax-tick-time=-1\n')
    if args.flat_overworld:
        settings={'layers':[{'block':'minecraft:bedrock','height':1}, {'block':'minecraft:dirt','height':2},
                            {'block':'minecraft:grass_block','height':1}], 'biome':'minecraft:plains',
                  'features':False,'lakes':False,'structure_overrides':[]}
        with (base/'server.properties').open('a') as properties:
            properties.write('level-type=minecraft:flat\ngenerator-settings='+json.dumps(settings)+'\n')
    print('Validation evidence:',base,flush=True)
    with (base/'server.log').open('w') as stream:
        subprocess.run(command,cwd=base,env=env,stdin=subprocess.DEVNULL,stdout=stream,stderr=subprocess.STDOUT,check=True,timeout=args.timeout)
    d=json.loads(report.read_text())
    if d['seed']!=args.seed:raise RuntimeError('Seed mismatch')
    print('Report:',report,flush=True)
    for name,row in d['biomes'].items():print(name,row.get('found'),row.get('position'),row.get('canopy_survey',{}),flush=True)

if __name__=='__main__':main()
