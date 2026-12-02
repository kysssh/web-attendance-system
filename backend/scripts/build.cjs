const { spawnSync } = require('node:child_process');
const { resolve } = require('node:path');

const windows = process.platform === 'win32';
const executable = windows ? 'cmd.exe' : './mvnw';
const args = windows ? ['/d', '/c', '.\\mvnw.cmd clean verify'] : ['clean', 'verify'];
const maven = spawnSync(executable, args, {
    cwd: resolve(__dirname, '..'),
    stdio: 'inherit',
});

if (maven.error) throw maven.error;
process.exitCode = maven.status ?? 1;
