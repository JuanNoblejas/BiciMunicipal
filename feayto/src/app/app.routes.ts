import { Routes } from '@angular/router';
import { authGuard } from './auth.guard';
import { LoginComponent } from './login/login.component';
import { RegistroComponent } from './registro/registro.component';
import { MenuComponent } from './menu/menu.component';
import { RecuperarContrasenaComponent } from './recuperar-contrasena/recuperar-contrasena.component';
import { CrearNuevaContrasenaComponent } from './crear-nueva-contrasena/crear-nueva-contrasena.component';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: 'login', component: LoginComponent },
  { path: 'registro', component: RegistroComponent },
  { path: 'recuperar-contrasena', component: RecuperarContrasenaComponent },
  { path: 'crear-nueva-contrasena', component: CrearNuevaContrasenaComponent },
  { path: 'menu', component: MenuComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: 'login' },
];
