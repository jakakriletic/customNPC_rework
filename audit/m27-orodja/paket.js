// The packaged JAR with all mods of the owner's server, and of his client. node paket.js streznik <folder> [min] [-Dx=y ...] keeps a server open that takes commands like svet.js
// ("node svet.js" do): <folder>/ukazi, <folder>/tek.log; node paket.js klient <folder> <script> <port> [name] [-Dx=y ...] joins it and plays a script of SlaveHarness.
const fs = require('fs'), path = require('path'), { spawn } = require('child_process');
const R = path.resolve(__dirname, '..', '..', '..', '..').replace(/\\/g, '/'), [what, folder, ...rest] = process.argv.slice(2), K = R + '/.overnight/' + folder, java = R + '/.tools/jdk8/bin/java.exe', D = rest.filter(x => x.startsWith('-D')), o = rest.filter(x => !x.startsWith('-D'));
const env = { ...process.env }; delete env.NoDefaultCurrentDirectoryInExePath;
if (what === 'streznik') {
  const p = spawn(java, ['-Xmx4G', '-Dfml.queryResult=confirm', ...D, '-jar', 'forge-1.12.2-14.23.5.2855.jar', 'nogui'], { cwd: K, env }), out = fs.createWriteStream(K + '/tek.log'), box = K + '/ukazi';
  p.stdout.on('data', d => out.write(d)); p.stderr.on('data', d => out.write(d)); fs.rmSync(box, { force: true });
  setInterval(() => { try { if (fs.existsSync(box)) { const t = fs.readFileSync(box, 'utf8'); fs.rmSync(box); for (const c of t.split('\n').filter(Boolean)) { out.write('>>> ' + c + '\n'); p.stdin.write(c + '\n'); } } } catch (e) { } }, 200);
  setTimeout(() => p.stdin.write('stop\n'), (o[0] || 40) * 60000); p.on('exit', c => { console.log('server ended', c); process.exit(0); });
} else {
  const I = 'C:/Users/jakak/curseforge/minecraft/Install', V = 'forge-14.23.5.2859', read = v => JSON.parse(fs.readFileSync(`${I}/versions/${v}/${v}.json`)), f = read(V), m = read('1.12.2'), seen = new Set(), cp = [];
  for (const l of f.libraries.concat(m.libraries)) { const [g, a, v, c] = l.name.split(':'); if (l.natives || c && c.startsWith('natives') || l.rules && !l.rules.some(r => r.action === 'allow' && (!r.os || r.os.name === 'windows')) || seen.has(g + a)) continue; const j = `${I}/libraries/${g.replace(/\./g, '/')}/${a}/${v}/${a}-${v}${c ? '-' + c : ''}.jar`; if (fs.existsSync(j)) { seen.add(g + a); cp.push(j); } }
  cp.push(`${I}/versions/1.12.2/1.12.2.jar`);
  const log = fs.openSync(K + '/klient.log', 'w'), p = spawn(java, ['-Xmx5G', '-Xms2G', `-Djava.library.path=${I}/natives/${V}`, '-Dfml.ignoreInvalidMinecraftCertificates=true', '-Dfml.ignorePatchDiscrepancies=true', '-Dfml.queryResult=confirm', '-Dfml.readTimeout=180', '-Drework.slaves=' + o[0], '-Drework.slaves.world=server', ...D, '-cp', cp.join(';'), f.mainClass, '--username', o[2] || 'QA_Poveljnik', '--version', V, '--gameDir', K, '--assetsDir', I + '/assets', '--assetIndex', m.assets, '--uuid', '00000000000000000000000000000001', '--accessToken', '0', '--userType', 'legacy', '--tweakClass', 'net.minecraftforge.fml.common.launcher.FMLTweaker', '--versionType', 'Forge', '--width', '1280', '--height', '720', '--server', '127.0.0.1', '--port', o[1]], { cwd: K, env, stdio: ['ignore', log, log] });
  const lim = setTimeout(() => p.kill(), 900000); p.on('exit', c => { clearTimeout(lim); console.log('client ended', c); });
}
