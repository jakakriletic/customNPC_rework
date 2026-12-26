// Real speech without the game: Piper says the sentences, whisper-server writes them down. node glas.js <voice folder> [noise 0..1] [length_scale] ; STAVKI=file with sentences, ISTI=1 the same recordings again, PROMPT, DODATNO=more options of the server; prints what was said, what was heard, how long it took.
const fs = require('fs'), path = require('path'), http = require('http'), { spawn, spawnSync } = require('child_process');
const V = path.resolve(process.argv[2]), noise = +(process.argv[3] || 0), pace = process.argv[4] || '1.0', T = path.join(V, '..', 'poskus'); fs.mkdirSync(T, { recursive: true });
const S = (process.env.STAVKI ? fs.readFileSync(process.env.STAVKI, 'utf8') : `Gregor, okoli vasi mi zgradi lesen zid in postavi stražne stolpe.
Hočem, da mi okoli vasi zgradiš tak lesen zid, pa postavi še vočtaverje.
Zberi mi deset vitezov in pet lokostrelcev.
Naredi mi novo cerkev, kamnito, z visokim zvonikom in lepimi okni.
Ej Gregor, dej mi nared en lesen zid okol vasi pa postav stražne stolpe.
Kako kaže gradnja? Koliko sužnjev dela v rudniku?
Napadi zimske vojake na severu, sto korakov od tod.
Vrata naj bodo širša, potem pa začni graditi.
Postavi skrinjo za sužnje zraven mlina.
Pridi sem k meni in mi sledi.`).split('\n').filter(Boolean);
const find = (d, n, k = 3) => { for (const f of fs.readdirSync(d, { withFileTypes: true })) { if (f.isFile() && f.name === n) return path.join(d, f.name); } if (k) for (const f of fs.readdirSync(d, { withFileTypes: true })) if (f.isDirectory()) { const r = find(path.join(d, f.name), n, k - 1); if (r) return r; } };
const PROMPT = process.env.PROMPT !== undefined ? process.env.PROMPT : 'Gregor, gospodar, general, vojska, sužnji, lesen zid okoli vasi, stražni stolp, watchtower, cerkev, grad, obzidje, vrata, skrinja, gozd, rudnik, načrt, predogled, napadi, sledi mi.';
const CTX = +(process.env.CTX || 0);
const ask = (port, wav) => new Promise((ok, no) => { const b = 'x' + Date.now(), P = (n, v) => `--${b}\r\nContent-Disposition: form-data; name="${n}"\r\n\r\n${v}\r\n`;
  const body = Buffer.concat([Buffer.from(P('language', 'sl') + P('response_format', 'json') + P('temperature', '0.0') + (CTX ? P('audio_ctx', Math.min(1500, Math.ceil(((wav.length - 44) / 32000 * 50 + CTX) / 64) * 64)) : '') + P('prompt', PROMPT) + `--${b}\r\nContent-Disposition: form-data; name="file"; filename="a.wav"\r\nContent-Type: audio/wav\r\n\r\n`), wav, Buffer.from(`\r\n--${b}--\r\n`)]);
  const r = http.request({ host: '127.0.0.1', port, path: '/inference', method: 'POST', headers: { 'Content-Type': 'multipart/form-data; boundary=' + b, 'Content-Length': body.length } }, a => { let s = ''; a.setEncoding('utf8'); a.on('data', d => s += d); a.on('end', () => { try { ok(JSON.parse(s).text.trim()); } catch (e) { ok('?? ' + s.slice(0, 200)); } }); }); r.on('error', no); r.end(body); });
// Silence round the speech, in ms: PRED before, PO after.
const quiet = w => { const a = (process.env.PRED || 0) * 32, b = (process.env.PO || 0) * 32, d = w.subarray(w.indexOf('data') + 8), h = Buffer.from(w.subarray(0, 44)); h.write('fmt ', 12); h.writeUInt32LE(16, 16); h.writeUInt16LE(1, 20); h.writeUInt16LE(1, 22); h.writeUInt32LE(16000, 24); h.writeUInt32LE(32000, 28); h.writeUInt16LE(2, 32); h.writeUInt16LE(16, 34); h.write('data', 36); h.writeUInt32LE(d.length + a + b, 40); h.writeUInt32LE(d.length + a + b + 36, 4); return Buffer.concat([h, Buffer.alloc(a), d, Buffer.alloc(b)]); };
const words = s => s.toLowerCase().replace(/[^\p{L}\p{N} ]/gu, ' ').split(/\s+/).filter(Boolean);
const wrong = (a, b) => { a = words(a); b = words(b); let p = b.map((_, i) => i + 1); p.unshift(0); a.forEach((x, i) => { let d = p[0]; p[0] = i + 1; b.forEach((y, j) => { const t = p[j + 1]; p[j + 1] = Math.min(t + 1, p[j] + 1, d + (x === y ? 0 : 1)); d = t; }); }); return p[b.length]; };
(async () => {
  const exe = find(V, 'piper.exe'), voice = find(V, 'sl_SI-artur-medium.onnx'), W = [];
  let t = Date.now(); const old = process.env.ISTI && fs.existsSync(path.join(T, S.length - 1 + '.wav')); if (old) S.forEach((_, i) => W.push(fs.readFileSync(path.join(T, i + '.wav'))));
  const p = old ? { stdout: '', stderr: '' } : spawnSync(exe, ['--model', voice, '--output_dir', T, '--length_scale', pace, '--quiet'], { cwd: path.dirname(exe), input: S.join('\n') + '\n', encoding: 'utf8' });
  const files = p.stdout.split(/\r?\n/).filter(Boolean); console.log('piper', p.status, p.stderr.slice(0, 300), files.length, 'files,', Date.now() - t, 'ms');
  files.forEach((f, i) => { const o = path.join(T, i + '.wav'); const a = ['-v', 'error', '-y', '-i', f]; if (noise) a.push('-f', 'lavfi', '-i', `anoisesrc=color=pink:amplitude=${noise}:r=22050`, '-filter_complex', '[0][1]amix=inputs=2:duration=first:normalize=0'); a.push('-ar', '16000', '-ac', '1', o); const r = spawnSync('ffmpeg', a, { encoding: 'utf8' }); if (r.stderr) console.log(r.stderr); fs.rmSync(f); W.push(fs.readFileSync(o)); });
  const ws = find(V, 'whisper-server.exe'), model = find(V, 'ggml-large-v3-turbo-q5_0.bin'), port = 5099; const log = fs.openSync(path.join(T, 'whisper.log'), 'w'); t = Date.now();
  const w = spawn(ws, ['-m', model, '--host', '127.0.0.1', '--port', '' + port, '-l', 'sl', '-t', process.env.NITI || '4', ...(process.env.DODATNO || '').split(' ').filter(Boolean)], { cwd: path.dirname(ws), stdio: ['ignore', log, log] });
  let all = 0, bad = 0;
  try { for (let i = 0; i < W.length; i++) { let r; for (let k = 0; ; k++) { const t1 = Date.now(); try { r = await ask(port, quiet(W[i])); if (!i) console.log('first answer after start', Date.now() - t, 'ms'); const e = wrong(S[i], r); all += words(S[i]).length; bad += e; console.log(`${Date.now() - t1} ms, ${e} wrong\n  < ${S[i]}\n  > ${r}`); break; } catch (e) { if (k > 100 || w.exitCode !== null) throw new Error('whisper ' + w.exitCode + ' ' + e); await new Promise(r => setTimeout(r, 300)); } } } console.log('wrong words', bad, 'of', all); }
  finally { w.kill(); }
})();
