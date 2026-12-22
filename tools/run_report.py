"""One run of the game, measured: reads what the game's recorder wrote and prints one report (Termites 2.0, Phase 9).

    python tools/run_report.py report <folder> [<folder of a second run>]     the report (two runs side by side)
    python tools/run_report.py record <scene> [--seed N] [--viewers N] -- <command>
                                                                              runs the command with the recorder on,
                                                                              then prints its report
    python tools/run_report.py ids                                            what this copy's build and assets are called
    python tools/run_report.py selftest                                       the sums, checked against known answers

A folder holds server.jsonl and client.jsonl (either may be missing: the report says so). One JSON object a line:

    {"k":"head","v":1,"side":"server","scene":..,"seed":..,"viewers":..,"build":..,"assets":..,"world":..,"machine":{..}}
    {"k":"t","at":<first tick>,"work":[ns,..],"gap":[ns,..]}      a tick's own work; from one tick's start to the next's
    {"k":"f","at":<ns since the head>,"draw":[ns,..],"gap":[ns,..]}  a frame's drawing; from one frame's start to the next's
    {"k":"c","at":<tick>,"colony":<id>,"n":{"workers":12,..}}     a colony's numbers
    {"k":"e","at":<tick>,"what":"raid"}                           something happened
    {"k":"end","at":<tick>,"count":<ticks or frames written>,"own":<ns the recorder itself took>}

The rules: every time is in nanoseconds in the file and milliseconds in the report. A percentile is one that was really
measured (nearest rank), never one worked out between two. Too few samples and it is not given. Nothing missing is
guessed: it is listed under MISSING. The same files always give the same report, letter for letter.
"""
import hashlib
import json
import math
import os
import subprocess
import sys
import tempfile
from pathlib import Path

VERSION = 1
SETTLE = 600            # ticks left out at the start (Astra's Performance.md: 600 to settle, then 2,400 measured)
TICK_LIMIT = 50.0       # ms: what a tick may take before the world falls behind
FRAME_60, FRAME_30 = 1000 / 60, 1000 / 30
NEAR_SPIKE = 40         # ticks round a slow one in which an event is named with it
NEEDED = {50: 1, 95: 20, 99: 100}       # samples below which a percentile is not given
SHAKY = {50: 20, 95: 200, 99: 1000}     # samples below which it is marked with "?"


def percentile(ordered, p):
    """The nearest-rank percentile of sorted samples, or None with too few."""
    if len(ordered) < NEEDED[p]:
        return None
    return ordered[max(0, math.ceil(p / 100 * len(ordered)) - 1)]


def longest_row(values, limit):
    best = row = 0
    for v in values:
        row = row + 1 if v > limit else 0
        best = max(best, row)
    return best


class Side:
    """One file. Whatever is wrong with it is a line in `missing`, never an exception."""

    def __init__(self, path, side):
        self.side, self.missing = side, []
        self.head, self.end = None, None
        self.series = {'work': [], 'gap': [], 'draw': []}   # (tick or None, ms)
        self.events, self.colonies = [], {}
        self.there = path.is_file()
        if not self.there:
            self.missing.append(f'{side}: no {path.name}')
            return
        following, written = None, 0
        for number, line in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
            try:
                row = json.loads(line)
                kind = row['k']
                if kind == 'head':
                    self.head = row
                elif kind == 't':
                    if following is not None and row['at'] != following:
                        self.missing.append(f'{side}: ticks {following} to {row["at"] - 1} were not recorded')
                    if len(row['work']) != len(row['gap']):
                        self.missing.append(f'{side}: line {number} has {len(row["work"])} works but {len(row["gap"])} gaps')
                    for name in ('work', 'gap'):
                        self.series[name] += [(row['at'] + i, ns / 1e6) for i, ns in enumerate(row[name])]
                    following = row['at'] + len(row['work'])
                    written += len(row['work'])
                elif kind == 'f':
                    for name in ('draw', 'gap'):
                        self.series[name] += [(None, ns / 1e6) for ns in row[name]]
                    written += len(row['draw'])
                elif kind == 'c':
                    self.colonies.setdefault(row['colony'], []).append((row['at'], row['n']))
                elif kind == 'e':
                    self.events.append((row['at'], row['what']))
                elif kind == 'end':
                    self.end = row
                else:
                    self.missing.append(f'{side}: line {number} is of an unknown kind "{kind}"')
            except (ValueError, KeyError, TypeError):
                self.missing.append(f'{side}: line {number} cannot be read')
        if self.head is None:
            self.missing.append(f'{side}: no head line, so what was measured is unknown')
        else:
            if self.head.get('v') != VERSION:
                self.missing.append(f'{side}: written in version {self.head.get("v")}, this reads {VERSION}')
            for name in ('scene', 'seed', 'viewers', 'build', 'assets', 'world', 'machine'):
                if self.head.get(name) in (None, '', {}):
                    self.missing.append(f'{side}: {name} not given')
        if self.end is None:
            self.missing.append(f'{side}: no end line, so the run was cut off')
        elif self.end.get('count') != written:
            self.missing.append(f'{side}: {self.end.get("count")} were measured but {written} are in the file')


