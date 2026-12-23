"""Turns Astra's branch into one commit that git can join with master (docs/reviews/joining-termites-2-rehearsal.md).

Astra's branch started from a snapshot, so it shares no history with master, lacks many of master's notes and tools, and
has Windows line endings in about 3,900 files. The commit made here has none of that: its files are the starting
commit's, with only `framework` and `savanna` taken from Astra's branch and the line endings turned back. Its parent is
the starting commit, so `git merge <the printed commit>` is an ordinary three-way join.

    python tools/join_termites.py 63128a5fe <Astra's commit>

It prints the new commit. Nothing is checked out and no branch moves.
"""
import hashlib
import os
import subprocess
import sys
import tempfile

FOLDERS = ("framework", "savanna")


def git(*args, data=None, env=None):
    done = subprocess.run(["git", *args], input=data, capture_output=True, env=env)
    if done.returncode:
        sys.exit(done.stderr.decode())
    return done.stdout


def files(commit):
    found = {}
    for line in git("ls-tree", "-r", "-z", commit, "--", *FOLDERS).split(b"\0"):
        if line:
            about, path = line.split(b"\t")
            mode, _, blob = about.split()
            found[path] = (mode, blob)
    return found


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    start, theirs = sys.argv[1:]
    before, after = files(start), files(theirs)
    changed = sorted(path for path in after if after[path] != before.get(path))
    out = git("cat-file", "--batch", data=b"\n".join(after[path][1] for path in changed))
    lines, at = [], 0
    for path in changed:
        end = out.index(b"\n", at)
        size = int(out[at:end].split()[2])
        body = out[end + 1:end + 1 + size]
        at = end + 2 + size
        mode, blob = after[path]
        if b"\0" not in body[:8000] and b"\r\n" in body:
            body = body.replace(b"\r\n", b"\n")
            blob = hashlib.sha1(b"blob %d\0" % len(body) + body).hexdigest().encode()
            # Most files only changed their line endings: git has those already, and one git per file is slow.
            if (mode, blob) != before.get(path):
                git("hash-object", "-w", "--stdin", "--no-filters", data=body)
        if (mode, blob) != before.get(path):
            lines.append(mode + b" " + blob + b"\t" + path)
    gone = [b"0 " + b"0" * 40 + b"\t" + path for path in before if path not in after]
    with tempfile.TemporaryDirectory() as folder:
        env = dict(os.environ, GIT_INDEX_FILE=os.path.join(folder, "index"))
        git("read-tree", start, env=env)
        git("update-index", "-z", "--index-info", data=b"\0".join(lines + gone) + b"\0", env=env)
        tree = git("write-tree", env=env).strip().decode()
    named = git("rev-parse", "--short", theirs).strip().decode()
    print(git("commit-tree", tree, "-p", start, "-m",
              "Termites 2.0 as one commit: framework and savanna of Astra's branch at " + named).decode().strip())
    print(len(lines), "files changed or new,", len(gone), "gone", file=sys.stderr)


main()
