import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from './auth';

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('salva token e username restituiti dal login', () => {
    service.login('admin', 'secret').subscribe();

    const request = http.expectOne('/api/v1/auth/login');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ username: 'admin', password: 'secret' });

    request.flush({ token: 'jwt-token', username: 'admin' });

    expect(service.token()).toBe('jwt-token');
    expect(service.username()).toBe('admin');
    expect(service.isAuthenticated()).toBe(true);
    expect(localStorage.getItem('piwatch.token')).toBe('jwt-token');
  });

  it('cancella token e username al logout', () => {
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    service.login('admin', 'secret').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ token: 'jwt-token', username: 'admin' });

    service.logout();

    expect(service.token()).toBeNull();
    expect(service.username()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem('piwatch.token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
