CREATE TABLE IF NOT EXISTS codigos (
  chat_id TEXT PRIMARY KEY,
  codigo  TEXT NOT NULL UNIQUE,
  nombre  TEXT NOT NULL,
  vence   INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS vinculos (
  chat_id      TEXT PRIMARY KEY,
  secreto_hash TEXT NOT NULL UNIQUE,
  resumen      TEXT NOT NULL DEFAULT '' -- ultimo resumen enviado: AAAA-MM-DD + a (manana) o b (semana)
);
-- aviso: ultimo umbral avisado, en horas (999 = ninguno)
CREATE TABLE IF NOT EXISTS entregas (
  chat_id TEXT NOT NULL,
  uid     TEXT NOT NULL,
  curso   TEXT NOT NULL,
  titulo  TEXT NOT NULL,
  url     TEXT NOT NULL,
  due     INTEGER NOT NULL,
  aviso   INTEGER NOT NULL DEFAULT 999,
  PRIMARY KEY (chat_id, uid)
);
CREATE INDEX IF NOT EXISTS entregas_due ON entregas (due);
