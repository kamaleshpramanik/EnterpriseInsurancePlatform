#!/bin/sh
set -e
# Apply database migrations (creates tables and seed pricing rules), then start Django.
python manage.py migrate --noinput
exec python manage.py runserver 0.0.0.0:8000
