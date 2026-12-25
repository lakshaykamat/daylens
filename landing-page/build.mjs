import { cp, mkdir, readFile, rm, access } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { resolve } from 'node:path';

const root = fileURLToPath(new URL('.', import.meta.url));
const out = resolve(root, 'dist');
const files = ['index.html', 'styles.css', 'site.js', 'public/assets'];
const html = await readFile(resolve(root, 'index.html'), 'utf8');
for (const match of html.matchAll(/(?:src|href)="\.\/([^"]+)"/g)) {
  await access(resolve(root, match[1]));
}
await rm(out, { recursive: true, force: true });
await mkdir(out, { recursive: true });
for (const file of files) {
  await cp(resolve(root, file), resolve(out, file), { recursive: true });
}
console.log('Built static site in landing-page/dist');
