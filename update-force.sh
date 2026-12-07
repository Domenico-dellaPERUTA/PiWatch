#!/bin/bash
set -e

echo "🚀 Avvio pull GitHub ..."
cd ~/docker/pi-watch
git pull origin main
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --pull always