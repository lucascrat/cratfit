/**
 * Confere o banco: lista tabelas do schema fttcrat e conta linhas das principais.
 * Run: DATABASE_URL=postgres://... node scripts/verify_db.mjs
 */
import 'dotenv/config';
import pg from 'pg';

if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is required');
const pool = new pg.Pool({ connectionString: process.env.DATABASE_URL, ssl: false });

try {
  const { rows } = await pool.query(
    `select table_name, table_type from information_schema.tables where table_schema = 'fttcrat' order by 1`
  );
  console.log(`objetos no schema fttcrat: ${rows.length}`);
  console.log(rows.map(r => `${r.table_name}${r.table_type === 'VIEW' ? ' (view)' : ''}`).join(', '));

  const counts = {};
  for (const t of ['users', 'activities', 'foods', 'muscle_groups', 'exercises', 'meals', 'training_plans']) {
    const r = await pool.query(`select count(*)::int as n from fttcrat.${t}`);
    counts[t] = r.rows[0].n;
  }
  console.log('contagens:', counts);
} finally {
  await pool.end();
}
