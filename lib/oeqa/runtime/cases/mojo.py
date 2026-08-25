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
        # mojo-compiler deliberately does not install ${bindir}/lld: it is 114MB
        # and would collide with meta-clang's lld. The driver finds it at
        # <root>/bin/lld instead. Neither half of this is visible at build time,
        # and a future packaging change could undo it by accident.
        status, output = self.target.run('command -v lld')
        msg = 'lld leaked onto PATH at %s; it must stay private' % output
        self.assertNotEqual(status, 0, msg=msg)

        # Glob rather than a hardcoded libdir so this holds wherever
        # ${libdir}/modular lands.
        status, output = self.target.run('ls /usr/lib*/modular/bin/lld')
        msg = 'the private lld is missing, output: %s' % output
        self.assertEqual(status, 0, msg=msg)
