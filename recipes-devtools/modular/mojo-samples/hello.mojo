#
# Copyright (c) 2026 Qualcomm Innovation Center, Inc. All rights reserved.
#
# SPDX-License-Identifier: MIT
#

# Minimal Mojo program for on-target smoke testing. meta-mojo's oeqa runtime
# test compiles and runs this, and it ships on mojo-image so the same check can
# be repeated by hand:
#
#     mojo build /usr/share/mojo/samples/hello.mojo -o /tmp/hello && /tmp/hello
#
# Compiling this at all is the real test of the toolchain: "mojo --version"
# succeeds even when the Mojo import path is unresolvable, and the bundled lld
# needs a target libc, crt objects and a compiler driver to link against.
#
# "def main()" is the entry-point form verified against the 1.0.0 driver this
# layer packages.

def main():
    print("Hello from Mojo on OpenEmbedded")
