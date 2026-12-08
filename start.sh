#!/bin/bash
set -e

# Colori per output leggibile
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${GREEN}🚀 Avvio PiWatch in modalità produzione...${NC}"

# Verifica che lo script sia eseguito dalla directory corretta
if [ ! -f "docker-compose.yml" ] || [ ! -f "docker-compose.prod.yml" ]; then
    echo -e "${RED}❌ Errore: script deve essere eseguito dalla cartella ~/docker/pi-watch${NC}"
    exit 1
fi

# Verifica che il file .env esista
if [ ! -f ".env" ]; then
    echo -e "${YELLOW}⚠️  Attenzione: file .env non trovato. Creo un template vuoto...${NC}"
    touch .env
fi

echo -e "${GREEN}📥 Scarico le ultime immagini da GHCR...${NC}"
docker compose -f docker-compose.yml -f docker-compose.prod.yml pull

echo -e "${GREEN}🔄 Avvio/aggiornamento dei container...${NC}"
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d

echo -e "${GREEN}✅ Container avviati! Stato attuale:${NC}"
docker compose -f docker-compose.yml -f docker-compose.prod.yml ps

echo ""
echo -e "${GREEN}📊 Per vedere i log in tempo reale:${NC}"
echo "   docker compose -f docker-compose.yml -f docker-compose.prod.yml logs -f"
echo ""
echo -e "${GREEN}📊 Per vedere solo i log dell'agent:${NC}"
echo "   docker compose -f docker-compose.yml -f docker-compose.prod.yml logs -f agent"
echo ""
echo -e "${GREEN}🌐 Dashboard disponibile su: http://watch.local${NC}"