"""Remove the old working copies (git worktrees) that Claude sessions leave behind.

Why (the user, 2026-12-05): 68 copies in .claude/worktrees filled the disk (67 GB, about
1 GB each: game films, build output, test runs) and a new session could not start.

A copy is removed only when all of these hold:
- it is under .claude/worktrees (never C:/Ant Mod itself, never neon-studio);
- nothing in it is unsaved: no changed tracked file (tools/test-times.txt excepted: the
  test scripts rewrite it on every run) and no new file that git does not ignore;
- its commit is on GitHub (an origin branch holds it);
- its last commit or checkout is older than --hours (default 24);
- it is not named in --keep (copies an open session still works in: Claude reads the
  session list and names them).
What goes with a copy: only files git ignores (films, build output, test worlds). The
branch stays, and so does everything on GitHub.

Usage (from anywhere in the repository):
  python tools/clean_copies.py                 # free space, and which copies would go and why the rest stay
  python tools/clean_copies.py --go            # remove them
  python tools/clean_copies.py --keep a,b      # never touch these copies (folder names)
  python tools/clean_copies.py --hours 6       # also take copies untouched for 6 hours
"""

import argparse
import os
import shutil
import stat
import subprocess
import sys
import time
from pathlib import Path

THROWAWAY = {"tools/test-times.txt"}
LOW_GB = 20  # under this much free space, say so loudly


def git(*args, cwd=None, check=True):
    out = subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True,
                         encoding="utf-8", errors="replace")
    if check and out.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)}: {out.stderr.strip()}")
    return out


def main_root():
    common = Path(git("rev-parse", "--path-format=absolute", "--git-common-dir").stdout.strip())
    return common.parent


def free_gb(path):
    return shutil.disk_usage(path).free / 1e9


def copies(root):
    """Every worktree under .claude/worktrees: (path, head)."""
    found, path, head = [], None, None
    for line in git("worktree", "list", "--porcelain", cwd=root).stdout.splitlines() + [""]:
        if line.startswith("worktree "):
            path = Path(line[len("worktree "):])
        elif line.startswith("HEAD "):
            head = line[len("HEAD "):]
        elif not line and path is not None:
            if (root / ".claude" / "worktrees") in path.parents:
                found.append((path, head))
            path, head = None, None
    return found


def last_used(path):
    """When the copy last had a commit or a checkout: its git folder's HEAD and log."""
    gitdir = Path(git("rev-parse", "--path-format=absolute", "--git-dir", cwd=path).stdout.strip())
    times = [p.stat().st_mtime for p in (gitdir / "HEAD", gitdir / "logs" / "HEAD") if p.exists()]
    return max(times) if times else 0.0


def why_kept(path, head, keep, hours):
    """None if the copy can go, else the reason it stays."""
    if path.name in keep:
        return "named in --keep"
    if not path.exists():
        return "folder missing (git worktree prune clears it)"
    changed, loose = [], []
    for line in git("status", "--porcelain", cwd=path).stdout.splitlines():
        name = line[3:].strip().strip('"')
        if line.startswith("??"):
            loose.append(name)
        elif name not in THROWAWAY:
            changed.append(name)
    if changed:
        return f"unsaved changes: {', '.join(changed[:4])}{' ...' if len(changed) > 4 else ''}"
    if loose:
        return f"new files git does not ignore: {', '.join(loose[:4])}{' ...' if len(loose) > 4 else ''}"
    if not git("branch", "-r", "--contains", head, cwd=path, check=False).stdout.strip():
        return "its commit is not on GitHub"
    age = (time.time() - last_used(path)) / 3600
    if age < hours:
        return f"used {age:.0f} h ago (under {hours} h)"
    return None


def force_delete(path):
    """Delete a folder git could not remove (long paths, read-only files)."""
    def unlock(func, p, _exc):
        os.chmod(p, stat.S_IWRITE)
        func(p)
    target = str(path)
    if os.name == "nt" and not target.startswith("\\\\?\\"):
        target = "\\\\?\\" + os.path.abspath(target)
    shutil.rmtree(target, onexc=unlock)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--go", action="store_true", help="remove the copies (without it, only list them)")
    ap.add_argument("--keep", default="", help="folder names never to touch, comma-separated")
    ap.add_argument("--hours", type=float, default=24, help="keep copies used more recently than this")
    args = ap.parse_args()
    keep = {k.strip() for k in args.keep.split(",") if k.strip()}

    root = main_root()
    before = free_gb(root)
    print(f"Free space: {before:.1f} GB" + ("   (LOW: clean up before starting a session in its own copy)" if before < LOW_GB else ""))
    if git("fetch", "-q", "origin", cwd=root, check=False).returncode != 0:
        print("(could not reach GitHub: judging from the last fetch)")

    go, stay = [], []
    for path, head in copies(root):
        reason = why_kept(path, head, keep, args.hours)
        (stay if reason else go).append((path, reason))

    print(f"\n{len(stay)} copies stay:")
    for path, reason in stay:
        print(f"  {path.name}: {reason}")
    print(f"\n{len(go)} copies {'go' if args.go else 'would go (run again with --go)'}:")
    for path, _ in go:
        print(f"  {path.name}")
    if not args.go:
        return 0

    failed = []
    for path, _ in go:
        if git("worktree", "remove", "--force", str(path), cwd=root, check=False).returncode != 0:
            try:
                force_delete(path)
            except OSError as e:
                failed.append(f"{path.name}: {e}")
    git("worktree", "prune", cwd=root, check=False)
    after = free_gb(root)
    print(f"\nRemoved {len(go) - len(failed)}; free space {before:.1f} -> {after:.1f} GB (+{after - before:.1f}).")
    for line in failed:
        print(f"  could not remove {line} (a game or test server still open in it?)")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
