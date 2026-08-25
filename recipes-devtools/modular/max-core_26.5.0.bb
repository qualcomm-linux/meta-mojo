SUMMARY = "MAX engine runtime libraries (prebuilt)"
DESCRIPTION = "The native MAX inference engine from the Modular Platform: \
libmax.so, the GPU and transfer runtimes, the precompiled MAX Mojo kernel \
libraries and the MAX C API headers. Modular ships the engine only as a \
prebuilt binary, so this recipe repackages the upstream wheels rather than \
building from source."

require modular-common.inc

# The x86_64 and aarch64 wheels ship byte-different dist-info/METADATA (306 vs
# 268 bytes): the x86_64 METADATA carries one extra line,
# "Requires-Dist: max-shmem-libs==26.5.0" (NVIDIA NVSHMEM bindings, x86_64
# only), that the aarch64 METADATA lacks. Like the other NVIDIA/ROCm-only
# extras excluded in do_install below, max-shmem-libs is not packaged here.
# This is simply the license checksum for whichever wheel this arch actually
# fetches, so it must be split per arch rather than shared.
LIC_FILES_CHKSUM:x86-64  = "file://max_core-${PV}.dist-info/METADATA;md5=231b9ad6fcbc4a0d4e4b2288a371c333"
LIC_FILES_CHKSUM:aarch64 = "file://max_core-${PV}.dist-info/METADATA;md5=2413f304b0be1861cac15f5e01785908"

SRC_URI = " \
    https://files.pythonhosted.org/packages/57/ea/e942472029ecd8058a790663ddaaab3ec4f06c4438da52031dd59fdd18d4/max_mojo_libs-${PV}-py3-none-any.whl;downloadfilename=max_mojo_libs-${PV}-any.zip;name=maxmojolibs \
"
SRC_URI[maxmojolibs.sha256sum] = "568f5c16c42876ae7dfe19120795300e9d4d561801b88d4039bd0d09a4066e74"

SRC_URI:append:x86-64 = " https://files.pythonhosted.org/packages/6b/10/c6d6e504cf5a89861691f0efd4e7f281291d90fd16ac767cd4a0ae1148bf/max_core-${PV}-py3-none-manylinux_2_34_x86_64.whl;downloadfilename=max_core-${PV}-x86_64.zip;name=core-x86-64"
SRC_URI[core-x86-64.sha256sum] = "cfaaff7f5dd958fac2de81bb4c44bfb0168428bdd4b40f89e40acf6a5474b448"

SRC_URI:append:aarch64 = " https://files.pythonhosted.org/packages/5a/53/51e6ff16f19c9d7181e5ef338ed3ae76f13ae102c62fbe573d6866c7227f/max_core-${PV}-py3-none-manylinux_2_34_aarch64.whl;downloadfilename=max_core-${PV}-aarch64.zip;name=core-aarch64"
SRC_URI[core-aarch64.sha256sum] = "2438a6342d0ea70406e24834eed9335eae3c0154d40fdb7e14aae6f190915e16"

# All SRC_URI entries above are hash-path files.pythonhosted.org URLs, which
# devtool's default upstream check cannot follow, so it reports
# UNKNOWN_BROKEN. Point it at the PyPI simple index instead so
# "devtool check-upgrade-status" actually works for this recipe.
UPSTREAM_CHECK_URI = "https://pypi.org/simple/max-core/"
UPSTREAM_CHECK_REGEX = "max_core-(?P<pver>\d+(\.\d+)+)-py3-none-manylinux"

# Build-time dependency purely to stage mojo-compiler's pkgdata: the shlib
# provider lookup is scoped to pkgdata reachable through DEPENDS, so without
# this, libmax.so's and libMGPRT.so's NEEDED entries for
# libMSupportGlobals.so / libAsyncRTRuntimeGlobals.so / libKGENCompilerRTShared.so
# cannot be resolved and do_package_qa fails file-rdeps. Nothing is compiled.
DEPENDS += "mojo-compiler"

