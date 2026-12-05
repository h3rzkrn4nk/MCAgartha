#!/usr/bin/env python3
"""Keep Agartha biome feature lists in one global order compatible with vanilla.

Minecraft builds one per-step feature order for every biome a chunk generator can
produce and refuses to load ("Feature order cycle found") if two biomes list shared
features in contradicting orders. Vanilla biomes mixed into the Agartha dimension
bring vanilla's own order with them, so Agartha lists must agree with it.

The global order starts from the (acyclic) order of all vanilla overworld biomes,
then adds each Agartha list's consecutive pairs unless a pair contradicts what is
already known. Each Agartha list is then stably re-sorted by that order; lists that
were already consistent keep their order.

  feature_order.py --check   report cycles and lists that would change (no writes)
  feature_order.py --write   rewrite only the Agartha biome lists that need reordering
"""
import argparse, collections, heapq, json, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/agartha'
JAR = ROOT / 'build/moddev/artifacts/neoforge-21.1.268-client-extra-aka-minecraft-resources.jar'  # Minecraft 1.21.1's data
NON_OVERWORLD = {'nether_wastes', 'soul_sand_valley', 'crimson_forest', 'warped_forest', 'basalt_deltas',
                 'the_end', 'end_highlands', 'end_midlands', 'small_end_islands', 'end_barrens', 'the_void'}

def key(f): return f if isinstance(f, str) else json.dumps(f, sort_keys=True)

def load_lists():
    jar = zipfile.ZipFile(JAR)
    vanilla = {}
    for name in jar.namelist():
        if name.startswith('data/minecraft/worldgen/biome/') and name.endswith('.json'):
            b = name.rsplit('/', 1)[1][:-5]
            if b not in NON_OVERWORLD: vanilla['minecraft:' + b] = json.loads(jar.read(name))['features']
    dim = json.loads((DATA / 'dimension/agartha.json').read_text())
    used = {e['biome'] for e in dim['generator']['biome_source']['biomes']}
    agartha = {}
    for p in sorted((DATA / 'worldgen/biome').glob('*.json')):
        agartha['agartha:' + p.stem] = (p, json.loads(p.read_text()))
    return vanilla, agartha, used

def reaches(edges, a, b):
    seen, todo = {a}, [a]
    while todo:
        n = todo.pop()
        if n == b: return True
        for m in edges[n]:
            if m not in seen: seen.add(m); todo.append(m)
    return False

def global_order(step, vanilla, agartha_lists):
    edges = collections.defaultdict(set); nodes = {}
    def node(f):
        nodes.setdefault(f, len(nodes)); return f
    for fs in vanilla:
        fs = [key(f) for f in fs]
        for a, b in zip(fs, fs[1:]): edges[node(a)].add(node(b))
    dropped = []
    for fs in agartha_lists:
        fs = [key(f) for f in fs]
        for f in fs: node(f)
        for a, b in zip(fs, fs[1:]):
            if b in edges[a]: continue
            if reaches(edges, b, a): dropped.append((a, b)); continue
            edges[a].add(b)
    indeg = collections.Counter(m for n in edges for m in edges[n])
    ready = [(nodes[n], n) for n in nodes if indeg[n] == 0]; heapq.heapify(ready)
    rank = {}
    while ready:
        _, n = heapq.heappop(ready); rank[n] = len(rank)
        for m in edges[n]:
            indeg[m] -= 1
            if indeg[m] == 0: heapq.heappush(ready, (nodes[m], m))
    if len(rank) != len(nodes): raise SystemExit(f'step {step}: vanilla order itself is cyclic')
    return rank, dropped

def cycles(lists_by_biome):
    edges = collections.defaultdict(set)
    for steps in lists_by_biome.values():
        for s, fs in enumerate(steps):
            fs = [key(f) for f in fs]
            for a, b in zip(fs, fs[1:]): edges[(s, a)].add((s, b))
    state, found = {}, []
    def dfs(n, stack):
        state[n] = 1; stack.append(n)
        for m in edges[n]:
            if state.get(m) == 1: found.append(stack[stack.index(m):] + [m])
            elif m not in state: dfs(m, stack)
        state[n] = 2; stack.pop()
    sys.setrecursionlimit(100000)
    for n in list(edges):
        if n not in state: dfs(n, [])
    return found

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    g = ap.add_mutually_exclusive_group(required=True)
    g.add_argument('--check', action='store_true'); g.add_argument('--write', action='store_true')
    return reorder(ap.parse_args().write)

def reorder(write):
    """Report (and with write=True, fix) Agartha feature order; returns 1 if cycles remain."""
    vanilla, agartha, used = load_lists()
    steps = max(len(v) for v in vanilla.values())
    new = {}
    for b, (p, d) in agartha.items(): new[b] = [list(fs) for fs in d['features']]
    for s in range(steps):
        rank, dropped = global_order(s, [v[s] for v in vanilla.values() if s < len(v)],
                                     [new[b][s] for b in sorted(new) if s < len(new[b])])
        for a, b in dropped: print(f'step {s}: Agartha order {a} -> {b} contradicts vanilla; vanilla wins')
        for b in new:
            if s < len(new[b]): new[b][s] = sorted(new[b][s], key=lambda f: rank[key(f)])
    changed = [b for b in new if new[b] != agartha[b][1]['features']]
    dimension = {b: (vanilla[b] if b.startswith('minecraft:') else new[b]) for b in used}
    found = cycles(dimension)
    for c in found[:10]: print('CYCLE (step %d): %s' % (c[0][0], ' -> '.join(n[1] for n in c)))
    print(f'{len(changed)} Agartha biome lists need reordering; dimension biomes {len(used)}; '
          + ('CYCLES REMAIN' if found else 'no cycles after reordering'))
    for b in changed: print('  reorder', b)
    if write and not found:
        for b in changed:
            p, d = agartha[b]; d['features'] = new[b]
            p.write_text(json.dumps(d, indent=2) + '\n')
        print('wrote', len(changed))
    return 1 if found else 0

if __name__ == '__main__': sys.exit(main())
