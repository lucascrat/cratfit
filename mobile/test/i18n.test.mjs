// npm test. Todo texto marcado com tr()/trKey() tem tradução em inglês e espanhol, com as mesmas partes {0}.
import test from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.join(import.meta.dirname, '..', 'src');
const en = JSON.parse(fs.readFileSync(path.join(ROOT, 'i18n', 'en.json'), 'utf8'));
const es = JSON.parse(fs.readFileSync(path.join(ROOT, 'i18n', 'es.json'), 'utf8'));

function texts() {
  const found = new Set();
  for (const f of fs.readdirSync(ROOT, { recursive: true })) {
    if (!/\.(ts|tsx)$/.test(f)) continue;
    const code = fs.readFileSync(path.join(ROOT, f), 'utf8');
    for (const m of code.matchAll(/\btr(?:Key)?\(\s*(['"])((?:\\.|(?!\1).)*)\1/g)) found.add(m[2].replace(/\\(['"\\])/g, '$1'));
  }
  return [...found];
}

test('todo texto da tela tem inglês e espanhol', () => {
  const all = texts();
  assert.ok(all.length > 30, 'achou poucos textos: o padrão de busca quebrou?');
  assert.deepStrictEqual(all.filter((t) => !en[t]), [], 'faltam em en.json');
  assert.deepStrictEqual(all.filter((t) => !es[t]), [], 'faltam em es.json');
});

test('traduções com as mesmas partes variáveis', () => {
  const marks = (s) => (s.match(/\{\d+\}/g) || []).sort().join();
  for (const t of texts()) {
    assert.strictEqual(marks(en[t]), marks(t.split('##')[0]), t);
    assert.strictEqual(marks(es[t]), marks(t.split('##')[0]), t);
  }
});
