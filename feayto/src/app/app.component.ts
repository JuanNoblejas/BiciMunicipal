import { Component } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AsyncPipe, NgIf } from '@angular/common';
import { UsuarioService } from './services/usuario.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, AsyncPipe, NgIf],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent {
  isMenuRoute = false;

  constructor(
    readonly usuarioService: UsuarioService,
    router: Router,
  ) {
    router.events.pipe(filter((event) => event instanceof NavigationEnd))
      .subscribe((event) => {
        this.isMenuRoute = (event as NavigationEnd).urlAfterRedirects === '/menu';
      });
  }
}
