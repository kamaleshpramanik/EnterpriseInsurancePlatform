#!/bin/sh
set -e
# Wait for PostgreSQL to accept TCP connections, then start the app.
HOST="${DB_HOST:-postgres}"
PORT="${DB_PORT:-5432}"
until nc -z "$HOST" "$PORT"; do
  echo "Waiting for PostgreSQL at $HOST:$PORT..."
  sleep 2
done
exec java ${JAVA_OPTS} -jar /app/app.jar
