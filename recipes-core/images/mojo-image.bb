SUMMARY = "Sample image exercising the Modular Platform on target"
DESCRIPTION = "core-image-base plus the whole Modular stack and an on-target \
toolchain, so the Mojo compiler, the MAX engine and the MAX Python API can be \
exercised under qemu or on real hardware. The oeqa runtime test named in \
TEST_SUITES below is what verifies them."

require recipes-core/images/core-image-base.bb

LICENSE_FLAGS = "modular-community-license"

# Mirrors modular-common.inc, including why musl and x32 are separate
# overrides: COMPATIBLE_HOST is re.match()-ed and unanchored, so
# "x86_64-poky-linux-gnux32" would otherwise match and land 64-bit wheels in a
# 32-bit-pointer rootfs. Unlike packagegroup-mojo this recipe is not allarch --
# image.bbclass sets PACKAGE_ARCH to MACHINE_ARCH -- so the check works here.
COMPATIBLE_HOST = "(x86_64|aarch64).*-linux"
COMPATIBLE_HOST:libc-musl = "null"
COMPATIBLE_HOST:linux-gnux32 = "null"

IMAGE_INSTALL += "packagegroup-mojo"

# testimage drives the target over ssh and logs in as root. Set here rather
# than relying on the distro's EXTRA_IMAGE_FEATURES so this image is testable
# under any distro configuration. Spelled out individually because
# "debug-tweaks" is no longer a valid image feature -- image.bbclass lists these
# four in IMAGE_FEATURES[validitems] instead. Appropriate for a sample and test
# image; do not copy into a production image.
IMAGE_FEATURES += " \
    ssh-server-dropbear \
    allow-empty-password \
    empty-root-password \
    allow-root-login \
    post-install-logging \
"

# The stack is ~600MB installed before the -gpu and -nixl splits are excluded,
# and the toolchain adds more; the measured runtime-only rootfs was 3.03GiB.
# This is headroom above content so the ext4 does not overflow during install.
IMAGE_ROOTFS_EXTRA_SPACE = "2097152"

# qemuboot.bbclass defaults to "-m 256". The mojo driver alone is a 139MB
# binary and "mojo build" needs considerably more than that.
QB_MEM = "-m 4096"

# Replaces BASICTESTSUITE. ping and ssh are not optional extras:
# ssh.SSHTest.test_ssh declares OETestDepends on ping.PingTest.test_ping, and
# every case in lib/oeqa/runtime/cases/mojo.py depends on test_ssh in turn.
TEST_SUITES = "ping ssh mojo"
