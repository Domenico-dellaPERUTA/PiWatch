import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from './auth';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let httpClient: HttpClient;
  let http: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    httpClient = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('non aggiunge il token alla richiesta di login', () => {
    auth.login('admin', 'secret').subscribe();

    const request = http.expectOne('/api/v1/auth/login');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({ token: 'jwt-token', username: 'admin' });
  });

  it('aggiunge il Bearer token alle chiamate API', () => {
    auth.login('admin', 'secret').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ token: 'jwt-token', username: 'admin' });

    httpClient.get('/api/v1/metrics').subscribe();

    const request = http.expectOne('/api/v1/metrics');
    expect(request.request.headers.get('Authorization')).toBe('Bearer jwt-token');
    request.flush([]);
  });

  it('esegue il logout quando una chiamata API restituisce 401', () => {
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    auth.login('admin', 'secret').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ token: 'jwt-token', username: 'admin' });

    httpClient.get('/api/v1/metrics').subscribe({ error: () => undefined });
    http
      .expectOne('/api/v1/metrics')
      .flush({ error: 'Non autenticato' }, { status: 401, statusText: 'Unauthorized' });

    expect(auth.token()).toBeNull();
    expect(auth.isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
