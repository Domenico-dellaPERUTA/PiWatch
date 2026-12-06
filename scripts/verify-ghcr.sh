#!/bin/bash

# Colori per l'output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${YELLOW}🔍 Verifica configurazione GitHub Container Registry...${NC}"

# 1. Controlla se il file .env esiste
if [ ! -f .env ]; then
    echo -e "${RED}❌ Errore: File .env non trovato nella directory corrente.${NC}"
    echo "   Soluzione: Copia .env.example in .env e compila i valori."
    echo "   Comando: cp .env.example .env && nano .env"
    exit 1
fi

# 2. Carica le variabili d'ambiente in modo sicuro
set -a
source .env
set +a

# 3. Verifica che le variabili critiche siano presenti
if [ -z "$GH_USERNAME" ] || [ -z "$GH_REPO" ] || [ -z "$GHCR_TOKEN" ]; then
    echo -e "${RED}❌ Errore: Variabili mancanti nel file .env${NC}"
    echo "   Assicurati che GH_USERNAME, GH_REPO e GHCR_TOKEN siano impostati correttamente."
    echo "   ⚠️ Ricorda: GH_USERNAME e GH_REPO devono essere TUTTI MINUSCOLI."
    exit 1
fi

# 4. Esegui il login a GHCR
echo -e "🔄 Tentativo di login a ghcr.io come utente: ${GREEN}$GH_USERNAME${NC}"

if echo "$GHCR_TOKEN" | docker login ghcr.io -u "$GH_USERNAME" --password-stdin > /dev/null 2>&1; then
    echo -e "${GREEN}✅ Login riuscito con successo!${NC}"
    echo "   Le credenziali sono state salvate in ~/.docker/config.json"
    echo "   Watchtower potrà ora scaricare le immagini in modo automatico."
else
    echo -e "${RED}❌ Login fallito!${NC}"
    echo "   Possibili cause:"
    echo "   1. Il GHCR_TOKEN è errato o scaduto."
    echo "   2. Il token è di tipo 'Fine-grained' (github_pat_...) che a volte ha problemi con docker login."
    echo "      👉 Soluzione: Genera un token 'Classic' (ghp_...) con SOLO lo scope 'read:packages'."
    echo "   3. C'è uno spazio extra o un carattere nascosto nel file .env."
    exit 1
fi
