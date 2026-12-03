SUMMARY = "Sample image exercising the Modular Platform on target"
DESCRIPTION = "core-image-base plus the whole Modular stack and an on-target \
toolchain, so the Mojo compiler, the MAX engine and the MAX Python API can be \
exercised under qemu or on real hardware. The oeqa runtime test named in \
TEST_SUITES below is what verifies them."

require recipes-core/images/core-image-base.bb

require recipes-devtools/modular/modular-license.inc

COMPATIBLE_HOST = "(x86_64|aarch64).*-linux"
COMPATIBLE_HOST:libc-musl = "null"
COMPATIBLE_HOST:linux-gnux32 = "null"

IMAGE_INSTALL += "packagegroup-mojo"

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

# The Modular aarch64 wheels are not baseline-ARMv8.0-A binaries. The mojo
# driver contains ~30,700 LDAPR/LDAPRB (FEAT_LRCPC, ARMv8.3-A), ~4,600 LSE
# atomics (ARMv8.1-A) and 532 UDOT (ARMv8.2-A dotprod) sites. qemuarm64 sets
# QB_CPU = "-cpu cortex-a57", which is ARMv8.0-A, so the driver dies with SIGILL
# before printing anything -- "Illegal instruction (core dumped)" from even
# "mojo --help".
#
# cortex-a76 is the oldest qemu CPU model verified to run it. ARMv8.2-A on its
# own is not sufficient: a64fx is ARMv8.2-A but has no FEAT_LRCPC and still
# faults, so LDAPR is the binding constraint. neoverse-n1 and "max" also work;
# use "-cpu max" if a future wheel raises the requirement again.
#
# This is set on the image rather than in the machine configuration because it
# is a property of the binaries this image installs, not of qemuarm64.
# QB_CPU_KVM is deliberately left alone: it is "-cpu host", so under KVM the
# requirement becomes one on the physical CPU, which no setting here can change.
QB_CPU:aarch64 = "-cpu cortex-a76"

# Replaces BASICTESTSUITE. ping and ssh are not optional extras:
# ssh.SSHTest.test_ssh declares OETestDepends on ping.PingTest.test_ping, and
# every case in lib/oeqa/runtime/cases/mojo.py depends on test_ssh in turn.
TEST_SUITES = "ping ssh mojo"
