"""Require matching successful live assertions from two completed Minecraft runs."""
import collections
import json
from pathlib import Path
import sys


def compare(first, second):
    reports = []
    for directory in (Path(first), Path(second)):
        report = json.loads((directory / 'summary.json').read_text())
        mechanics = json.loads((directory / 'mechanics.json').read_text())
        if report['status'] != 'PASS' or report['failures'] or not mechanics.get('ok'):
            raise SystemExit(f'Failed run: {directory}')
        reports.append(report)
    names = [collections.Counter(r['assertions']) for r in reports]
    if names[0] != names[1]:
        raise SystemExit(f'Assertion mismatch: first only={names[0] - names[1]}; second only={names[1] - names[0]}')
    print(f"PASS: {reports[0]['checks']} matching live checks on Minecraft "
          f"{reports[0]['minecraft']} and {reports[1]['minecraft']}; both mechanics suites passed")


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('Usage: python3 tools/compare_climbing_live.py FIRST_RUN SECOND_RUN')
    compare(*sys.argv[1:])
