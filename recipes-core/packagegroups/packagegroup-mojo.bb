SUMMARY = "Modular Platform (Mojo compiler + MAX engine) packagegroups"

# Carried here as well as on the individual recipes so that a build without the
# opt-in is skipped at this recipe, with base.bbclass's restricted-license
# message and the LICENSE_FLAGS_DETAILS pointer from conf/layer.conf. Without
# it this parses cleanly and then fails at rootfs time with
# "Nothing RPROVIDES 'mojo-compiler'". license.bbclass is in INHERIT_DISTRO, so
# packagegroups honour the flag like any other recipe.
LICENSE_FLAGS = "modular-community-license"

inherit packagegroup

# No COMPATIBLE_HOST here, deliberately, even though modular-common.inc has one.
# packagegroup.bbclass defaults PACKAGE_ARCH to "all", which pulls in allarch,
# and allarch sets TARGET_ARCH to "allarch" (oe/utils.py, make_arch_independent).
# HOST_SYS would then never match an x86_64/aarch64 pattern and this recipe
# would be skipped on every architecture. Asking for it on an unsupported arch
# is already clear enough: bitbake reports "Nothing RPROVIDES 'mojo-compiler'"
# together with that recipe's own "incompatible with host" skip reason.

PROVIDES = "${PACKAGES}"
PACKAGES = " \
    packagegroup-mojo \
    packagegroup-mojo-runtime \
    packagegroup-mojo-toolchain \
"

RDEPENDS:packagegroup-mojo = " \
    packagegroup-mojo-runtime \
    packagegroup-mojo-toolchain \
"

# Enough to run inference, import max.graph and run "mojo --version". No
# development libraries.
RDEPENDS:packagegroup-mojo-runtime = " \
    mojo-compiler \
    max-core \
    python3-max \
    mojo-samples \
"

# What "mojo build" needs on target, kept separate from -runtime on purpose:
# python3-max depends on max-core depends on mojo-compiler, so putting these
# anywhere in that chain would push development libraries into every image that
# only wants to run inference, which is the common case.
#
# packagegroup-core-buildessential rather than glibc-dev and libgcc-dev, which
# are not enough: the wheel ships lld but no compiler driver, and lld needs one
# on PATH to be invoked from.
RDEPENDS:packagegroup-mojo-toolchain = " \
    packagegroup-core-buildessential \
    max-core-dev \
"

# No -gpu group for max-core-gpu / max-core-nixl on purpose. Nothing under qemu
# can exercise either, and max-core-nixl does not exist on aarch64 at all --
# that wheel ships no libnixl.so and no lib/nixl/, so the package is empty and
# never created, and a group naming it would need arch gating to avoid breaking
# aarch64 builds. The recipes already provide the split for images that want it.

COMPATIBLE_HOST:libc-musl = "null"
