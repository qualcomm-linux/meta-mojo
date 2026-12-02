#!/bin/sh
# Copyright (c) 2024-2026 Qualcomm Innovation Center, Inc. All rights reserved.
# SPDX-License-Identifier: MIT

# The mojo driver does not locate its own assets. Run in-place without these
# variables and it fails with "unable to locate module 'std'", even though
# "mojo --version" still succeeds. Upstream's pip console script injects the
# same set from mojo/run.py::_sdk_default_env(); because _mojo_env() is
# _sdk_default_env() | dict(os.environ), an ambient environment is the
# supported way to supply them.
#
# @MODULAR_ROOT@ is substituted at do_install time from ${MODULAR_ROOT}
# (modular-common.inc), so there is one source of truth for this path.
MODULAR_ROOT="@MODULAR_ROOT@"

export MODULAR_MAX_PACKAGE_ROOT="${MODULAR_ROOT}"
export MODULAR_MOJO_MAX_PACKAGE_ROOT="${MODULAR_ROOT}"
export MODULAR_MOJO_MAX_IMPORT_PATH="${MODULAR_ROOT}/lib/mojo"
export MODULAR_MOJO_MAX_DRIVER_PATH="${MODULAR_ROOT}/bin/mojo"

# Puts modular-crashpad-handler and lld on PATH. Without this the driver still
# works but prints "Failed to initialize Crashpad" on every invocation.
PATH="${MODULAR_ROOT}/bin:${PATH}"
export PATH

exec "${MODULAR_ROOT}/bin/mojo" "$@"
