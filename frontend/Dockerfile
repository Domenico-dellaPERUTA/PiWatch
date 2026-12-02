# --- STAGE 1: BUILD (Node.js 22 LTS) ---
FROM node:22-alpine AS build
WORKDIR /app

# Copia i file di dipendenze e installa
COPY package*.json ./
RUN npm ci

# Copia il codice sorgente e compila
COPY . .
RUN npm run build

# --- STAGE 2: SERVE (Nginx) ---
FROM nginx:alpine

# Copia la configurazione custom per le SPA
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Angular mette i file compilati in dist/<nome-progetto>/browser
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html

EXPOSE 80