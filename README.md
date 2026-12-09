# PiWatch

**Monitoraggio self-hosted per Raspberry Pi.** Un agente Python raccoglie metriche di sistema, stato dei container Docker e accessi SSH; un backend Spring Boot le salva su PostgreSQL e una dashboard Angular le mostra nel browser.

`Python 3.11` · `Spring Boot 4.2 / Java 27` · `Angular 22` · `PostgreSQL 15` · `Docker Compose`

## Panoramica

```text
┌─────────────────────────────────────────────────────────┐
│                   RASPBERRY PI                          │
│                                                         │
│  ┌──────────────┐   ┌──────────────┐   ┌────────────┐   │
│  │   Agent      │──▶│  Spring Boot │──▶│ PostgreSQL │   │
│  │  (Python)    │   │   Backend    │   │            │   │
│  │  raccoglie   │   │   API + JWT  │   │   dati     │   │
│  │   i dati     │   │              │   │            │   │
│  └──────────────┘   └──────┬───────┘   └────────────┘   │
│                            │                            │
│                     ┌──────▼───────┐                    │
│                     │   Angular    │                    │
│                     │  Dashboard   │                    │
│                     │  (browser)   │                    │
│                     └──────────────┘                    │
│                                                         │
│  [Access Point] [Container Docker] [SSH] [Sistema]      │
└─────────────────────────────────────────────────────────┘
```

Vista semplificata dei 4 container principali. Il dettaglio di flussi, database e deploy è nelle sezioni seguenti.

---

## Indice

