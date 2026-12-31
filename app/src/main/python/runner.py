import os, runpy, sys

def run(script, out):
    os.environ["OUT"] = out
    folder = os.path.dirname(script)
    os.chdir(folder)
    sys.path.insert(0, folder)
    try:
        runpy.run_path(script, run_name="__main__")
    finally:
        sys.path.remove(folder)
    return len([f for f in os.listdir(out) if f.endswith(".png")])
