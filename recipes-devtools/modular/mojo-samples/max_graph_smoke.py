# Checks that the MAX Python API subpackages python3-max declares RDEPENDS for
# are actually importable. meta-mojo's oeqa runtime test runs this, and it ships
# on mojo-image so the same check can be repeated by hand:
#
#     python3 /usr/share/mojo/samples/max_graph_smoke.py
#
# Only max, max.graph and max.nn are checked. max.pipelines and max.serve are on
# disk but deliberately not importable: they need the wheel's "serve" and
# "benchmark" pip extras, which python3-max does not satisfy. See the comment in
# python3-max_26.5.0.bb.
#
# max.graph is the interesting one. It does "from mojo.paths import (...)", a
# pure-Python dependency satisfied by python3-mojo, which is not derivable from
# any SONAME and was missing until on-target testing caught it.

import sys

MODULES = ("max", "max.graph", "max.nn")


def main() -> int:
    failures = []

    for name in MODULES:
        try:
            __import__(name)
        except Exception as exc:
            failures.append("%s: %s: %s" % (name, type(exc).__name__, exc))
        else:
            print("ok: import %s" % name)

    if failures:
        for failure in failures:
            print("FAIL: %s" % failure, file=sys.stderr)
        return 1

    print("all %d MAX imports succeeded" % len(MODULES))
    return 0


if __name__ == "__main__":
    sys.exit(main())
