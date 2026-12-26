#!/usr/bin/env python3
import subprocess


def run(*args):
    return subprocess.run(args, capture_output=True)


def has(stage, path):
    return run("git", "cat-file", "-e", f":{stage}:{path}").returncode == 0


def blob(stage, path):
    return run("git", "show", f":{stage}:{path}").stdout


files = run("git", "diff", "--name-only", "--diff-filter=U").stdout.decode().split()
report = []

for f in files:
    h1, h2, h3 = has(1, f), has(2, f), has(3, f)
    if h1 and h2 and h3:
        with open("/tmp/base", "wb") as fp:
            fp.write(blob(1, f))
        with open("/tmp/ours", "wb") as fp:
            fp.write(blob(2, f))
        with open("/tmp/theirs", "wb") as fp:
            fp.write(blob(3, f))
        run("git", "merge-file", "--union", "/tmp/ours", "/tmp/base", "/tmp/theirs")
        with open(f, "wb") as fp:
            fp.write(open("/tmp/ours", "rb").read())
        run("git", "add", f)
        report.append(f"union  {f}")
    elif (not h1) and h2 and h3:
        with open(f, "wb") as fp:
            fp.write(blob(3, f))
        run("git", "add", f)
        report.append(f"theirs {f} (add/add)")
    elif h2 and (not h3):
        run("git", "add", f)
        report.append(f"ours   {f} (theirs deleted)")
    elif h3 and (not h2):
        run("git", "checkout", "--theirs", "--", f)
        run("git", "add", f)
        report.append(f"theirs {f} (we deleted)")
    else:
        report.append(f"?????  {f} h1={h1} h2={h2} h3={h3}")

with open("MERGE-REPORT.txt", "w") as fp:
    fp.write("\n".join(report) + "\n")
print("\n".join(report))
