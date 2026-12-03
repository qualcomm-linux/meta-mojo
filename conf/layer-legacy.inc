# layer.conf settings for bitbake releases that predate LAYERNAME, included
# from conf/layer.conf only when running under one of them.

BBPATH .= ":${LAYERDIR}"

BBFILES += "${LAYERDIR}/recipes-*/*/*.bb ${LAYERDIR}/recipes-*/*/*.bbappend"

BBFILE_COLLECTIONS += "mojo-layer"
BBFILE_PATTERN_mojo-layer := "^${LAYERDIR}/"
BBFILE_PRIORITY_mojo-layer = "7"

LAYERVERSION_mojo-layer = "1"
LAYERDEPENDS_mojo-layer = "core meta-python"
LAYERSERIES_COMPAT_mojo-layer = "wrynose blacksail"

# Newer bitbake sets this for every layer; modular-license.inc relies on it.
LAYERDIR_mojo-layer := "${LAYERDIR}"
