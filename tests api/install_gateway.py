"""Opt-in, idempotent entrypoint integration. Never touches keys or database."""
import ast
import os
from pathlib import Path
import re
import tempfile

MARK = "# LUNNA_GATEWAY_DISPATCH_V1"

def integrate(source: str) -> str:
    if MARK in source:
        return source
    tree = ast.parse(source)
    mains = [n for n in tree.body if isinstance(n, ast.If) and isinstance(n.test, ast.Compare)
             and isinstance(n.test.left, ast.Name) and n.test.left.id == "__name__"
             and len(n.test.ops) == 1 and isinstance(n.test.ops[0], ast.Eq)
             and len(n.test.comparators) == 1 and isinstance(n.test.comparators[0], ast.Constant)
             and n.test.comparators[0].value == "__main__"]
    if len(mains) != 1:
        raise ValueError("Expected exactly one legacy __main__ guard; no changes made.")
    main = mains[0]
    if not main.body or main.body[0].lineno <= main.lineno:
        raise ValueError("Unsupported legacy entrypoint layout; no changes made.")
    lines = source.splitlines(keepends=True)
    first = main.body[0].lineno - 1
    indent = re.match(r"[ \t]+", lines[first])
    if not indent:
        raise ValueError("Unsupported indentation")
    i = indent.group(0)
    n = "\r\n" if "\r\n" in source else "\n"
    injected = [MARK, "import sys as _lunna_sys", "if _lunna_sys.argv[1:2] == ['--v3']:",
                "    del _lunna_sys.argv[1]", "    from gateway_server import main as _lunna_main",
                "    _lunna_main()", "    raise SystemExit(0)"]
    result = "".join(lines[:first]) + "".join(i + l + n for l in injected) + "".join(lines[first:])
    ast.parse(result)
    return result

def install(target: Path):
    raw = target.read_bytes()
    bom = raw.startswith(b"\xef\xbb\xbf")
    encoding = "utf-8-sig" if bom else "utf-8"
    source = raw.decode(encoding)
    result = integrate(source)
    if result == source:
        print("Gateway entrypoint already installed.")
        return
    fd, name = tempfile.mkstemp(dir=target.parent, prefix=".gateway-install-")
    try:
        with os.fdopen(fd, "wb") as f:
            f.write(result.encode(encoding))
        os.replace(name, target)
    finally:
        if os.path.exists(name):
            os.unlink(name)
    print("Installed --v3 switch. Existing checkout entrypoint preserved.")

if __name__ == "__main__":
    install(Path(__file__).resolve().with_name("server.py"))
