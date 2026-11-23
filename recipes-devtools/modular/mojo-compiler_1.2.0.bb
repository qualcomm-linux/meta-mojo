SUMMARY = "Mojo programming language compiler (prebuilt)"
DESCRIPTION = "The Mojo compiler driver, its bundled lld linker and the \
precompiled Mojo standard library. Mojo is a systems programming language \
combining Python syntax with systems programming and metaprogramming \
features. The compiler's own source went Apache-2.0 in modular/modular on \
2026-08-18, but this recipe still repackages the upstream prebuilt wheels: \
the wheel is a separately-licensed release artifact (still proprietary; see \
modular-common.inc), and upstream's Bazel build only supports host-native \
compilation, with no path to cross-compile it for a Yocto target sysroot. \
Compiling Mojo source on the target additionally requires target \
development libraries for the bundled lld to link against \
(packagegroup-core-buildessential; glibc-dev and libgcc-dev alone are not \
enough because the wheel ships no C compiler driver of its own, only lld); \
they are deliberately not pulled in automatically, because the MAX runtime \
path depends on this package and most images only need to run inference, \
not compile."

require modular-common.inc

inherit python3-dir

LIC_FILES_CHKSUM = "file://mojo_compiler-${PV}.dist-info/METADATA;md5=96bf3ec4f44f23a599b987bca42b5b73"

# The manylinux wheels hardcode PT_INTERP = /lib64/ld-linux-x86-64.so.2, but
# this distro enables usrmerge, so /lib64 does not exist and the loader lives
# in ${base_libdir}. do_install uses patchelf-native to rewrite it.
DEPENDS += "patchelf-native"
MODULAR_LOADER:x86-64 = "ld-linux-x86-64.so.2"
MODULAR_LOADER:aarch64 = "ld-linux-aarch64.so.1"
# Big-endian aarch64 (aarch64_be) still matches COMPATIBLE_HOST's regex --
# TRANSLATED_TARGET_ARCH there is "aarch64-be", which contains "aarch64" -- but
# has no override above, so MODULAR_LOADER would otherwise silently expand
# empty and the patchelf call below would run --set-interpreter with an empty
# argument. Default to empty and fail loudly instead; see the do_install check.
MODULAR_LOADER ?= ""

# Arch-independent companion wheel holding the precompiled stdlib.
MOJO_LIBS_PV = "1.2.0"

# bitbake decides how to unpack from the local filename and has no .whl case
# (fetch2/__init__.py only matches .zip and .jar), so each wheel is downloaded
# under a .zip name to reuse the existing unzip path. base.bbclass (around
# lines 666-668) appends unzip-native:do_populate_sysroot to
# do_unpack[depends] for any local filename ending .zip or .jar, so
# unzip-native is staged rather than relying on a host tool.
SRC_URI = " \
    https://files.pythonhosted.org/packages/3d/bb/9602cbee467102584721c700dda8033af67c3888c6c8edb6f66275c1df74/mojo_compiler_mojo_libs-${MOJO_LIBS_PV}-py3-none-any.whl;downloadfilename=mojo_compiler_mojo_libs-${MOJO_LIBS_PV}-any.zip;name=mojolibs \
    file://mojo-wrapper.sh \
"
SRC_URI[mojolibs.sha256sum] = "3d631f7e798c11d0029c4a892ebae1f5742751fac0c526af74b45a8ae07c3acb"

# Per-arch wheels. Each uses its own name= so it can carry its own checksum
# flag, and its own downloadfilename to avoid colliding in DL_DIR.
SRC_URI:append:x86-64 = " https://files.pythonhosted.org/packages/54/8b/2758e8a2207793613d386f41e36f2bfd28837b157a659518c7b7474f7eb3/mojo_compiler-${PV}-py3-none-manylinux_2_34_x86_64.whl;downloadfilename=mojo_compiler-${PV}-x86_64.zip;name=compiler-x86-64"
SRC_URI[compiler-x86-64.sha256sum] = "3ee34a3b26c6cccaa9523a0e8db8f67bea954497d782d97c9e61c3c4ecbdac7b"

