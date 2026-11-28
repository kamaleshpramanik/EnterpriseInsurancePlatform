#!/bin/sh
set -e
# Wait for PostgreSQL service to be ready (using netcat for TCP check)
HOST="${DB_HOST:-postgres}"
PORT=${DB_PORT:-5432}
while ! nc -z "$HOST" "$PORT"; do
  echo "Waiting for PostgreSQL at $HOST:$PORT..."
  sleep 2
done
# Exec the Java application
exec java -jar /app/app.jar