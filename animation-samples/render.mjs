// Frame-by-frame capture: node render.mjs <scene> [fps] [--preview seconds]
// Serves this folder over HTTP, calls window.seek(frame/fps) for each frame, pipes PNGs into ffmpeg.
import { chromium } from 'playwright';
import { spawn } from 'node:child_process';
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

const root = path.dirname(new URL(import.meta.url).pathname);
const scene = process.argv[2];
const fps = Number(process.argv[3] || 30);
const previewIdx = process.argv.indexOf('--preview');
const previewSec = previewIdx > 0 ? Number(process.argv[previewIdx + 1]) : null;
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.css': 'text/css', '.json': 'application/json' };
const server = http.createServer((req, res) => {
  const p = path.join(root, decodeURIComponent(new URL(req.url, 'http://x').pathname));
  if (!p.startsWith(root) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) { res.writeHead(404); return res.end(); }
  res.writeHead(200, { 'content-type': types[path.extname(p)] || 'application/octet-stream' });
  fs.createReadStream(p).pipe(res);
}).listen(0);
const port = server.address().port;

const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
const page = await browser.newPage({ viewport: { width: 1080, height: 1920 }, deviceScaleFactor: 1 });
page.on('console', m => console.log('[page]', m.text()));
page.on('pageerror', e => { console.error('[pageerror]', e.message); process.exitCode = 1; });
await page.goto(`http://127.0.0.1:${port}/${scene}/index.html?render`);
await page.waitForFunction(() => window.READY);
await page.evaluate(() => window.READY);
const duration = previewSec ?? await page.evaluate(() => window.DURATION);
const frames = Math.round(duration * fps);
const out = path.join(root, 'out', `${scene}${previewSec ? '-preview' : ''}.mp4`);
fs.mkdirSync(path.dirname(out), { recursive: true });
const ff = spawn('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'image2pipe', '-framerate', String(fps), '-i', '-',
  '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', '-preset', 'medium', '-movflags', '+faststart', '-r', String(fps), out],
  { stdio: ['pipe', 'inherit', 'inherit'] });
const stage = page.locator('#stage');
for (let i = 0; i < frames; i++) {
  await page.evaluate(t => window.seek(t), i / fps);
  const buf = await stage.screenshot({ type: 'png' });
  if (!ff.stdin.write(buf)) await new Promise(r => ff.stdin.once('drain', r));
}
ff.stdin.end();
await new Promise(r => ff.on('close', r));
await browser.close(); server.close();
console.log(`${out} (${frames} frames)`);
