// node delo.js <tek.log of suznji.js>: on what the slaves spent their time, out of all lines of "slave info".
const l = require('fs').readFileSync(process.argv[2], 'utf8').split('\n'), c = {}, w = {}; let n = 0;
for (const x of l) {
    const m = /\]: (\w+) (\w+) \| ([^|]*) \| bag \d+ load \d+( cool \d+)? \| ([^ ]*)\/(\w+) (\d+)\/(\d+)( seeking \d+)?/.exec(x);
    if (!m) continue;
    n++;
    const k = m[2] + ' ' + m[3].replace(/ \d+$/, ''), key = m[5];
    c[k] = (c[k] || 0) + 1;
    const s = key.startsWith('near2.3') ? 'to chest' : key.startsWith('op') ? 'to work' : key.startsWith('leg') || key.startsWith('near1.9') ? 'to shaft' : key ? 'other' : 'at work', kk = m[2] + ' ' + s + ' ' + m[6] + (m[9] ? ' seeking' : '');
    w[kk] = (w[kk] || 0) + 1;
}
const top = o => Object.entries(o).sort((a, b) => b[1] - a[1]).slice(0, 14).map(([k, v]) => k + ' ' + (100 * v / n).toFixed(1) + ' %').join(' | ');
console.log(top(c) + '\n' + top(w));
