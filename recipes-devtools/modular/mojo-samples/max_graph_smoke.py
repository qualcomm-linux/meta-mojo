# Copyright (c) 2026 Qualcomm Innovation Center, Inc. All rights reserved.
#
# SPDX-License-Identifier: MIT

# Checks that the MAX Python API works on target: that the subpackages
# python3-max declares RDEPENDS for are importable, and that a real graph can be
# constructed. meta-mojo's oeqa runtime test runs this, and it ships on
# mojo-image so the same checks can be repeated by hand:
#
#     python3 /usr/share/mojo/samples/max_graph_smoke.py
#
# Only max, max.graph and max.nn are imported. max.pipelines and max.serve are on
# disk but deliberately not importable: they need the wheel's "serve" and
# "benchmark" pip extras, which python3-max does not satisfy. See the comment
# in the python3-max recipe.
#
# The imports are worth checking in their own right, because two of the
# dependencies they need are pure-Python and so derivable from no SONAME: max.graph
# does "from mojo.paths import (...)" (python3-mojo) and max.nn imports cProfile
# (python3-profile). Both were missing until this ran on target.

import sys

MODULES = ("max", "max.graph", "max.nn")


def check_imports():
    """Import each subpackage. Returns a list of failure strings."""
    failures = []

    for name in MODULES:
        try:
            __import__(name)
        except Exception as exc:
            failures.append("import %s: %s: %s" % (name, type(exc).__name__, exc))
        else:
            print("ok: import %s" % name)

    return failures


def check_graph():
    """Build a tiny graph, which exercises more than an import does.

    Constructing a Graph initializes the MLIR context and the kernel library out
    of max-core, so this fails if the engine's shared libraries or the Mojo
    kernel import path are not reachable, even when "import max.graph" succeeds.
    Uses the context-manager form from Graph's own docstring.
    """
    try:
        from max.dtype import DType
        from max.graph import DeviceRef, Graph, TensorType

        with Graph(
            "smoke",
            input_types=[
                TensorType(DType.float32, (2, 2), device=DeviceRef.CPU())
            ],
        ) as graph:
            x = graph.inputs[0].tensor
            graph.output(x + x)
    except Exception as exc:
        return ["build graph: %s: %s" % (type(exc).__name__, exc)]

    print("ok: built a 2x2 add graph")
    return []


def main() -> int:
    failures = check_imports()

    # Only attempt the graph if the imports worked; otherwise the failure is
    # already reported and the graph attempt would just repeat it.
    if not failures:
        failures += check_graph()

    if failures:
        for failure in failures:
            print("FAIL: %s" % failure, file=sys.stderr)
        return 1

    print("MAX imports and graph construction succeeded")
    return 0


if __name__ == "__main__":
    sys.exit(main())
