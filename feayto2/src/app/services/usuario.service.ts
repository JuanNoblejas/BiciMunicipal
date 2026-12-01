import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment';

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

export interface SessionUser {
  sessionToken: string;
  userName: string;
  nombre: string;
  apellidos: string;
  email: string;
  municipio: string;
}

@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private http = inject(HttpClient);
  private apiUrl = `${environment.beusuUrl}/users`;
  private usuarioSubject = new BehaviorSubject<unknown>(null);
  readonly usuario$ = this.usuarioSubject.asObservable();

  registerMunicipio(request: RegistroRequest): Observable<unknown> {
    return this.http.put(`${this.apiUrl}/registerMunicipio`, request);
  }

  activar2FA(email: string): Observable<string> {
    return this.http.post(`${this.apiUrl}/activate2FA`, null, {
      params: { email },
      responseType: 'text',
    });
  }

  verificar2FACode(email: string, code: string): Observable<string> {
    return this.http.post(`${this.apiUrl}/verify2FACode`, { email, code }, {
      responseType: 'text',
    });
  }

  login(request: LoginRequest): Observable<SessionUser> {
    return this.http.post<SessionUser>(`${this.apiUrl}/login`, request, {
      withCredentials: true,
    }).pipe(tap((user) => this.usuarioSubject.next(user)));
  }

  validateSession(sessionToken?: string): Observable<SessionUser> {
    return this.http.get<SessionUser>(`${this.apiUrl}/validateSession`, {
      params: sessionToken ? { sessionToken } : {},
      withCredentials: true,
    });
  }

  logout(sessionToken?: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/logout`, null, {
      params: sessionToken ? { sessionToken } : {},
      withCredentials: true,
    });
  }

  guardarToken(token: string): void {
    localStorage.setItem('token', token);
    this.usuarioSubject.next(token);
  }

  confirmarCuenta(token: string): Observable<void> {
    return this.http.get<void>(`${this.apiUrl}/confirm/${encodeURIComponent(token)}`);
  }

  solicitarNuevaContrasena(email: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/request-password-reset`, { email });
  }

  crearNuevaContrasena(
    token: string,
    password: string,
    passwordConfirmation: string,
  ): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/reset-password`, {
      token,
      password,
      passwordConfirmation,
    });
  }
}