do_install() {
    # lib/libmax.so, libMGPRT.so, libNVPTX.so, libnixl.so + nixl plugins
    modular_install_platlib max_core-${PV}
    # 28 .mojoc kernel libraries into the shared lib/mojo import directory
    modular_install_platlib max_mojo_libs-${PV}

    # The MAX C API headers sit at the wheel root, not under .data/platlib, and
    # keep their c/ subdirectory so consumers can #include <max/c/model.h>.
    install -d ${D}${includedir}/max/c
    install -m 0644 ${S}/max/include/max/c/*.h ${D}${includedir}/max/c/

    # These nixl transport plugins need libraries no configured layer provides.
    # Each is dlopened at runtime, so dropping one only makes that transport
    # unavailable. Restore any of them if a layer starts providing its library.
    #   libplugin_LIBFABRIC.so needs libfabric.so.1 — no recipe in any layer here
    #   rocm-uccl/ needs libamdhip64.so.7 (ROCm HIP) — no provider anywhere here
    #   rocm-verbs/libplugin_UCX.so needs libibverbs.so.1 — rdma-core provides it,
    #   but that lives in meta-networking, which depends on meta-oe; depending on
    #   it from here would invert the layer order
    rm -f ${D}${MODULAR_ROOT}/lib/nixl/cuda/libplugin_LIBFABRIC.so
    rm -rf ${D}${MODULAR_ROOT}/lib/nixl/rocm-uccl
    rm -rf ${D}${MODULAR_ROOT}/lib/nixl/rocm-verbs
}

# Insert before ${PN} so the -gpu and -nixl globs claim their files first, while
# leaving the default -dev/-dbg ordering alone.
PACKAGE_BEFORE_PN = "${PN}-gpu ${PN}-nixl"

# libNVPTX.so only: the NVIDIA PTX code-generation backend, which libmax.so
# dlopens rather than links, so a non-NVIDIA target can drop this 38MB package.
# libMGPRT.so deliberately does NOT live here — libmax.so has a NEEDED entry on
# it, so it is mandatory and belongs in ${PN} (same reason as libnixl.so, x86_64
# only, below).
FILES:${PN}-gpu = "${MODULAR_ROOT}/lib/libNVPTX.so"

# Only libNVPTX.so's dlopen target lives here; nothing in -gpu is useful
# without libmax.so from the main package, so pull it in.
RDEPENDS:${PN}-gpu += "${PN}"

# RDMA / KV-cache transfer plugins only. libnixl.so itself stays in ${PN}:
# on x86_64, where it exists at all, libmax.so links it directly, so it can
# never be dropped there, and shipping it here would force max-core to
# RDEPEND on max-core-nixl, defeating the split. (x86_64 only: the aarch64
# wheel ships no libnixl.so and no lib/nixl/ at all, so max-core-nixl comes
# out empty on aarch64 and is simply not created/installed.)
FILES:${PN}-nixl = "${MODULAR_ROOT}/lib/nixl"

# Same reasoning as -gpu above: the nixl plugins are useless without libmax.so
# and libnixl.so from the main package. This is the reverse direction from the
# libnixl.so note above (max-core does not RDEPEND on max-core-nixl), so it
# creates no cycle.
RDEPENDS:${PN}-nixl += "${PN}"

# The _cublas/_cudnn/_cufft/_rocblas/_miopen .mojoc bindings stay here rather
# than in -gpu: they are Mojo import libraries in the shared import directory,
# only ~1.2MB in total, and moving them would break mojo imports.
FILES:${PN} = "${MODULAR_ROOT}"

# already-stripped skips for -gpu/-nixl are deliberately NOT declared here:
# insane.bbclass's already-stripped check reads INSANE_SKIP:<PN> where PN is
# the recipe name (max-core), never the package name, so
# "INSANE_SKIP:${PN}-gpu" / "INSANE_SKIP:${PN}-nixl" could never have matched
# anything even before the whole check went inert (see modular-common.inc).
# Do not re-add them.

# The two prebuilt UCX plugins have the vendor's build-host HOME directory baked
# into them. It cannot be fixed without patching a proprietary binary, and
# buildpaths is fatal under oe-core's default ERROR_QA (this distro downgrades it
# to a warning), so the check is skipped for just this package. The check
# (package_qa_check_buildpaths in insane.bbclass) fires only when the
# *building* user's own $HOME string is found in the blob, so it is
# host-dependent: it can pass or fail for the same binary depending on who
# builds it.
INSANE_SKIP:${PN}-nixl += "buildpaths"

# Also derived automatically from the SONAMEs in libmax.so and
# libAsyncRTMojoBindings.so; declared here as documentation and to stay correct
# if a future wheel drops a SONAME.
RDEPENDS:${PN} += "mojo-compiler libstdc++"
