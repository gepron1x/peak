#!/usr/bin/env bash
# Статический анализ SQL-файлов (sqlfluff, диалект PostgreSQL).
# Установка: pip install -r scripts/requirements-sqlfluff.txt
set -euo pipefail

cd "$(dirname "$0")/.."

SQLFLUFF_BIN="${SQLFLUFF:-sqlfluff}"

if ! command -v "$SQLFLUFF_BIN" >/dev/null 2>&1; then
    echo "sqlfluff не найден. Установите: pip install -r scripts/requirements-sqlfluff.txt" >&2
    exit 2
fi

paths=("src/main/resources/db/migration")
if [ -d "database/schema" ]; then
    paths+=("database/schema")
fi

exec "$SQLFLUFF_BIN" lint "${paths[@]}" "$@"
