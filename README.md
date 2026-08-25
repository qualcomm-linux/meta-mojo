# meta-mojo

OpenEmbedded recipes for the [Modular Platform](https://www.modular.com/): the
Mojo compiler, the MAX inference engine, and the MAX Python API, plus a
packagegroup and a sample image for exercising them on target.

## Licensing, twice over

Two different things are licensed here and conflating them would be a mistake.

The **layer metadata** — the recipes, the packagegroup, the image, the oeqa test
and the samples — is MIT, per `COPYING.MIT`.

The **binaries these recipes fetch** are proprietary. Modular publishes no
source for the Mojo compiler or the MAX engine; the upstream Bazel build itself
downloads prebuilt wheels. Redistribution is governed by the Modular Community
License Terms in `licenses/LicenseRef-MAX-Platform-Software-License`. Nothing in
this layer builds until you have read those terms and opted in:

```
LICENSE_FLAGS_ACCEPTED:append = " modular-community-license"
```

The flag is deliberately not spelled `commercial_modular`: OE's
`license_flag_matches()` tests underscore-separated prefixes, so any flag
starting with `commercial` is satisfied by a bare `commercial` entry, which many
distros already accept. `modular-community-license` contains no underscore, so
only itself matches, and opting in is always explicit.

Because there is no source, there is no patching. Any defect in these binaries
is not fixable in-layer; the only remedy is a version bump.

## Dependencies

```
URI: git://github.com/openembedded/openembedded-core.git   layer: meta
URI: git://github.com/openembedded/meta-openembedded.git   layer: meta-python
```

`meta-python` supplies `python3-rich` and `python3-msgspec`; everything else
comes from oe-core.

## Supported targets

x86-64 and aarch64, glibc only. Upstream publishes `manylinux_2_34` wheels for
those two architectures and nothing else; musl and the x32 ABI are excluded
explicitly.

## Contents

| Recipe | What it is |
| --- | --- |
| `mojo-compiler` | The Mojo driver, its bundled `lld`, and the precompiled Mojo stdlib |
| `python3-mojo` | Small pure-Python shim from the compiler wheel, needed by `max.graph` |
| `max-core` | The MAX engine: `libmax.so`, kernel libraries, C API headers |
| `max-core-gpu` | `libNVPTX.so`, the NVIDIA PTX backend, `dlopen`ed and droppable |
| `max-core-nixl` | RDMA / KV-cache transfer plugins (x86-64 only; the aarch64 wheel ships none) |
| `python3-max` | The MAX Python API: `max.graph` and `max.nn` |
| `mojo-samples` | A Mojo program and a MAX import check, in `/usr/share/mojo/samples` |
| `packagegroup-mojo` | Umbrella over `-runtime` and `-toolchain` |
| `mojo-image` | Sample image; boots under qemu and is verified by the oeqa case below |

`max.pipelines` and `max.serve` are on disk but deliberately not importable:
they need the wheel's `serve` and `benchmark` pip extras, which this layer does
not satisfy.

## Building and testing

```
bitbake mojo-image
```

On a qemu machine with `TESTIMAGE_AUTO = "1"` that also runs the on-target test
suite. To run it by itself:

```
bitbake -c testimage mojo-image
```

The suite is `TEST_SUITES = "ping ssh mojo"`. The `mojo` module lives in
`lib/oeqa/runtime/cases/mojo.py` and checks that `mojo --version` works without
a Crashpad warning, that `mojo build` compiles and runs a real program, that
`import max.graph` succeeds, and that the 114MB private `lld` has not leaked
onto `PATH` where it would collide with meta-clang's.

To try the same things by hand after `runqemu`:

```
mojo --version
mojo build /usr/share/mojo/samples/hello.mojo -o /tmp/hello && /tmp/hello
python3 /usr/share/mojo/samples/max_graph_smoke.py
```

`mojo build` on target needs a target toolchain that the wheel cannot bundle —
`packagegroup-core-buildessential`, which `packagegroup-mojo-toolchain` pulls
in. `glibc-dev` and `libgcc-dev` alone are not enough: the wheel ships `lld` but
no compiler driver for it to be invoked from. Images that only need to *run*
inference should install `packagegroup-mojo-runtime` and skip the toolchain.

`mojo-image` enables empty-root-password ssh login so the test harness can
reach it. It is a sample and test image; do not copy that configuration into a
production image.
