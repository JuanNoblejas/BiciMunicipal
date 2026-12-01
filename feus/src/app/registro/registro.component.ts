import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { AfterViewInit, Component, ElementRef, ViewChild, inject } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import { UsuarioService } from '../services/usuario.service';

// Caso de uso Registro del ciudadano: igual que el del empleado pero sin municipio
// (enunciado 6.2.1 y RN-CIU-01). Además, el ciudadano firma en un canvas; la firma
// se envía a beusu como imagen PNG y se guarda en la base de datos.
@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './registro.component.html',
})
export class RegistroComponent implements AfterViewInit {
  private readonly service = inject(UsuarioService);

  // Formulario reactivo con las mismas reglas que comprueba beusu.
  readonly form = inject(FormBuilder).nonNullable.group(
    {
      nombre: ['', Validators.required],
      apellidos: ['', Validators.required],
      email: ['', [Validators.required, Validators.email]],
      pwd1: ['', [
        Validators.required,
        // Mínimo 8 caracteres, con mayúscula, minúscula, número y símbolo.
        Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d\s]).{8,}$/),
      ]],
      pwd2: ['', Validators.required],
    },
    { validators: this.passwordsIguales },
  );

  successMessage = '';
  errorMessage = '';
  isSubmitting = false;

  // ---- Firma en el canvas
  @ViewChild('lienzo') lienzo!: ElementRef<HTMLCanvasElement>;
  private ctx!: CanvasRenderingContext2D;
  private dibujando = false;
  haFirmado = false;

  ngAfterViewInit(): void {
    this.ctx = this.lienzo.nativeElement.getContext('2d')!;
    this.ctx.lineWidth = 2.5;
    this.ctx.lineCap = 'round';
    this.ctx.lineJoin = 'round';
    this.ctx.strokeStyle = '#1f2933';
  }

  // Los eventos "pointer" sirven igual para el ratón, el dedo y el lápiz.
  empezarTrazo(evento: PointerEvent): void {
    this.dibujando = true;
    this.lienzo.nativeElement.setPointerCapture(evento.pointerId);
    const { x, y } = this.punto(evento);
    this.ctx.beginPath();
    this.ctx.moveTo(x, y);
  }

  seguirTrazo(evento: PointerEvent): void {
    if (!this.dibujando) return;
    const { x, y } = this.punto(evento);
    this.ctx.lineTo(x, y);
    this.ctx.stroke();
    if (!this.haFirmado && this.errorMessage.startsWith('Firma')) this.errorMessage = '';
    this.haFirmado = true;
  }

  terminarTrazo(): void {
    this.dibujando = false;
  }

  borrarFirma(): void {
    const canvas = this.lienzo.nativeElement;
    this.ctx.clearRect(0, 0, canvas.width, canvas.height);
    this.haFirmado = false;
  }

  // El canvas se ve más pequeño en el móvil: se pasan las coordenadas de la
  // pantalla a las del dibujo (que siempre mide width x height).
  private punto(evento: PointerEvent): { x: number; y: number } {
    const canvas = this.lienzo.nativeElement;
    const caja = canvas.getBoundingClientRect();
    return {
      x: (evento.clientX - caja.left) * canvas.width / caja.width,
      y: (evento.clientY - caja.top) * canvas.height / caja.height,
    };
  }

  passwordsIguales(control: AbstractControl): ValidationErrors | null {
    const pwd1 = control.get('pwd1')?.value;
    const pwd2 = control.get('pwd2')?.value;
    return pwd1 === pwd2 ? null : { passwordMismatch: true };
  }

  submit(): void {
    this.successMessage = '';
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (!this.haFirmado) {
      this.errorMessage = 'Firma en el recuadro para crear la cuenta.';
      return;
    }
    this.isSubmitting = true;
    // La firma viaja como imagen PNG en formato "data URL" (texto en base64).
    const firma = this.lienzo.nativeElement.toDataURL('image/png');
    this.service.registerCiudadano({ ...this.form.getRawValue(), firma }).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.successMessage =
          'Cuenta creada. Revisa tu correo y pulsa el enlace para confirmarla.';
        this.form.reset();
        this.borrarFirma();
      },
      error: (error: HttpErrorResponse) => {
        this.isSubmitting = false;
        this.errorMessage = error.error?.detail || 'No se pudo completar el registro.';
      },
    });
  }
}
