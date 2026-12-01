import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, finalize, tap } from 'rxjs';
import { environment } from '../../environments/environment';

// JSON que espera PUT /users/registerCiudadano: como el del empleado, pero sin
// municipio ni coordenadas (RN-CIU-01).
export interface RegistroCiudadanoRequest {
  nombre: string;
  apellidos: string;
  email: string;
  pwd1: string;
  pwd2: string;
  // Firma hecha en el canvas, como imagen PNG ("data:image/png;base64,...").
  firma: string;
}

export interface LoginRequest {
  email: string;
  pwd: string;
}

// Lo que devuelve beusu en login y validateSession.
export interface UserSession {
  sessionToken: string;
  userName: string;
  nombre: string;
  apellidos: string;
  email: string;
  ciudadano: boolean;
  pagado: boolean;
  fa2Activated: boolean;
}

// Respuesta del login: el usuario con su sesión o, si tiene el doble factor
// activado, solo { requiere2FA: true } (todavía no hay sesión).
export type RespuestaLogin = UserSession & { requiere2FA?: boolean };

// Las cookies de localhost se comparten entre puertos (feayto en 4200 y feusu en 4300).
// Para que la sesión del ciudadano no pise la del empleado, feusu guarda su token
// en una cookie propia, con otro nombre.
const COOKIE_TOKEN = 'sessionTokenCiudadano';

@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly url = `${environment.beusuUrl}/users`;
  private readonly usuarioSubject = new BehaviorSubject<UserSession | null>(null);
  readonly usuario$ = this.usuarioSubject.asObservable();
  isCheckingSession = false;

  constructor() {
    // Inicio de sesión automático si ya teníamos un token guardado.
    if (this.getToken()) {
      this.isCheckingSession = true;
      this.autoLogin().subscribe({
        next: () => void this.router.navigate(['/menu']),
        error: () => this.limpiarSesion(),
      });
    }
  }

  // Caso de uso Registro del ciudadano.
  registerCiudadano(request: RegistroCiudadanoRequest) {
    return this.http.put(`${this.url}/registerCiudadano`, request);
  }

  // Caso de uso Solicitar nueva contraseña.
  solicitarNuevaContrasena(email: string) {
    return this.http.post(`${this.url}/request-password-reset`, { email });
  }

  // Caso de uso Crear nueva contraseña.
  crearNuevaContrasena(token: string, password: string, passwordConfirmation: string) {
    return this.http.post(`${this.url}/reset-password`, { token, password, passwordConfirmation });
  }

  // Caso de uso Login. Solo se guarda la sesión si la cuenta es de un ciudadano:
  // los empleados usan feayto.
  login(request: LoginRequest): Observable<RespuestaLogin> {
    return this.http.post<RespuestaLogin>(`${this.url}/login`, request).pipe(
      tap((user) => this.guardarSesion(user)),
    );
  }

  // Login con doble factor (segundo paso): correo, contraseña y código.
  login2FA(email: string, pwd: string, code: string): Observable<UserSession> {
    return this.http.post<UserSession>(`${this.url}/login2FA`, { email, pwd, code }).pipe(
      tap((user) => this.guardarSesion(user)),
    );
  }

  // Firma del ciudadano (imagen PNG guardada en beusu al registrarse).
  getFirma(): Observable<Blob> {
    return this.http.get(`${this.url}/firma`, {
      params: { sessionToken: this.getToken() || '' },
      responseType: 'blob',
    });
  }

  // Activar el doble factor (paso 1): beusu devuelve la URL otpauth:// del QR.
  activar2FA(): Observable<string> {
    return this.http.post(`${this.url}/activate2FA`, null, {
      params: { sessionToken: this.getToken() || '' },
      responseType: 'text',
    });
  }

  // Activar el doble factor (paso 2): código de 6 dígitos de Google Authenticator.
  confirmar2FA(code: string) {
    return this.http.post(`${this.url}/verify2FACode`, { code }, {
      params: { sessionToken: this.getToken() || '' },
    });
  }

  // Solo se guarda la sesión si la hay (no falta el código) y es de un ciudadano.
  private guardarSesion(user: RespuestaLogin): void {
    if (!user.requiere2FA && user.ciudadano) {
      this.setToken(user.sessionToken);
      this.usuarioSubject.next(user);
    }
  }

  // Pide otra vez los datos del usuario (por ejemplo, para saber si ya ha pagado).
  autoLogin(): Observable<UserSession> {
    return this.http.get<UserSession>(`${this.url}/validateSession`, {
      params: { sessionToken: this.getToken() || '' },
    }).pipe(
      tap((user) => this.usuarioSubject.next(user)),
      finalize(() => this.isCheckingSession = false),
    );
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${this.url}/logout`, null, {
      params: { sessionToken: this.getToken() || '' },
    }).pipe(tap(() => this.limpiarSesion()));
  }

  getUsuarioActual(): UserSession | null {
    return this.usuarioSubject.value;
  }

  limpiarSesion(): void {
    document.cookie = `${COOKIE_TOKEN}=; Max-Age=0; Path=/`;
    this.usuarioSubject.next(null);
    this.isCheckingSession = false;
    void this.router.navigate(['/login']);
  }

  getToken(): string | null {
    const prefix = `${COOKIE_TOKEN}=`;
    const value = document.cookie.split('; ')
      .find((cookie) => cookie.startsWith(prefix))
      ?.substring(prefix.length);
    return value ? decodeURIComponent(value) : null;
  }

  private setToken(token: string): void {
    document.cookie = `${COOKIE_TOKEN}=${encodeURIComponent(token)}; Path=/; SameSite=Lax`;
  }
}
