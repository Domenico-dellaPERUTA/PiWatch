# agent/main.py
import os
import time
import requests
from collector import get_docker_info, get_ssh_connection_info, get_system_metrics

if __name__ == "__main__":
    # Legge l'URL dalle variabili d'ambiente (per Docker) o usa localhost (per test locali)
    backend_url = os.environ.get("BACKEND_URL", "http://localhost:8080")
    metrics_endpoint = f"{backend_url}/api/v1/metrics"
    auth_endpoint = f"{backend_url}/api/v1/auth/login"
    
    # Leggi le credenziali dalle variabili d'ambiente
    auth_username = os.environ.get("AUTH_USERNAME", "")
    auth_password = os.environ.get("AUTH_PASSWORD", "")
    
    # Token JWT (inizialmente vuoto)
    jwt_token = None

    def login():
        """Effettua il login e restituisce il token JWT"""
        global jwt_token
        
        if not auth_username or not auth_password:
            print("❌ Credenziali non configurate (AUTH_USERNAME, AUTH_PASSWORD)")
            return False
        
        try:
            print(f"🔐 Tentativo di login come '{auth_username}'...")
            response = requests.post(
                auth_endpoint,
                json={"username": auth_username, "password": auth_password},
                timeout=5
            )
            
            if response.status_code == 200:
                data = response.json()
                jwt_token = data.get("token")
                print(f"✅ Login riuscito! Token ricevuto per '{data.get('username')}'")
                return True
            else:
                print(f"❌ Login fallito. Status: {response.status_code} - {response.text}")
                return False
                
        except requests.exceptions.RequestException as e:
            print(f"❌ Impossibile contattare il backend per il login: {e}")
            return False

    def send_metrics(info):
        """Invia le metriche al backend con il token JWT"""
        global jwt_token
        
        headers = {"Content-Type": "application/json"}
        if jwt_token:
            headers["Authorization"] = f"Bearer {jwt_token}"
        
        try:
            response = requests.post(metrics_endpoint, json=info, headers=headers, timeout=5)
            
            if response.status_code == 201:
                print(f"✅ Dati inviati con successo. Risposta: {response.text}")
                return True
            elif response.status_code == 401:
                print("⚠️ Token scaduto o non valido. Tentativo di re-login...")
                if login():
                    # Riprova con il nuovo token
                    headers["Authorization"] = f"Bearer {jwt_token}"
                    retry_response = requests.post(metrics_endpoint, json=info, headers=headers, timeout=5)
                    if retry_response.status_code == 201:
                        print(f"✅ Dati inviati con successo dopo re-login. Risposta: {retry_response.text}")
                        return True
                    else:
                        print(f"❌ Errore anche dopo re-login. Status: {retry_response.status_code}")
                        return False
                else:
                    print("❌ Re-login fallito. Impossibile inviare i dati.")
                    return False
            else:
                print(f"❌ Errore nell'invio. Status code: {response.status_code} - {response.text}")
                return False
                
        except requests.exceptions.RequestException as e:
            print(f"❌ Impossibile contattare il backend: {e}")
            return False

    # Loop principale
    print("🚀 Avvio PiWatch Agent...")
    
    # Login iniziale
    while not login():
        print("⏳ Retry tra 10 secondi...")
        time.sleep(10)
    
    # Ciclo di raccolta e invio metriche
    while True:
        info = get_system_metrics()
        info["docker"] = get_docker_info()
        
        ssh_events = get_ssh_connection_info()
        info["ssh"] = {
            "events": ssh_events,
            "total": len(ssh_events) if isinstance(ssh_events, list) else 0
        }
        
        # Invia le metriche
        send_metrics(info)
        
        # Attendi 30 secondi prima del prossimo ciclo
        time.sleep(30)