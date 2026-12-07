
import { Service } from '@angular/core';
/*
 *  httpResource è una funzione che crea un Signal reattivo che esegue una richiesta HTTP GET all'URL specificato 
 * e restituisce i dati come Signal. Gestisce automaticamente lo stato di caricamento, gli errori e i dati ricevuti.
 */
import { httpResource } from '@angular/common/http'; 

// --- Interfacce che mappano le Entity Java ---
export interface Cpu { cores: string; usage: string; }
export interface Ram { total: string; used: string; available: string; }
export interface Disk { total: string; used: string; free: string; }
export interface ContainerInfo { containerId: string; name: string; status: string; }
export interface DockerInfo { version: string; containers: number; containerList: ContainerInfo[]; }
export interface SshInfo { total: number; eventsJson: string; }

export interface Metrics {
  id: number;
  timestamp: string;
  os: string;
  temperature?: number;
  cpu: Cpu;
  ram: Ram;
  disk: Disk;
  docker: DockerInfo;
  ssh: SshInfo;
}

@Service() // @Injectable({ providedIn: 'root' }) in Angular 22 è stato sostituito da @Service()
export class MetricsService {
  private readonly apiUrl = '/api/v1/metrics'; // se URL cambia, httpResource si aggiorna automaticamente
                           
  // httpResource gestisce loading, error e data automaticamente
  readonly metrics = httpResource<Metrics[]>(() => this.apiUrl); 

  get latest(): Metrics | undefined {
    return this.metrics.value()?.[0];
  }

  refresh(): void {
    this.metrics.reload();
  }
}

