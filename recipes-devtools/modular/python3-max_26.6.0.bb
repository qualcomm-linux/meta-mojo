SUMMARY = "MAX Python API (prebuilt)"
DESCRIPTION = "Python bindings for the MAX inference engine: max.graph (graph \
construction) and max.nn (the neural-network layer library), the two \
subpackages verified importable on target with the RDEPENDS this recipe \
declares. Modular ships these only as a prebuilt binary wheel, so this \
recipe repackages it rather than building from source."

require modular-common.inc

# LICENSE stays a single LicenseRef rather than a compound expression:
# redistribution of this wheel is governed by Modular's terms, not by the
# licenses of the individual bundled components. Those components (LLVM,
# curl, and various BSD/MIT-licensed code) are attributed within that
# redistribution via the proprietary Third-Party-Notices file, which
# Distribution Requirement (f) of Modular's terms requires we include in all
# copies. Checksummed here alongside LICENSE so do_populate_lic records and
# ships it in the license manifest.
LIC_FILES_CHKSUM = " \
    file://max-${PV}.dist-info/LICENSE;md5=34248e8d0cf7e9f966ace83e8acb25c2 \
    file://max-${PV}.dist-info/Third-Party-Notices;md5=da7c567a039020c03216d8f34bc2f642 \
"

inherit python3-dir

# Unlike the other wheels this one is built per CPython ABI, so it is pinned
# to the python3 version in oe-core. MAX_PYTHON_ABI is the single source of
# truth for that pin; PYTHON_BASEVERSION is compared against a value derived
# from it below so the two cannot drift apart. Note that bb.parse.SkipRecipe
# is a *quiet* skip, not a loud failure: on mismatch this recipe simply
# disappears from the recipe space for this build, and the user sees
# "Nothing PROVIDES 'python3-max'" rather than an explicit error, unless they
# run "bitbake-layers show-skipped".
MAX_PYTHON_ABI = "cp314"
python () {
    abi = d.getVar("MAX_PYTHON_ABI")
    # "cp314" -> "3.14": drop the "cp" prefix and reinsert the dot after the
    # (single-digit) major version.
    expected_basever = "%s.%s" % (abi[2], abi[3:])
    basever = d.getVar("PYTHON_BASEVERSION")
    if basever != expected_basever:
        raise bb.parse.SkipRecipe(
            "python3-max ships a %s wheel and cannot be used with python3 %s; "
            "a matching upstream wheel tag is required"
            % (abi, basever))
}

SRC_URI = ""
SRC_URI:append:x86-64 = " https://files.pythonhosted.org/packages/7a/e7/c3c20469bfd460d5373a2b51209faff09191a4a9683fbc7facfd96c94838/max-${PV}-${MAX_PYTHON_ABI}-${MAX_PYTHON_ABI}-manylinux_2_34_x86_64.whl;downloadfilename=max-${PV}-x86_64.zip;name=max-x86-64"
SRC_URI[max-x86-64.sha256sum] = "64a51f54d0679f05eeb9ca361174c7d241806e669a6c6727437e15c6bdfb0403"

SRC_URI:append:aarch64 = " https://files.pythonhosted.org/packages/49/98/d11726f0570acc397267914f824e087995f321490e56720a14c6674de18e/max-${PV}-${MAX_PYTHON_ABI}-${MAX_PYTHON_ABI}-manylinux_2_34_aarch64.whl;downloadfilename=max-${PV}-aarch64.zip;name=max-aarch64"
SRC_URI[max-aarch64.sha256sum] = "5e0554e13aa67ea5b6084872ea5ad5e8c21b85dd96b8357e2a04b0cd30d6d255"

# All SRC_URI entries above are hash-path files.pythonhosted.org URLs, which
# devtool's default upstream check cannot follow, so it reports
# UNKNOWN_BROKEN. Point it at the PyPI simple index instead so
# "devtool check-upgrade-status" actually works for this recipe. Anchored on
# the cp314 tag to match the ABI this recipe actually fetches.
UPSTREAM_CHECK_URI = "https://pypi.org/simple/max/"
UPSTREAM_CHECK_REGEX = "max-(?P<pver>\d+(\.\d+)+)-cp314-cp314-manylinux"

