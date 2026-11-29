#!/bin/bash
set -e

# 1. Carica le variabili dal file .env (se esiste nella cartella corrente)
if [ -f .env ]; then
    set -a
    source .env
    set +a
else
    echo "⚠️  File .env non trovato, uso i valori di default..."
fi

# 2. Imposta le variabili (allineate al tuo docker-compose.yml)
# Se nel .env non ci sono, usa i valori di default (piwatch_user e piwatch)
DB_USER=${USER_DB:-piwatch_user}
DB_NAME=${POSTGRES_DB:-piwatch}

echo "🔌 Connessione al database PostgreSQL..."
echo "   Utente: $DB_USER"
echo "   Database: $DB_NAME"
echo "   (Per uscire, scrivi \q e premi Invio, oppure premi Ctrl+D)"
echo "---------------------------------------------------"

# 3. Esegue il client psql all'interno del container
docker exec -it piwatch-postgres psql -U "$DB_USER" -d "$DB_NAME"
