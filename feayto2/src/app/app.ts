import { Component } from '@angular/core';
import { RegistroComponent } from './registro/registro.component';
import { Activar2faComponent } from './activar-2fa/activar-2fa.component';
import { Verificar2faComponent } from './verificar-2fa/verificar-2fa.component';
import { ConfirmarCuentaComponent } from './confirmar-cuenta/confirmar-cuenta.component';
import { RecuperarContrasenaComponent } from './recuperar-contrasena/recuperar-contrasena.component';
import { CrearNuevaContrasenaComponent } from './crear-nueva-contrasena/crear-nueva-contrasena.component';
import { LoginComponent } from './login/login.component';
import { Router } from '@angular/router';

@Component({
  imports: [
    RegistroComponent,
    Activar2faComponent,
    Verificar2faComponent,
    ConfirmarCuentaComponent,
    RecuperarContrasenaComponent,
    CrearNuevaContrasenaComponent,
    LoginComponent,
  ],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  authMode: 'login' | 'register' | 'activate' | 'verify' | 'confirm' | 'reset-request' | 'reset' = 'register';

  constructor(router: Router) {
    const url = router.url;
    if (url.startsWith('/login')) this.authMode = 'login';
    if (url.startsWith('/confirmar-cuenta')) this.authMode = 'confirm';
    if (url.startsWith('/recuperar-contrasena')) this.authMode = 'reset-request';
    if (url.startsWith('/crear-nueva-contrasena')) this.authMode = 'reset';
  }
}
