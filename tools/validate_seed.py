#!/usr/bin/env python3
"""Run the configured NeoForge server validator in a new disposable world per seed.
Never overwrites development worlds or properties. See validate_seed.sh.
"""
import argparse
import json
import os
from pathlib import Path
import subprocess
import time

ROOT=Path(__file__).resolve().parents[1]

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('seed',type=int);p.add_argument('biomes');p.add_argument('radius',type=int,nargs='?',default=2)
    p.add_argument('search_radius',type=int,nargs='?',default=24000)
    p.add_argument('--define',action='append',default=[],metavar='KEY=VALUE',help='Extra JVM system property for controlled comparisons (repeatable)')
    p.add_argument('--resources',type=Path,help='Disposable processed resource tree for controlled before/after comparisons')
    p.add_argument('--leylines',action='store_true',help='Also survey vegetation on and off a leyline near a forested node');p.add_argument('--deepwheat',action='store_true',help='Also count natural deepwheat and grow test crops');p.add_argument('--crust',action='store_true',help='Also check the Overworld Crustglass floor and Crustglass-hole cave landings');p.add_argument('--structures',action='store_true',help='Also find, generate and check the phase 5 structures');p.add_argument('--surface-census',action='store_true',help='Report surface biome shares and land flatness (climate only, no chunks)');p.add_argument('--census-radius',type=int,default=4096);p.add_argument('--stream-at',help='x,z for the streams check');p.add_argument('--terrain-map',help='centreX,centreZ,size,step: write a shaded height map PNG and slope statistics');p.add_argument('--skip-build',action='store_true');p.add_argument('--heap',default='4G',help='Server heap; --structures keeps every checked chunk loaded and needs 8G');p.add_argument('--label',default='phases')
    args=p.parse_args()
    env=dict(os.environ);env.setdefault('JAVA_HOME','/home/lucas/.local/jdks/temurin-25')
    env['PATH']=env['JAVA_HOME']+'/bin:'+env['PATH']
    base=ROOT/'run/validation'/(args.label+'_'+str(args.seed)+'_'+time.strftime('%Y%m%dT%H%M%SZ',time.gmtime()))
    base.mkdir(parents=True,exist_ok=False)
    if not args.skip_build:
        with (base/'build.log').open('w') as stream:
            subprocess.run([str(ROOT/'gradlew'),'prepareWorldgenBenchmark','--console=plain'],cwd=ROOT,env=env,stdout=stream,stderr=subprocess.STDOUT,check=True)
    command=json.loads((ROOT/'build/worldgen-benchmark-command.json').read_text())
    command[0]=env['JAVA_HOME']+'/bin/java'
    split=next(i for i,v in enumerate(command) if v in ('-cp','-classpath','--class-path','-jar'))
    report=base/'result.json'
    flags=['-Xms1G','-Xmx'+args.heap,'-XX:ActiveProcessorCount=4','-Dagartha.benchmark=',f'-Dagartha.validate={args.biomes}',f'-Dagartha.validate.radius={args.radius}',
       f'-Dagartha.validate.search_radius={args.search_radius}','-Dagartha.validate.stop=true','-Dagartha.validate.discard=true',f'-Dagartha.validate.out={report}']
    if args.leylines: flags.append('-Dagartha.validate.leylines=true')
    if args.deepwheat: flags.append('-Dagartha.validate.deepwheat=true')
    if args.crust: flags.append('-Dagartha.validate.crust=true')
    if args.structures: flags.append('-Dagartha.validate.structures=true')
    if args.surface_census: flags += ['-Dagartha.validate.surface_census=true',f'-Dagartha.validate.census_radius={args.census_radius}']
    if args.stream_at: flags.append(f'-Dagartha.validate.stream_at={args.stream_at}')
    flags += [f'-D{d}' for d in args.define]
    if args.terrain_map: flags.append(f'-Dagartha.validate.terrain_map={args.terrain_map}')
    if args.resources:
        flags.append('-Dfml.modFolders=agartha%%'+str(ROOT/'build/classes/java/main')+':agartha%%'+str(args.resources.resolve()))
    command[split:split]=flags
    (base/'command.json').write_text(json.dumps(command,indent=2))
    (base/'eula.txt').write_text('eula=true\n')
    (base/'server.properties').write_text(f'level-seed={args.seed}\nlevel-name=world\nonline-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nview-distance=2\nsimulation-distance=2\nmax-tick-time=-1\n')
    print('Validation evidence:',base,flush=True)
    with (base/'server.log').open('w') as stream:
        subprocess.run(command,cwd=base,env=env,stdin=subprocess.DEVNULL,stdout=stream,stderr=subprocess.STDOUT,check=True)
    d=json.loads(report.read_text())
    if args.biomes == 'climbing':
        if not d.get('ok'): raise RuntimeError(f"Climbing validation failed: {d.get('error')}")
        print('Report:',report,flush=True)
        return
    if d['seed']!=args.seed:raise RuntimeError('Seed mismatch')
    print('Report:',report,flush=True)
    if 'surface_census' in d: print(json.dumps(d['surface_census'],indent=1),flush=True)
    for name,row in d['biomes'].items():print(name,row.get('found'),row.get('position'),row.get('canopy_survey',{}),flush=True)

if __name__=='__main__':main()
