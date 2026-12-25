import assert from 'node:assert/strict';
import test from 'node:test';

import { acceptFix, haversineM } from '../src/util/gps.ts';

// ruído repetível
let seed = 7;
const rand = () => ((seed = (seed * 16807) % 2147483647) / 2147483647) - 0.5;
const M = 1 / 111320; // graus por metro, no equador

function record(fixes, cycling = false) {
  let last, distance = 0;
  for (const fix of fixes) {
    const ok = acceptFix(last, fix, cycling, false);
    if (!ok) continue;
    distance += ok.step;
    last = fix;
  }
  return distance;
}

const walk = (seconds, speed, noise, accuracy) => Array.from({ length: seconds }, (_, i) => ({
  lat: rand() * noise * M, lng: (i * speed + rand() * noise) * M, timestamp: i * 1000, accuracy, speed,
}));

test('corrida de 600 m com ruído mede com menos de 3% de erro', () => {
  const d = record(walk(201, 3, 4, 8));
  assert.ok(Math.abs(d - 600) < 18, `mediu ${d}`);
});

test('parado por 5 minutos não soma distância', () => {
  assert.ok(record(walk(300, 0, 12, 10).map((f) => ({ ...f, speed: 0.1 }))) < 5);
});

test('ignora sinal fraco e salto', () => {
  const fixes = walk(20, 3, 0, 8);
  fixes[5] = { ...fixes[5], lat: 500 * M }; // salto
  fixes[9] = { ...fixes[9], lat: 80 * M, accuracy: 60 }; // sinal fraco
  assert.ok(Math.abs(record(fixes) - 57) < 4);
  assert.ok(haversineM(fixes[0], fixes[1]) > 2.9);
});
