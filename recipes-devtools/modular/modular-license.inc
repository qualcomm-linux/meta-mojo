# Opt-in for the proprietary Modular binaries, shared by every recipe that
# installs them, including packagegroup-mojo and mojo-image. layer.conf can no
# longer set these globally, so each recipe carries them.

# Deliberately not spelled "commercial_modular". license_flag_matches() appends
# _${PN} and then tests progressive underscore-separated prefixes, so any flag
# starting with "commercial" is satisfied by a bare "commercial" entry, which
# many distros (including this one) already accept. This flag contains no
# underscore, so only itself matches.
LICENSE_FLAGS = "modular-community-license"

# base.bbclass appends this to the skip message when a recipe is skipped for an
# unaccepted LICENSE_FLAGS entry.
LICENSE_FLAGS_DETAILS[modular-community-license] = "The Modular Platform binaries are proprietary and are redistributed under the Modular Community License Terms. Read licenses/LicenseRef-MAX-Platform-Software-License in meta-mojo, then add 'modular-community-license' to LICENSE_FLAGS_ACCEPTED to accept them."

# LicenseRef-MAX-Platform-Software-License lives in this layer, not in oe-core's
# common-licenses. Without this do_populate_lic cannot find it.
LICENSE_PATH += "${LAYERDIR_mojo-layer}/licenses"
