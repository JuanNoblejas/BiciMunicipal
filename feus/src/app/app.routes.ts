import { Routes } from '@angular/router';
import { authGuard } from './auth.guard';
import { LoginComponent } from './login/login.component';
import { RegistroComponent } from './registro/registro.component';
import { RecuperarContrasenaComponent } from './recuperar-contrasena/recuperar-contrasena.component';
import { CrearNuevaContrasenaComponent } from './crear-nueva-contrasena/crear-nueva-contrasena.component';
import { MenuComponent } from './menu/menu.component';

// Mismas rutas que feayto: beusu redirige a /login (confirmar cuenta) y a
// /crear-nueva-contrasena (enlace de recuperación) de feusu si la cuenta es de un ciudadano.
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: 'login', component: LoginComponent },
  { path: 'registro', component: RegistroComponent },
  { path: 'recuperar-contrasena', component: RecuperarContrasenaComponent },
  { path: 'crear-nueva-contrasena', component: CrearNuevaContrasenaComponent },
  { path: 'menu', component: MenuComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: 'login' },
];
