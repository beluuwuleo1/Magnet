package app.magnet.chat.core

internal object NpmLaunchShell {
    val preload = """
        const cp = require('node:child_process');
        const fs = require('node:fs');
        const prefix = process.env.PREFIX;
        if (prefix && fs.existsSync(prefix + '/etc/aether-shims.sh')) {
          const spawn = cp.spawn;
          const linker = process.arch === 'arm64' || process.arch === 'x64' ? '/system/bin/linker64' : '/system/bin/linker';
          cp.spawn = function(command, args, options) {
            if ((command === 'sh' || command === '/system/bin/sh') && Array.isArray(args) && args[0] === '-c' && typeof args[1] === 'string') {
              return spawn.call(this, linker, [prefix + '/bin/bash', '-c', '. "${'$'}PREFIX/etc/aether-shims.sh"; eval "${'$'}1"', 'aether-npm', args[1]], options);
            }
            return spawn.apply(this, arguments);
          };
        }
    """.trimIndent() + "\n"
}