# Build-time dependency purely to stage max-core's and mojo-compiler's
# pkgdata so package_do_shlibs can auto-derive sonames for the two compiled
# extensions below (see the same note in max-core.bb). Both extensions link
# directly against libraries from both recipes: libmax.so, libMGPRT.so, and
# libAsyncRTMojoBindings.so from max-core (plus libnixl.so, x86_64 only: the
# aarch64 max-core wheel ships no libnixl.so at all), and
# libMSupportGlobals.so, libAsyncRTRuntimeGlobals.so and
# libKGENCompilerRTShared.so from mojo-compiler. Nothing is compiled against
# either; the explicit RDEPENDS below is what actually satisfies
# do_package_qa's file-rdeps check (do_package_qa[rdeptask] = "do_packagedata"
# means every RDEPENDS has its pkgdata built before the check runs).
DEPENDS += "max-core mojo-compiler"

do_install() {
    install -d ${D}${PYTHON_SITEPACKAGES_DIR}

    # Pure-python tree sits at the wheel root; the two compiled extensions sit
    # under .data/platlib. They merge into one "max" package directory.
    cp -R --no-dereference --preserve=mode,timestamps,links \
        ${S}/max ${D}${PYTHON_SITEPACKAGES_DIR}/
    cp -R --no-dereference --preserve=mode,timestamps,links \
        ${S}/max-${PV}.data/platlib/max/. ${D}${PYTHON_SITEPACKAGES_DIR}/max/

    # _core.cpython-*.so ends its RPATH with $ORIGIN/../modular/lib, so the
    # engine must be reachable as site-packages/modular. Relative, so it does
    # not leak ${D}. site-packages -> python3.x -> lib == ${libdir}.
    ln -s ../../modular ${D}${PYTHON_SITEPACKAGES_DIR}/modular
}

FILES:${PN} += " \
    ${PYTHON_SITEPACKAGES_DIR}/max \
    ${PYTHON_SITEPACKAGES_DIR}/modular \
"

# max.pipelines and max.serve are on disk (they are part of ${S}/max, copied
# in whole by do_install above) but deliberately not importable with the
# RDEPENDS declared here: the wheel's own METADATA declares two pip extras,
# "serve" and "benchmark" (Provides-Extra), whose Requires-Dist lists pull in
# huggingface_hub, transformers, pydantic, fastapi, uvicorn, pyzmq,
# sentencepiece and more. This recipe deliberately does not satisfy either
# extra: max/pipelines/__init__.py does module-level imports that need the
# benchmark/serve extras, and max/serve's submodules need the serve extra, so
# "import max.pipelines" or "import max.serve" raises ModuleNotFoundError on
# this image. Only max.graph and max.nn were verified importable on target.
#
# For the same reason, the wheel's console script
# (max = max._entrypoints.pipelines:main) is deliberately not installed: it
# lives under max.pipelines, which per the above cannot import on this image.
# mojo-compiler documents the analogous decision for its own console scripts.

# exceptiongroup and taskgroup are intentionally absent: every import of them
# is guarded by sys.version_info < (3, 11) and oe-core ships python3 3.14.
#
# max-core, mojo-compiler and libstdc++ are also derived automatically from
# the SONAMEs the two compiled extensions link directly; declared here as
# documentation and to stay correct if a future wheel drops a SONAME (same
# reasoning as max-core.bb).
#
# python3-mojo is not SONAME-derived: max.graph.graph does
# "from mojo.paths import (...)", a pure-Python dependency that on-target
# testing showed is otherwise missing (ModuleNotFoundError: No module named
# 'mojo').
#
# python3-profile is the same class of gap, found the same way: max.nn imports
# cProfile, which oe-core ships in python3-profile (see the "profile" section of
# python3-manifest.json), so "import max.nn" raised ModuleNotFoundError for
# 'cProfile' on an image that had every other dependency below.
RDEPENDS:${PN} += " \
    max-core \
    mojo-compiler \
    python3-mojo \
    libstdc++ \
    python3-click \
    python3-msgspec \
    python3-numpy \
    python3-profile \
    python3-psutil \
    python3-rich \
    python3-typing-extensions \
    python3-asyncio \
    python3-json \
    python3-logging \
    python3-multiprocessing \
    python3-netclient \
    python3-threading \
"