- [Panoramica](#panoramica)
- [Architettura](#architettura)
- [Flusso dati](#flusso-dati)
- [Componenti](#componenti)
- [Cosa monitora](#cosa-monitora)
- [Modello dati](#modello-dati)
- [API REST](#api-rest)
- [Struttura del repository](#struttura-del-repository)
- [Configurazione](#configurazione)
- [Avvio](#avvio)
- [CI/CD e deploy](#cicd-e-deploy)
- [Limiti noti](#limiti-noti)
- [Contesto rapido per AI](#contesto-rapido-per-ai)

## Architettura

Il sistema è composto da **4 container principali** più un sidecar opzionale:

- **agent** → raccoglie i dati dall'host ogni 30 secondi e li invia al backend;
- **backend** → API REST Spring Boot protetta da JWT, persiste su PostgreSQL;
- **postgres** → database relazionale con volume persistente;
- **frontend** → dashboard Angular con login JWT, servita da Nginx che fa da proxy verso `/api`;
- **watchtower** → sidecar che aggiorna automaticamente le immagini `latest` da GHCR.

<img src="docs/diagrams/architecture.png" alt="Architettura PiWatch" width="460" />

> In produzione il frontend può essere raggiunto tramite **Nginx Proxy Manager** sulla rete esterna `proxy_net` (es. `watch.local`). Il backend non è mai esposto direttamente all'esterno. Watchtower e la pipeline di aggiornamento sono nel diagramma [CI/CD](#cicd-e-deploy).

Sorgente Mermaid modificabile: [`docs/diagrams/architecture.mmd`](docs/diagrams/architecture.mmd).

## Flusso dati

1. L'agent effettua il login con `AUTH_USERNAME` / `AUTH_PASSWORD` e riceve un **JWT** (durata 24 h di default).
2. Ogni 30 secondi raccoglie sistema, Docker e SSH e invia un `POST /api/v1/metrics` con il token.
3. Se riceve `401`, rifà il login e ritenta una volta.
4. Il backend salva la lettura e tutte le entità collegate.
5. L'utente accede dalla pagina di login; il JWT viene salvato in `localStorage` e allegato a ogni chiamata API.
6. La dashboard richiede le ultime 10 letture ogni 30 secondi o al click su **Aggiorna**. Se una chiamata restituisce `401`, il token viene cancellato e si torna al login.

<img src="docs/diagrams/sequence.png" alt="Flusso dati PiWatch" width="980" />

Sorgente Mermaid modificabile: [`docs/diagrams/sequence.mmd`](docs/diagrams/sequence.mmd).

## Componenti

| Container | Tecnologia | Ruolo | Porta |
|---|---|---|---|
| `piwatch-agent` | Python 3.11, psutil, Docker SDK, requests | Collector inviato al backend | — |
| `piwatch-backend` | Spring Boot 4.2, Java 27, JPA/Hibernate, Spring Security + JJWT | API REST, autenticazione, persistenza | `8080` interna |
| `piwatch-postgres` | PostgreSQL 15-alpine | Storage relazionale | `5433` host → `5432` |
| `piwatch-frontend` | Angular 22, Tailwind CSS 4, Nginx | Dashboard, login JWT e reverse proxy `/api` | `4200` host → `80` |
| `piwatch-watchtower` | containrrr/watchtower | Auto-update immagini ogni 5 min | — |

## Cosa monitora

| Area | Dati raccolti | Sorgente |
|---|---|---|
| **Sistema** | OS, CPU (core e uso), RAM, disco, temperatura CPU | `psutil`, `/sys/class/thermal/thermal_zone0/temp` |
| **Docker** | Versione, numero container attivi, lista `id`/`nome`/`stato` | Docker socket (`/var/run/docker.sock`) |
| **SSH** | Login riusciti, password fallite, utenti invalidi, IP e porta | ultime 500 righe di `/var/log/auth.log` |

La temperatura è `null` se il file non è disponibile (es. su macOS o host senza sensore). I container elencati sono solo quelli **in esecuzione**.

## Modello dati

<img src="docs/diagrams/domain.png" alt="Modello dati PiWatch" width="820" />

Diagramma UML delle entity JPA. La tabella seguente riporta le tabelle e i campi generati da Hibernate.

Sorgente Mermaid modificabile: [`docs/diagrams/domain.mmd`](docs/diagrams/domain.mmd).

| Tabella | Campi |
|---|---|
| `metrics` | `id`, `timestamp`, `os`, `temperature`, `cpu_id`, `ram_id`, `disk_id`, `docker_id`, `ssh_id` |
| `cpu` | `id`, `cores`, `usage` |
| `ram` | `id`, `total`, `used`, `available` |
| `disk` | `id`, `total`, `used`, `free` |
| `docker_info` | `id`, `version`, `containers` |
| `container_info` | `id`, `container_id`, `name`, `status`, `docker_id` |
| `ssh_info` | `id`, `events_json`, `total` |

Note importanti:

- Lo schema è gestito da Hibernate con `ddl-auto: update`: **non ci sono migrazioni** (Flyway/Liquibase).
- CPU, RAM e disco sono salvati come **stringhe con unità** (es. `"4 cores"`, `"12.5%"`, `"3.8 GB"`), non come numeri.
- Il timestamp è una stringa locale `YYYY-MM-DD HH:MM:SS`, senza timezone.
- `ssh.events_json` è il risultato di `Object.toString()`, quindi **non è JSON valido**; il frontend usa solo `total`.

## API REST

Base URL: `http://localhost:8080/api/v1` (oppure `/api/v1` passando dal frontend). Tutti gli endpoint tranne il login richiedono `Authorization: Bearer <JWT>`; senza token o con token non valido la risposta è `401`. Il frontend aggiunge l'header con un interceptor e, su `401`, cancella il token e reindirizza a `/login`.

| Metodo | Endpoint | Auth | Descrizione |
|---|---|---|---|
| `POST` | `/auth/login` | No | Body `{ "username", "password" }` → `{ "token", "username" }` |
| `POST` | `/metrics` | JWT | Salva una lettura completa; risponde `201` con l'id salvato |
| `GET` | `/metrics` | JWT | Restituisce le **ultime 10** letture, ordinate per `id DESC` |

```bash
# Login
TOKEN=$(curl -s http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"..."}' | jq -r .token)

# Ultime 10 metriche
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/metrics
```

Payload accettato dal `POST /metrics`:

```json
{
  "timestamp": "2026-12-09 10:00:00",
  "os": "Linux 6.6.51+rpt-rpi-v8",
  "temperature": 52.3,
  "cpu": { "cores": "4 cores", "usage": "12.5%" },
  "ram": { "total": "3.8 GB", "used": "41.2%", "available": "2.2 GB" },
  "disk": { "total": "29.7 GB", "used": "38.0%", "free": "18.4 GB" },
  "docker": {
    "version": "27.0.3",
    "containers": 2,
    "containerList": [
      { "id": "abc123", "name": "piwatch-agent", "status": "running" }
    ]
  },
  "ssh": { "events": [], "total": 0 }
}
```

Esempio pronto per VS Code REST Client: `backend/src/test/http/requests.http`.

## Struttura del repository

```text
PiWatch/
├── agent/
│   ├── main.py                     # login + loop di raccolta/invio ogni 30 s
│   ├── collector/
│   │   ├── system.py               # CPU, RAM, disco, temperatura
│   │   ├── docker_collector.py     # container e versione Docker
│   │   └── ssh.py                  # parsing auth.log
│   ├── Dockerfile · requirements.txt · test.sh
├── backend/
│   ├── src/main/java/it/quasar_x7/backend/
│   │   ├── controller/             # MetricsController, AuthController
│   │   ├── service/                # MetricsService (mapping DTO → entity)
│   │   ├── repository/             # MetricsRepository
│   │   ├── entity/                 # Metrics + Cpu/Ram/Disk/DockerInfo/ContainerInfo/SshInfo
│   │   ├── dto/                    # record di input
│   │   ├── security/               # JwtService, JwtAuthenticationFilter
│   │   ├── config/                 # SecurityConfig
│   │   └── BackendApplication.java
│   ├── src/main/resources/application.yaml
│   ├── Dockerfile · pom.xml
├── frontend/
│   ├── src/app/
│   │   ├── components/dashboard/   # UI + refresh automatico
│   │   ├── components/login/       # form di accesso
│   │   ├── services/
│   │   │   ├── auth.ts             # login, token in localStorage, logout
│   │   │   ├── auth.interceptor.ts # Bearer JWT e logout su 401
│   │   │   ├── auth.guard.ts       # route protette
│   │   │   └── metrics.ts          # httpResource verso /api/v1/metrics
│   ├── nginx.conf                  # SPA fallback + proxy /api → backend:8080
│   ├── proxy.conf.json             # proxy per `npm start`
│   ├── Dockerfile · package.json
├── docs/diagrams/                  # sorgenti Mermaid .mmd + PNG renderizzati
├── .github/workflows/ci-cd.yml     # build arm64 e push su GHCR
├── docker-compose.yml              # servizi base + watchtower
├── docker-compose.override.yml     # mount /sys, /var/log e docker.sock (sviluppo su Mac)
├── docker-compose.prod.yml         # immagini GHCR + rete proxy_net
├── .env.example
├── start.sh · stop.sh · update-force.sh
├── console-log.sh · db-shell.sh · verify-ghcr.sh
└── README.md
```

## Configurazione

Copiare `.env.example` in `.env` e compilare i valori. Il file `.env` è ignorato da Git.

| Variabile | Usata da | Descrizione |
|---|---|---|
| `USER_DB` | postgres, backend | Utente database (default compose: `piwatch_user`) |
| `PASS_DB` | postgres, backend | Password database (default compose: `piwatch_password`) |
| `JWT_SECRET` | backend | Chiave HMAC per firmare i JWT; obbligatoria, almeno 32 byte (`openssl rand -base64 32`) |
| `JWT_EXPIRATION` | backend | Durata token in ms (default `86400000` = 24 h) |
| `AUTH_USERNAME` | backend, agent | Utente per il login JWT |
| `AUTH_PASSWORD` | backend, agent | Password per il login JWT |
| `GH_USERNAME` | deploy | Owner GitHub, minuscolo |
| `GH_REPO` | deploy | Nome repository, minuscolo |
| `GHCR_TOKEN` | `verify-ghcr.sh` | PAT classic con scope `read:packages` |
| `BACKEND_URL` | agent | Default `http://backend:8080` |

> ⚠️ **Iniezione delle variabili nei container.** Docker Compose usa `.env` solo per l'interpolazione dei file YAML, non lo passa automaticamente ai container. Nei compose attuali il backend riceve solo le variabili `SPRING_DATASOURCE_*`, mentre l'agent in sviluppo non riceve `AUTH_*`. Prima dell'avvio aggiungere `JWT_SECRET`, `JWT_EXPIRATION`, `AUTH_USERNAME`, `AUTH_PASSWORD` al servizio `backend` e `AUTH_USERNAME`, `AUTH_PASSWORD` all'`agent` (oppure usare `env_file: .env`), altrimenti il backend non parte e l'agent non riesce ad autenticarsi.

## Avvio

### Sviluppo con Docker

```bash
cp .env.example .env
# compila .env e applica la nota sull'iniezione delle variabili qui sopra

docker compose up -d --build
```

Dashboard: <http://localhost:4200> · Log: `docker compose logs -f agent backend` · Stop: `docker compose down`.

La prima schermata è il login: usare `AUTH_USERNAME` / `AUTH_PASSWORD` configurate nel backend.

Con `docker compose up` viene caricato automaticamente anche `docker-compose.override.yml`, che monta in sola lettura `/sys`, `/var/log` e il socket Docker (utile su macOS).

### Sviluppo senza Docker

```bash
# Database
docker compose up -d postgres

# Backend (Java 27, porta 8080)
cd backend
export USER_DB=... PASS_DB=... JWT_SECRET=... AUTH_USERNAME=... AUTH_PASSWORD=...
./mvnw spring-boot:run

# Frontend (Node 22, porta 4200 con proxy verso :8080)
cd frontend
npm ci && npm start

# Agent (Python 3.11)
cd agent
pip install -r requirements.txt
BACKEND_URL=http://localhost:8080 AUTH_USERNAME=... AUTH_PASSWORD=... python main.py
```

L'agent locale richiede accesso a `/var/run/docker.sock`, `/sys` e `/var/log/auth.log`. La dashboard su <http://localhost:4200> richiede il login con `AUTH_USERNAME` / `AUTH_PASSWORD`.

### Produzione (Raspberry Pi)

Prerequisiti: Docker + Compose sul Pi, immagini pubblicate su GHCR, eventuale rete `proxy_net` creata da Nginx Proxy Manager.

```bash
cp .env.example .env
./verify-ghcr.sh     # login a ghcr.io, salva le credenziali per Watchtower
./start.sh           # pull + up con docker-compose.yml + docker-compose.prod.yml
```

- `docker-compose.prod.yml` usa le immagini GHCR e collega il frontend alla rete esterna `proxy_net`.
- Nginx Proxy Manager: inoltrare `watch.local` → `piwatch-frontend:80`.
- Al primo accesso usare le credenziali `AUTH_USERNAME` / `AUTH_PASSWORD` del `.env`.
- Watchtower controlla gli aggiornamenti ogni 300 secondi e rimuove le vecchie immagini.
- `./update-force.sh` fa `git pull` e riavvia forzando il pull delle immagini.

### Script

| Script | Funzione |
|---|---|
| `start.sh` | Pull e avvio in produzione (base + prod) |
| `stop.sh` | Arresto dei container (`docker-compose down`) |
| `update-force.sh` | `git pull` + riavvio con immagini aggiornate |
| `console-log.sh` | Log in tempo reale dell'agent |
| `db-shell.sh` | Shell `psql` dentro `piwatch-postgres` |
| `verify-ghcr.sh` | Login a GHCR con le credenziali del `.env` |
| `agent/test.sh` | Build e run temporaneo del solo container agent |

## CI/CD e deploy

<img src="docs/diagrams/cicd.png" alt="Pipeline CI/CD PiWatch" width="1000" />

Sorgente Mermaid modificabile: [`docs/diagrams/cicd.mmd`](docs/diagrams/cicd.mmd).

Il workflow `.github/workflows/ci-cd.yml` compila e pubblica **solo immagini `linux/arm64`** (Raspberry Pi) con tag `latest`. Non esegue test e non fa deploy diretto: il Pi scarica le immagini con `start.sh` o tramite Watchtower.

## Limiti noti

- **Sessione frontend:** il JWT è salvato in `localStorage` e non esiste refresh token; alla scadenza (24 h di default) si torna al login. Un XSS sulla dashboard potrebbe leggere il token.
- **Variabili nei compose:** vedi la nota nella sezione [Configurazione](#configurazione); senza `JWT_SECRET` e `AUTH_*` il backend non si avvia.
- **SSH:** su Raspberry Pi OS recenti `/var/log/auth.log` può non esistere (log su journald); l'agent restituisce un errore e `total` resta `0`. Inoltre vengono rilette le stesse ultime 500 righe a ogni ciclo, quindi gli eventi si ripetono tra una lettura e l'altra.
- **Storage:** nessuna retention o paginazione. La GET restituisce solo 10 record, ma la tabella `metrics` cresce indefinitamente.
- **Watchtower:** controlla tutti i container visibili dal socket Docker, non solo quelli di PiWatch. Per limitarlo usare `--label-enable` e una label sui servizi.
- **Immagini:** solo tag `latest`, senza versioni/SHA; il rollback è manuale.

## Contesto rapido per AI

Mappa dei punti di intervento:

| Obiettivo | File chiave |
|---|---|
| Frequenza di raccolta | `agent/main.py` (`time.sleep(30)`) |
| Nuova metrica | collector in `agent/collector/` → `MetricsDto` → entity → `MetricsService.save()` → `frontend/src/app/services/metrics.ts` + dashboard |
| Nuovo endpoint / query | `controller/`, `service/`, `repository/` |
| Autenticazione backend | `SecurityConfig`, `JwtService`, `AuthController`, login in `agent/main.py` |
| Login / sessione frontend | `frontend/src/app/services/auth.ts`, `auth.interceptor.ts`, `auth.guard.ts`, `components/login/` |
| UI / refresh | `frontend/src/app/components/dashboard/`, `services/metrics.ts` |
| Deploy / immagini | `docker-compose*.yml`, `.github/workflows/ci-cd.yml`, `start.sh` |
| Diagrammi | sorgenti in `docs/diagrams/*.mmd`; rigenerare i PNG dopo una modifica |

Invarianti da rispettare:

- Il contratto `POST /metrics` usa **stringhe con unità** per CPU/RAM/disco e timestamp locale senza timezone; `temperature` è nullable.
- `GET /metrics` restituisce **entità JPA complete** (con gli id annidati), non DTO, e solo gli ultimi 10 record.
- Autenticazione **stateless** con JWT HMAC-SHA256; solo `/api/v1/auth/login` è pubblico. L'agent tiene il token in memoria e rifà login su `401`; il frontend lo salva in `localStorage`, lo invia con un interceptor e su `401` esegue logout e redirect a `/login`.
- Lo schema DB è generato da Hibernate (`ddl-auto: update`), non esistono migrazioni: modificare le entity è sufficiente, ma attenzione ai dati esistenti.
- L'agent vede solo i container **running** e usa il socket Docker in sola lettura.
- Le route della dashboard sono protette da `authGuard`; `/login` usa `guestGuard` per rimandare gli utenti già autenticati alla dashboard.
