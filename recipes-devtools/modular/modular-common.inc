# Shared settings for the prebuilt Modular Platform packages.
#
# Modular publishes no source for the Mojo compiler or the MAX engine: the
# upstream Bazel build downloads prebuilt wheels (see
# bazel/modular_wheel_repository.bzl). Every recipe that requires this file
# therefore repackages proprietary prebuilt binaries.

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
