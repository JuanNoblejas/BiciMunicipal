import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, finalize, tap } from 'rxjs';
import { environment } from '../../environments/environment';

// Estructura del JSON que espera PUT /users/registerMunicipio (apuntes de clase).
export interface RegistroRequest {
  nombre: string;
  apellidos: string;
  email: string;
  municipio: string;
  latitud: number;
  longitud: number;
  pwd1: string;
  pwd2: string;
}

export interface LoginRequest {
  email: string;
  pwd: string;
}

export interface UserSession {
  sessionToken: string;
  userName: string;
  nombre: string;
  apellidos: string;
  email: string;
  municipio: string;
  ciudadano: boolean;
  fa2Activated: boolean;
}

// Respuesta del login: el usuario con su sesión o, si tiene el doble factor
// activado, solo { requiere2FA: true } (todavía no hay sesión).
export type RespuestaLogin = UserSession & { requiere2FA?: boolean };

@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly url = `${environment.beusuUrl}/users`;
  private readonly usuarioSubject = new BehaviorSubject<UserSession | null>(null);
  readonly usuario$ = this.usuarioSubject.asObservable();
  isCheckingSession = false;

  constructor() {
    const token = this.getCookie('sessionToken');
    if (token) {
      this.isCheckingSession = true;
      this.autoLogin().subscribe({
        next: () => void this.router.navigate(['/menu']),
        error: () => this.limpiarSesion(),
      });
    }
  }

  // Caso de uso Registro: envía los datos del empleado a beusu con PUT.
  registerMunicipio(request: RegistroRequest) {
    return this.http.put(`${this.url}/registerMunicipio`, request);
  }

  // Caso de uso Solicitar nueva contraseña.
  solicitarNuevaContrasena(email: string) {
    return this.http.post(`${this.url}/request-password-reset`, { email });
  }

  // Caso de uso Crear nueva contraseña: envía el token del enlace y la contraseña nueva.
  crearNuevaContrasena(token: string, password: string, passwordConfirmation: string) {
    return this.http.post(`${this.url}/reset-password`, {
      token,
      password,
      passwordConfirmation,
    });
  }

  login(request: LoginRequest): Observable<RespuestaLogin> {
    return this.http.post<RespuestaLogin>(`${this.url}/login`, request, {
      withCredentials: true,
    }).pipe(tap((user) => {
      if (!user.requiere2FA) this.usuarioSubject.next(user);
    }));
  }

  // Login con doble factor (segundo paso): correo, contraseña y código.
  login2FA(email: string, pwd: string, code: string): Observable<UserSession> {
    return this.http.post<UserSession>(`${this.url}/login2FA`, { email, pwd, code }, {
      withCredentials: true,
    }).pipe(tap((user) => this.usuarioSubject.next(user)));
  }

  // Activar el doble factor (paso 1): beusu devuelve la URL otpauth:// del QR.
  activar2FA(): Observable<string> {
    return this.http.post(`${this.url}/activate2FA`, null, {
      params: { sessionToken: this.getCookie('sessionToken') || '' },
      withCredentials: true,
      responseType: 'text',
    });
  }

  // Activar el doble factor (paso 2): código de 6 dígitos de Google Authenticator.
  confirmar2FA(code: string) {
    return this.http.post(`${this.url}/verify2FACode`, { code }, {
      params: { sessionToken: this.getCookie('sessionToken') || '' },
      withCredentials: true,
    });
  }

  autoLogin(): Observable<UserSession> {
    const token = this.getCookie('sessionToken');
    return this.http.get<UserSession>(`${this.url}/validateSession`, {
      params: token ? { sessionToken: token } : {},
      withCredentials: true,
    }).pipe(
      tap((user) => this.usuarioSubject.next(user)),
      finalize(() => this.isCheckingSession = false),
    );
  }

  logout(): Observable<void> {
    const token = this.getCookie('sessionToken');
    return this.http.post<void>(`${this.url}/logout`, null, {
      params: token ? { sessionToken: token } : {},
      withCredentials: true,
    }).pipe(tap(() => this.limpiarSesion()));
  }

  getUsuarioActual(): UserSession | null {
    return this.usuarioSubject.value;
  }

  limpiarSesion(): void {
    this.deleteCookie('sessionToken');
    this.deleteCookie('nombre');
    this.usuarioSubject.next(null);
    this.isCheckingSession = false;
    void this.router.navigate(['/login']);
  }

  getCookie(name: string): string | null {
    const prefix = `${encodeURIComponent(name)}=`;
    const value = document.cookie.split('; ')
      .find((cookie) => cookie.startsWith(prefix))
      ?.substring(prefix.length);
    return value ? decodeURIComponent(value) : null;
  }

  private deleteCookie(name: string): void {
    document.cookie = `${encodeURIComponent(name)}=; Max-Age=0; Path=/`;
  }
}