def settled(series, settle):
    """The samples after the settling ticks (a frame has no tick: all are kept, as the client starts its file settled)."""
    ticks = [t for t, _ in series if t is not None]
    first = min(ticks) + settle if ticks else None
    return [(t, v) for t, v in series if t is None or t >= first]


def say(value, samples, p=None):
    if value is None:
        return 'too few'
    return f'{value:.2f}' + ('?' if p and samples < SHAKY[p] else '')


def timing(series, limits):
    values = [v for _, v in series]
    ordered, n = sorted(values), len(values)
    row = [str(n)] + [say(percentile(ordered, p), n, p) for p in (50, 95, 99)] + [say(ordered[-1] if n else None, n)]
    for limit in limits:
        row.append(f'{100 * sum(v > limit for v in values) / n:.1f}%' if n else 'too few')
    return row + [str(longest_row(values, limits[0])) if n else 'too few']


def table(head, rows):
    wide = [max(len(r[i]) for r in [head] + rows) for i in range(len(head))]
    out = ['  '.join(c.ljust(w) if i == 0 else c.rjust(w) for i, (c, w) in enumerate(zip(r, wide))).rstrip() for r in [head] + rows]
    return [out[0], '  '.join('-' * w for w in wide)] + out[1:]


def report(folder, settle=SETTLE):
    """The report of one run as lines."""
    folder = Path(folder)
    server, client = Side(folder / 'server.jsonl', 'server'), Side(folder / 'client.jsonl', 'client')
    missing = server.missing + client.missing
    head = server.head or client.head or {}
    if server.head and client.head:
        for name in ('scene', 'seed', 'build', 'assets'):
            told = server.head.get(name), client.head.get(name)
            if None not in told and told[0] != told[1]:
                missing.append(f'both: the two files do not agree on the {name}')
    out = [f'RUN      {head.get("scene", "unknown")}   seed {head.get("seed", "unknown")}   viewers {head.get("viewers", "unknown")}   world {head.get("world", "unknown")}',
           f'BUILD    {head.get("build", "unknown")}', f'ASSETS   {head.get("assets", "unknown")}',
           'MACHINE  ' + (', '.join(f'{k} {v}' for k, v in sorted((head.get('machine') or {}).items())) or 'unknown'), '']
    if server.there:
        work, gap = settled(server.series['work'], settle), settled(server.series['gap'], settle)
        if not work:
            missing.append(f'server: nothing left after the first {settle} ticks')
        out += [f'SERVER (milliseconds; the first {settle} ticks left out)']
        out += table(['', 'samples', 'median', 'p95', 'p99', 'worst', 'over 50', 'most in a row'],
                     [['a tick\'s work'] + timing(work, [TICK_LIMIT]), ['tick to tick'] + timing(gap, [TICK_LIMIT * 1.02])])
        if gap:
            out.append(f'ticks a second: {1000 * len(gap) / sum(v for _, v in gap):.2f}')
        out.append('')
        if work:
            out.append('The three slowest ticks:')
            for t, v in sorted(work, key=lambda s: (-s[1], s[0]))[:3]:
                near = sorted({w for at, w in server.events if abs(at - t) <= NEAR_SPIKE})
                out.append(f'  tick {t}: {v:.2f} ms, ' + (', '.join(near) if near else 'no event near it'))
            out.append('')
    if client.there:
        draw, gap = client.series['draw'], client.series['gap']
        if not draw:
            missing.append('client: no frames')
        out += ['PLAYER\'S SCREEN (milliseconds)']
        out += table(['', 'samples', 'median', 'p95', 'p99', 'worst', 'over 16.7', 'over 33.3', 'most in a row'],
                     [['whole frame'] + timing(gap, [FRAME_60, FRAME_30]), ['drawing only'] + timing(draw, [FRAME_60, FRAME_30])])
        out.append('')
    for colony, rows in sorted(server.colonies.items()):
        (t0, first), (t1, last) = rows[0], rows[-1]
        days = (t1 - t0) / 24000
        out.append(f'COLONY {colony}, ticks {t0} to {t1} ({days:.1f} days)')
        lines = []
        for name in sorted(set(first) | set(last)):
            values = [n[name] for _, n in rows if name in n]
            a, b = first.get(name), last.get(name)
            rate = f'{(b - a) / days:+.1f}' if a is not None and b is not None and days >= 1 else 'under a day'
            lines.append([name, 'none' if a is None else f'{a:g}', 'none' if b is None else f'{b:g}', f'{min(values):g}', f'{max(values):g}', rate])
        out += table(['', 'first', 'last', 'least', 'most', 'a day'], lines) + ['']
    if server.there and not server.colonies:
        missing.append('server: no colony numbers')
    for side in (server, client):
        if side.end and side.end.get('own') is not None and side.end.get('count'):
            out.append(f'The recorder itself took {side.end["own"] / side.end["count"] / 1e6:.4f} ms a {"tick" if side is server else "frame"} ({side.side}).')
    out += ['', 'COMPLETE: nothing is missing.' if not missing else 'INCOMPLETE. MISSING:'] + [f'  {m}' for m in missing]
    out.append('"?" is a figure from few samples; "too few" is not given at all.')
    return out


