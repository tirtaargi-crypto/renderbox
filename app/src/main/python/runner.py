import os, runpy, sys

def run(script, out):
    os.environ["OUT"] = out
    folder = os.path.dirname(script)
    os.chdir(folder)
    sys.path.insert(0, folder)
    before = set(sys.modules)
    try:
        runpy.run_path(script, run_name="__main__")
    finally:
        sys.path.remove(folder)
        for name in set(sys.modules) - before:
            if (getattr(sys.modules[name], "__file__", None) or "").startswith(folder + os.sep):
                del sys.modules[name]
    return len([f for f in os.listdir(out) if f.endswith(".png")])
