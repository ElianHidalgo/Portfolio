import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, Injector, LOCALE_ID, afterNextRender, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { finalize } from 'rxjs';
import { BackendWake } from '../../../core/http/backend-wake';
import { SLOW_AFTER_MS } from '../../../core/http/cold-start';
import { ContactApi } from './contact-api';

export type ContactState = 'idle' | 'sending' | 'sent' | 'limited' | 'error';

/** Length of the trimmed text: the API trims before validating, so the limits must match. */
function trimmedLength(min: number, max: number): ValidatorFn {
  return (control: AbstractControl<string>): ValidationErrors | null => {
    const length = control.value.trim().length;
    return length < min || length > max ? { trimmedLength: { min, max } } : null;
  };
}

@Component({
  selector: 'app-contact-section',
  imports: [ReactiveFormsModule],
  templateUrl: './contact-section.html',
  styleUrl: './contact-section.scss',
})
export class ContactSection {
  // Limits mirror the API's (ContactRequest).
  protected readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [trimmedLength(1, 100)] }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(254)],
    }),
    message: new FormControl('', { nonNullable: true, validators: [trimmedLength(10, 2000)] }),
    website: new FormControl('', { nonNullable: true }),
  });
  protected readonly state = signal<ContactState>('idle');
  protected readonly slow = signal(false);
  protected readonly submitted = signal(false);

  private readonly api = inject(ContactApi);
  private readonly wake = inject(BackendWake);
  private readonly locale = inject(LOCALE_ID).startsWith('es') ? 'es' : 'en';
  private readonly injector = inject(Injector);
  private readonly host: HTMLElement = inject(ElementRef).nativeElement;

  constructor() {
    const destroyRef = inject(DestroyRef);
    // Editing after a successful send hides the stale success message.
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      if (this.state() === 'sent') this.state.set('idle');
    });
    // Wake the backend while the visitor scrolls towards the form (browser only).
    afterNextRender(() => {
      if (typeof IntersectionObserver === 'undefined') return;
      const observer = new IntersectionObserver(
        (entries) => {
          if (entries.some((entry) => entry.isIntersecting)) {
            this.wake.wake();
            observer.disconnect();
          }
        },
        { rootMargin: '800px 0px' },
      );
      observer.observe(this.host);
      destroyRef.onDestroy(() => observer.disconnect());
    });
  }

  protected wakeBackend(): void {
    this.wake.wake();
  }

  protected showError(name: 'name' | 'email' | 'message'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || this.submitted());
  }

  protected submit(): void {
    if (this.state() === 'sending') return;
    this.submitted.set(true);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.focusFirstInvalid();
      return;
    }
    this.state.set('sending');
    const slowTimer = setTimeout(() => this.slow.set(true), SLOW_AFTER_MS);
    this.api
      .send({ ...this.form.getRawValue(), locale: this.locale })
      .pipe(
        finalize(() => {
          clearTimeout(slowTimer);
          this.slow.set(false);
        }),
      )
      .subscribe({
        next: () => {
          this.submitted.set(false);
          this.form.reset();
          this.state.set('sent');
        },
        error: (error: unknown) => {
          this.state.set(error instanceof HttpErrorResponse && error.status === 429 ? 'limited' : 'error');
        },
      });
  }

  /** Waits for the render so aria-invalid and the error text exist when focus lands (browser-only, SSR-safe). */
  private focusFirstInvalid(): void {
    afterNextRender(
      () => {
        for (const name of ['name', 'email', 'message'] as const) {
          if (this.form.controls[name].invalid) {
            this.host.querySelector<HTMLElement>(`#contact-${name}`)?.focus();
            return;
          }
        }
      },
      { injector: this.injector },
    );
  }
}
