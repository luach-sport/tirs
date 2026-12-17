// Prepares www/ for packaging: bundles the Capacitor runtime, stamps the version, and (in the CI build) rewrites the
// app's scripts for old Android WebViews (Chrome 61), so the app also runs on old phones that never updated.
import { writeFileSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { build, transform } from 'esbuild';

const root = process.cwd();
const www = join(root, 'www');

await build({
  entryPoints: [join(root, 'scripts', 'cap-entry.js')],
  bundle: true,
  format: 'iife',
  minify: true,
  target: ['chrome61'],
  outfile: join(www, 'cap-runtime.js')
});
console.log('cap-runtime.js built');

const info = { version: process.env.APP_VERSION || '1.0', build: process.env.GITHUB_RUN_NUMBER || 'dev' };
writeFileSync(join(www, 'js', 'version.js'), 'window.TIRS_VERSION = ' + JSON.stringify(info) + ';\n');
console.log('version', info.version, 'build', info.build);

if (process.env.CI) {
  const walk = (d) => readdirSync(d).flatMap((n) => { const p = join(d, n); return statSync(p).isDirectory() ? walk(p) : [p]; });
  let n = 0;
  for (const f of walk(join(www, 'js')).filter((p) => p.endsWith('.js'))) {
    const out = await transform(readFileSync(f, 'utf8'), { loader: 'js', target: 'chrome61', charset: 'utf8' });
    writeFileSync(f, out.code);
    n++;
  }
  console.log('scripts made compatible with Chrome 61:', n);
}