SRC_URI:append:aarch64 = " https://files.pythonhosted.org/packages/62/c6/c716f593f140abf9cf40dd44a1b6a4745ead22cd3fd03cc856b024e6c799/mojo_compiler-${PV}-py3-none-manylinux_2_34_aarch64.whl;downloadfilename=mojo_compiler-${PV}-aarch64.zip;name=compiler-aarch64"
SRC_URI[compiler-aarch64.sha256sum] = "72d6f8321a50136945598ab4b9874e9980bd03103bf93545444b4448919e48c9"

# All SRC_URI entries above are hash-path files.pythonhosted.org URLs, which
# devtool's default upstream check cannot follow, so it reports
# UNKNOWN_BROKEN. Point it at the PyPI simple index instead so
# "devtool check-upgrade-status" actually works for this recipe.
UPSTREAM_CHECK_URI = "https://pypi.org/simple/mojo-compiler/"
UPSTREAM_CHECK_REGEX = "mojo_compiler-(?P<pver>\d+(\.\d+)+)-py3-none-manylinux"

do_install() {
    # bin/{mojo,lld,modular-crashpad-handler} and lib/*.so
    modular_install_platlib mojo_compiler-${PV}
    # lib/mojo/std.mojoc, into the same tree
    modular_install_platlib mojo_compiler_mojo_libs-${MOJO_LIBS_PV}

    chmod 0755 ${D}${MODULAR_ROOT}/bin/mojo
    chmod 0755 ${D}${MODULAR_ROOT}/bin/lld
    chmod 0755 ${D}${MODULAR_ROOT}/bin/modular-crashpad-handler

    # The manylinux wheels hardcode PT_INTERP = /lib64/ld-linux-x86-64.so.2, but
    # this distro enables usrmerge, so /lib64 does not exist and the loader lives in
    # ${base_libdir}. Without this the binaries cannot exec at all and the shell
    # reports "mojo: not found" — ENOENT for the missing interpreter, not the file.
    # The .so files carry no PT_INTERP and need nothing.
    if [ -z "${MODULAR_LOADER}" ]; then
        bbfatal "mojo-compiler: no MODULAR_LOADER mapping for TRANSLATED_TARGET_ARCH '${TRANSLATED_TARGET_ARCH}'; add a MODULAR_LOADER:<arch> override in mojo-compiler_${PV}.bb"
    fi
    for b in mojo lld modular-crashpad-handler; do
        patchelf --set-interpreter ${base_libdir}/${MODULAR_LOADER} \
            ${D}${MODULAR_ROOT}/bin/$b
    done

    # Only mojo is exposed. lld stays private on purpose: a 114MB ${bindir}/lld
    # would collide with meta-clang's lld, and the driver finds it via
    # <root>/bin/lld anyway.
    install -d ${D}${bindir}
    install -m 0755 ${UNPACKDIR}/mojo-wrapper.sh ${D}${bindir}/mojo
    sed -i -e 's,@MODULAR_ROOT@,${MODULAR_ROOT},g' ${D}${bindir}/mojo

    # max.graph imports mojo.paths, so the MAX Python API needs this shim even
    # though the compiler itself does not. Kept in its own package so
    # mojo-compiler proper stays free of any python3 dependency. These files
    # sit at the wheel root (${S}/mojo/), not under .data/platlib. The console
    # scripts from the wheel are still not installed — ${bindir}/mojo is our
    # own wrapper.
    install -d ${D}${PYTHON_SITEPACKAGES_DIR}/mojo
    install -m 0644 ${S}/mojo/*.py ${D}${PYTHON_SITEPACKAGES_DIR}/mojo/
}

PACKAGE_BEFORE_PN += "python3-mojo"

FILES:${PN} = " \
    ${bindir}/mojo \
    ${MODULAR_ROOT} \
"

FILES:python3-mojo = "${PYTHON_SITEPACKAGES_DIR}/mojo"
# The shim's module-level imports need more than python3-core: hashlib (via
# mojo/paths.py -> python3-crypt), logging (mojo/paths.py, mojo/_package_root.py
# -> python3-logging), shlex (mojo/paths.py -> python3-shell) and tempfile
# (mojo/paths.py, mojo/notebook.py -> python3-io). This currently works even
# without them because python3-max's other RDEPENDS happen to pull the same
# packages in transitively; declared explicitly so python3-mojo is also
# correct when installed standalone.
RDEPENDS:python3-mojo += "python3-core python3-crypt python3-logging python3-shell python3-io"

RDEPENDS:${PN} += "libstdc++"
