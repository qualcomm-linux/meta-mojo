# Copyright (c) 2026 Qualcomm Innovation Center, Inc. All rights reserved.
#
# SPDX-License-Identifier: MIT

from oeqa.runtime.case import OERuntimeTestCase
from oeqa.core.decorator.depends import OETestDepends
from oeqa.runtime.decorator.package import OEHasPackage

# Shipped by mojo-samples, which packagegroup-mojo-runtime pulls in.
SAMPLES = '/usr/share/mojo/samples'


class MojoTest(OERuntimeTestCase):

    @OETestDepends(['ssh.SSHTest.test_ssh'])
    @OEHasPackage(['mojo-compiler'])
    def test_mojo_version(self):
        status, output = self.target.run('mojo --version')
        msg = 'mojo --version failed, output: %s' % output
        self.assertEqual(status, 0, msg=msg)

        msg = 'mojo --version did not report a Mojo version, output: %s' % output
        self.assertIn('Mojo', output, msg=msg)

        # The wrapper puts ${MODULAR_ROOT}/bin on PATH so the driver can find
        # modular-crashpad-handler. Without that the driver still works but
        # warns on every single invocation.
        msg = 'mojo warned about Crashpad, so the wrapper PATH is wrong: %s' % output
        self.assertNotIn('Crashpad', output, msg=msg)

    @OETestDepends(['mojo.MojoTest.test_mojo_version'])
    @OEHasPackage(['mojo-compiler'])
    @OEHasPackage(['gcc'])
    def test_mojo_build_and_run(self):
        # The real test of the toolchain. "mojo --version" passes even when the
        # Mojo import path is unresolvable, and the bundled lld needs a target
        # libc, crt objects and a compiler driver to link against -- which is
        # why this gates on gcc (from packagegroup-core-buildessential) and not
        # on mojo-compiler alone.
        try:
            cmd = 'mojo build %s/hello.mojo -o /tmp/mojo-hello' % SAMPLES
            status, output = self.target.run(cmd)
            msg = 'mojo build failed, output: %s' % output
            self.assertEqual(status, 0, msg=msg)

            status, output = self.target.run('/tmp/mojo-hello')
            msg = 'the compiled binary failed to run, output: %s' % output
            self.assertEqual(status, 0, msg=msg)

            msg = 'unexpected output from the compiled binary: %s' % output
            self.assertIn('Hello from Mojo on OpenEmbedded', output, msg=msg)
        finally:
            self.target.run('rm -f /tmp/mojo-hello')

    @OETestDepends(['ssh.SSHTest.test_ssh'])
    @OEHasPackage(['python3-max'])
    def test_max_python_import(self):
        # Covers max, max.graph and max.nn. max.graph is the one that needs
        # python3-mojo, a pure-Python dependency derivable from no SONAME.
        status, output = self.target.run('python3 %s/max_graph_smoke.py' % SAMPLES)
        msg = 'the MAX import check failed, output: %s' % output
        self.assertEqual(status, 0, msg=msg)

    @OETestDepends(['ssh.SSHTest.test_ssh'])
    @OEHasPackage(['mojo-compiler'])
    def test_lld_is_private(self):
        # mojo-compiler deliberately does not install ${bindir}/lld: its copy is
        # 114MB and ${bindir}/lld belongs to meta-clang's lld package. The driver
        # finds its own at <root>/bin/lld instead.
        #
        # This deliberately does NOT assert that ${bindir}/lld is absent. On a
        # clang/lld distro an image with an on-target toolchain legitimately has
        # meta-clang's lld there -- on-target testing found exactly that, and an
        # earlier version of this test wrongly called it a leak. What must hold
        # is that mojo's copy exists and that the two are distinct files, so
        # mojo-compiler never collided with or overwrote the system linker.
        #
        # That mojo-compiler ships no ${bindir}/lld at all is a build-time
        # property of its FILES, checkable with
        # "oe-pkgdata-util list-pkg-files mojo-compiler"; a runtime test cannot
        # own it, because it cannot tell which package a path came from.
        status, private = self.target.run('ls -1 /usr/lib*/modular/bin/lld')
        msg = 'the private lld is missing, output: %s' % private
        self.assertEqual(status, 0, msg=msg)
        private = private.strip().splitlines()[0]

        status, system = self.target.run('command -v lld')
        if status != 0:
            # No lld on PATH at all, so nothing could have collided with it.
            return
        system = system.strip()

        # test -ef compares device and inode, so this catches a copy installed
        # over the system linker as well as a hardlink to it.
        status, _ = self.target.run('test "%s" -ef "%s"' % (system, private))
        msg = ('the lld on PATH (%s) is the same file as mojo-compiler\'s '
               'private copy (%s); it must stay private' % (system, private))
        self.assertNotEqual(status, 0, msg=msg)
