SUMMARY = "Sample Mojo and MAX programs for on-target smoke testing"
DESCRIPTION = "A minimal Mojo program and a MAX Python import check, installed \
under ${datadir}/mojo/samples. meta-mojo's oeqa runtime test runs these, and \
they ship on mojo-image so the same checks can be repeated by hand at a \
console."
HOMEPAGE = "https://www.modular.com/"

# This recipe's own files, unlike the rest of this layer, so it carries no
# LICENSE_FLAGS and no Modular license obligation.
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = " \
    file://hello.mojo \
    file://max_graph_smoke.py \
"

S = "${UNPACKDIR}"

inherit allarch

# Deliberately no RDEPENDS on mojo-compiler or python3-max. The samples are
# inert text without them, but declaring it would gate an MIT-licensed data
# package behind modular-community-license for no benefit: the only things that
# pull this package in are packagegroup-mojo and mojo-image, and both already
# carry the flag.

do_install() {
    install -d ${D}${datadir}/mojo/samples
    install -m 0644 ${UNPACKDIR}/hello.mojo ${D}${datadir}/mojo/samples/
    install -m 0644 ${UNPACKDIR}/max_graph_smoke.py ${D}${datadir}/mojo/samples/
}

FILES:${PN} = "${datadir}/mojo/samples"