def side_by_side(one, two):
    wide = max(len(line) for line in one)
    rows = max(len(one), len(two))
    one, two = one + [''] * (rows - len(one)), two + [''] * (rows - len(two))
    return [f'{a.ljust(wide)}  |  {b}'.rstrip() for a, b in zip(one, two)]


def manifest(root, wanted):
    """A name for a set of files that changes with any of them: line ends made one, as git may change them."""
    whole, count = hashlib.sha256(), 0
    for f in sorted((p for p in Path(root).glob('*/src/main/**/*') if p.is_file()), key=lambda p: p.relative_to(root).as_posix()):
        name = f.relative_to(root).as_posix()
        if wanted(name):
            data = f.read_bytes()
            if b'\0' not in data[:8000]:
                data = data.replace(b'\r\n', b'\n')
            whole.update(f'{hashlib.sha256(data).hexdigest()}  {name}\n'.encode())
            count += 1
    return whole.hexdigest()[:12], count


def ids(root):
    code, n = manifest(root, lambda name: '/resources/assets/' not in name)
    art, m = manifest(root, lambda name: '/resources/assets/' in name)
    try:
        at = subprocess.run(['git', '-C', str(root), 'rev-parse', '--short=9', 'HEAD'], capture_output=True, text=True).stdout.strip()
    except OSError:
        at = ''
    return f'{code} ({n} files' + (f', on commit {at})' if at else ')'), f'{art} ({m} files)'


