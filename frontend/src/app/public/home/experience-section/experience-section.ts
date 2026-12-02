import { DatePipe } from '@angular/common';
import { Component, LOCALE_ID, inject, input } from '@angular/core';
import { Profile } from '../../../core/models/profile';
import { LocalizedPipe } from '../../../shared/localized.pipe';

/** Work experience with its headline figures, followed by the certifications. */
@Component({
  selector: 'app-experience-section',
  imports: [DatePipe, LocalizedPipe],
  templateUrl: './experience-section.html',
  styleUrl: './experience-section.scss',
})
export class ExperienceSection {
  readonly profile = input.required<Profile>();

  protected readonly language = inject(LOCALE_ID).startsWith('es') ? 'es' : 'en';
}
