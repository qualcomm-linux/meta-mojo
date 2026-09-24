# Shared settings for the prebuilt Modular Platform packages.
#
# The Mojo *compiler* source (parser, elaborator, KGEN/MLIR dialects, LLVM
# codegen -- modular/modular's Mojo/lib and Mojo/tools/mojo) went Apache-2.0
# on 2026-08-18 ("Mojo is now open source!", announced at ModCon; Modular
# 26.6 opened it to external contributions). That does not change what this
# layer does, for two independent reasons:
#
#   1. The wheel these recipes actually fetch is a separate artifact from the
#      repo source and is still published under the proprietary Modular MAX
#      Community License -- confirmed against mojo-compiler 1.1.0's own PyPI
#      metadata. Open-sourcing compiler *development* did not relicense the
#      binary *release*.
#   2. Modular's own build compiles that source by vendoring and building
#      LLVM/MLIR from scratch via Bazel (bazel/public-patches/llvm_source.bzl,
#      llvm_project.bzl) and registers toolchains only for linux_x86_64,
#      linux_aarch64 and macos_arm64 as native hosts -- there is no
#      documented path to cross-compile it against an arbitrary Yocto target
#      sysroot. Doing that properly would mean bootstrapping a new
#      LLVM-scale cross-toolchain recipe, not upgrading this one.
#
# The MAX *engine* (libmax.so and everything max-core/python3-max ship) has
# not been open-sourced at all -- no announcement, and
# bazel/modular_wheel_repository.bzl's own BUILD.bazel template still pulls
# max/_core.*, max/_mlir/** and everything under modular/** from the closed
# wheel. So max-core and python3-max have no source option, and mojo-compiler
# has one only on paper. Every recipe that requires this file therefore still
# repackages a prebuilt, proprietarily-licensed binary.

HOMEPAGE = "https://www.modular.com/"

LICENSE = "LicenseRef-MAX-Platform-Software-License"

# Deliberately not spelled "commercial_modular". license_flag_matches() appends
# _${PN} and then tests progressive underscore-separated prefixes, so any flag
# starting with "commercial" is satisfied by a bare "commercial" entry, which
# many distros (including this one) already accept. This flag contains no
# underscore, so only itself matches.
LICENSE_FLAGS = "modular-community-license"

# One shared prefix for every Modular wheel. The binaries resolve their
# dependencies through $ORIGIN and $ORIGIN/../lib RPATHs, and the compiler and
# the engine share lib/mojo as their Mojo import path, so they must land in the
# same root.
MODULAR_ROOT = "${libdir}/modular"

# Upstream publishes manylinux_2_34 wheels for x86_64 and aarch64 only.
COMPATIBLE_HOST = "(x86_64|aarch64).*-linux"
COMPATIBLE_HOST:libc-musl = "null"

# These wheels are NOT baseline-ISA binaries, despite the manylinux tag, and
# COMPATIBLE_HOST cannot express what they actually need: it matches on
# architecture, not on CPU features. Measured by disassembling the mojo driver:
#
#   aarch64 -- needs ARMv8.2-A *plus* FEAT_LRCPC and dotprod. ~30,700
#     LDAPR/LDAPRB (FEAT_LRCPC, ARMv8.3-A), ~4,600 LSE atomics (ARMv8.1-A) and
#     532 UDOT (ARMv8.2-A) sites. Verified under qemu: cortex-a57, cortex-a72
#     and a64fx all die with SIGILL, cortex-a76 and neoverse-n1 run. a64fx is
#     the informative case -- it is ARMv8.2-A but lacks FEAT_LRCPC -- so LDAPR
#     is the binding constraint and "ARMv8.2-A" alone is not a sufficient
#     description. Consistent with an upstream build targeting Neoverse-N1
#     (AWS Graviton2).
#
#   x86-64 -- needs roughly x86-64-v3. 45,599 BMI1/BMI2 sites (SHLX, SARX,
#     ANDN, BZHI, TZCNT and friends) are inline codegen rather than
#     runtime-dispatched, so a baseline x86-64 or x86-64-v2 CPU would fault the
#     same way. The 7 AVX-512 mask-register sites are few enough to be
#     runtime-gated, and this distro's x86-64-v3 tune runs the binaries fine.
#
# Consequences worth knowing before deploying this stack:
#   - A target whose CPU predates the above cannot run these binaries at all,
#     and nothing in this layer can fix it -- there is no source to rebuild.
#   - The failure mode is SIGILL ("Illegal instruction (core dumped)") at the
#     first affected instruction, which for the aarch64 driver is immediate, so
#     it looks like a corrupt binary rather than an unsupported CPU.
#   - It is not detectable at build time: the tune the rest of the rootfs is
#     compiled for says nothing about what a prebuilt vendor blob requires.
#
# mojo-image raises QB_CPU on aarch64 for exactly this reason; see that recipe.

# COMPATIBLE_HOST is re.match()-ed against HOST_SYS, so the pattern above is
# not anchored to the end and also accepts the x32 ABI: TARGET_ARCH there is
# still x86_64 (only TARGET_OS gains the -gnux32 suffix), so HOST_SYS is
# something like "x86_64-poky-linux-gnux32", which still contains "x86_64"
# followed eventually by "-linux". That would let a 64-bit x86_64 wheel land
# in an x32 (32-bit pointer) rootfs. TARGET_OS is part of OVERRIDES, so this
# override is reachable and excludes it explicitly.
COMPATIBLE_HOST:linux-gnux32 = "null"

# Wheels unpack straight into UNPACKDIR; there is no ${BP} subdirectory.
S = "${UNPACKDIR}"

# Nothing here is compiled, but do NOT set INHIBIT_DEFAULT_DEPS: the packaging
# machinery needs the cross toolchain even so. package_do_shlibs reads each
# binary's SONAME/NEEDED by running ${OBJDUMP} -p, and OBJDUMP
# (llvm-objdump) is staged into recipe-sysroot-native only by virtual/cross-cc.
# Without it the objdump call fails silently, package_do_shlibs collects zero
# sonames, no shlib RDEPENDS are derived, and do_package_qa fails file-rdeps on
# libc.so.6, libm.so.6, libgcc_s.so.1 and ld-linux.
do_configure[noexec] = "1"
do_compile[noexec] = "1"

# Ship the vendor binaries byte-for-byte. They arrive stripped, and splitting or
# re-stripping them would only risk invalidating the vendor build.
INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_SYSROOT_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"

# The wheels are shipped pre-stripped, but this skip is currently inert:
# oe/package.py's process_split_and_strip_files() only walks for ELF files
# (the code path that can raise already-stripped) when INHIBIT_PACKAGE_STRIP
# and INHIBIT_PACKAGE_DEBUG_SPLIT are NOT both "1", and both are forced to "1"
# above, so the walk never runs. Kept here as insurance in case a future
# change unsets either INHIBIT_* above; if that happens, this is what stops
# already-stripped from turning fatal. Note that "ldflags" and "rpaths" are
# deliberately NOT skipped: the binaries do carry GNU_HASH, and their RPATHs
# are $ORIGIN-relative rather than pointing into WORKDIR, so both checks pass
# on their own.
INSANE_SKIP:${PN} += "already-stripped"

# Copy a wheel's .data/platlib/modular tree into MODULAR_ROOT.
# Usage: modular_install_platlib <wheel-stem>   e.g. mojo_compiler-1.0.0
modular_install_platlib() {
    install -d ${D}${MODULAR_ROOT}
    cp -R --no-dereference --preserve=mode,timestamps,links \
        ${S}/$1.data/platlib/modular/. ${D}${MODULAR_ROOT}/
}