def selftest():
    import unittest

    class Sums(unittest.TestCase):
        def run_of(self, server=None, client=None, settle=0):
            with tempfile.TemporaryDirectory() as d:
                for name, rows in (('server', server), ('client', client)):
                    if rows is not None:
                        Path(d, name + '.jsonl').write_text('\n'.join(r if isinstance(r, str) else json.dumps(r) for r in rows), encoding='utf-8')
                return '\n'.join(report(d, settle))

        HEAD = {'k': 'head', 'v': 1, 'scene': 'made up', 'seed': 7, 'viewers': 1, 'build': 'b', 'assets': 'a', 'world': 'test', 'machine': {'cores': 1}}

        def server(self, ms, **more):
            ns = [int(v * 1e6) for v in ms]
            return [dict(self.HEAD, side='server'), {'k': 't', 'at': 0, 'work': ns, 'gap': [50_000_000] * len(ns)},
                    {'k': 'c', 'at': 0, 'colony': 'x', 'n': {'workers': 12}}, {'k': 'c', 'at': 48000, 'colony': 'x', 'n': {'workers': 26}},
                    {'k': 'end', 'at': len(ns), 'count': len(ns), 'own': 1000 * len(ns)}]

        def test_percentiles_known(self):
            v = [float(i) for i in range(1, 101)]
            self.assertEqual([percentile(v, p) for p in (50, 95, 99)], [50, 95, 99])
            self.assertEqual(percentile([1.0, 2.0, 3.0], 50), 2.0)

        def test_too_few_is_not_given(self):
            self.assertIsNone(percentile([1.0] * 19, 95))
            self.assertIsNone(percentile([1.0] * 99, 99))
            self.assertIn('too few', self.run_of(self.server([1.0] * 10)))

        def test_an_average_would_hide_this(self):
            text = self.run_of(self.server([1.0] * 940 + [60.0] * 60))
            row = next(x for x in text.splitlines() if x.startswith("a tick's work")).split()
            self.assertEqual(row[3:], ['1000', '1.00', '60.00', '60.00', '60.00', '6.0%', '60'])

        def test_settling_ticks_left_out(self):
            text = self.run_of(self.server([900.0] * 600 + [2.0] * 200), settle=600)
            self.assertNotIn('900.00', text)

        def test_spike_named_with_its_event(self):
            rows = self.server([1.0] * 500 + [80.0] + [1.0] * 499)
            rows.insert(2, {'k': 'e', 'at': 480, 'what': 'raid'})
            self.assertIn('tick 500: 80.00 ms, raid', self.run_of(rows))

        def test_growth_a_day(self):
            self.assertRegex(self.run_of(self.server([1.0] * 100)), r'workers\s+12\s+26\s+12\s+26\s+\+7\.0')

        def test_missing_is_said(self):
            text = self.run_of(self.server([1.0] * 100)[:-1])
            self.assertIn('INCOMPLETE', text)
            self.assertIn('the run was cut off', text)
            self.assertIn('no client.jsonl', text)
            rows = self.server([1.0] * 100)
            del rows[0]['build']
            rows[1:2] = [rows[1], {'k': 't', 'at': 150, 'work': [1], 'gap': [1]}, '{"k":"t","at":']
            text = self.run_of(rows)
            for said in ('build not given', 'ticks 100 to 149 were not recorded', 'line 4 cannot be read', '100 were measured but 101 are in the file'):
                self.assertIn(said, text)

        def test_frame_and_drawing_apart(self):
            n = 2000
            client = [dict(self.HEAD, side='client'), {'k': 'f', 'at': 0, 'draw': [4_000_000] * n, 'gap': [20_000_000] * n}, {'k': 'end', 'at': 1, 'count': n, 'own': 0}]
            text = self.run_of(self.server([1.0] * 2000), client)
            self.assertRegex(text, r'whole frame\s+2000\s+20\.00\s+20\.00\s+20\.00\s+20\.00\s+100\.0%\s+0\.0%')
            self.assertRegex(text, r'drawing only\s+2000\s+4\.00')
            self.assertIn('COMPLETE: nothing is missing.', text)

        def test_same_files_same_report(self):
            self.assertEqual(self.run_of(self.server([1.0, 3.0] * 100)), self.run_of(self.server([1.0, 3.0] * 100)))

    result = unittest.TextTestRunner(verbosity=1).run(unittest.defaultTestLoader.loadTestsFromTestCase(Sums))
    return 0 if result.wasSuccessful() else 1


def main(args):
    if args[:1] == ['selftest']:
        return selftest()
    if args[:1] == ['ids']:
        print('build  %s\nassets %s' % ids(Path.cwd()))
        return 0
    if args[:1] == ['report'] and len(args) in (2, 3):
        runs = [report(a) for a in args[1:]]
        print('\n'.join(runs[0] if len(runs) == 1 else side_by_side(*runs)))
        return 0
    if args[:1] == ['record'] and '--' in args:
        cut = args.index('--')
        mine, command = args[1:cut], args[cut + 1:]
        given = dict(zip(mine[1::2], mine[2::2]))
        if not mine or not command or set(given) - {'--seed', '--viewers'}:
            print(__doc__)
            return 2
        folder = Path('build', 'recorded', mine[0]).resolve()
        if folder.exists():
            print(f'{folder} is already there: give the scene another name, so no run is written over.')
            return 2
        folder.mkdir(parents=True)
        build, assets = ids(Path.cwd())
        env = dict(os.environ, ANTCOLONIES_RECORD=str(folder), ANTCOLONIES_RECORD_SCENE=mine[0], ANTCOLONIES_RECORD_BUILD=build, ANTCOLONIES_RECORD_ASSETS=assets)
        for flag, name in (('--seed', 'SEED'), ('--viewers', 'VIEWERS')):
            if flag in given:
                env['ANTCOLONIES_RECORD_' + name] = given[flag]
        code = subprocess.run(command, env=env, shell=os.name == 'nt').returncode
        text = '\n'.join(report(folder)) + f'\n\nThe command ended with {code}.\n'
        (folder / 'report.txt').write_text(text, encoding='utf-8')
        print(text)
        return code
    print(__doc__)
    return 2


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    sys.exit(main(sys.argv[1:]))
