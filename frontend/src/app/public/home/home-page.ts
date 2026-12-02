import { httpResource } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, LOCALE_ID, afterRenderEffect, effect, inject } from '@angular/core';
import { Profile } from '../../core/models/profile';
import { SeoService } from '../../core/seo/seo.service';
import { pickLocalized } from '../../shared/localized.pipe';
import { scrollToFragmentWhenReady } from '../../shared/fragment-scroll';
import { revealSectionsOnScroll } from '../../shared/reveal-on-scroll';
import { AboutSection } from './about-section/about-section';
import { ContactSection } from './contact-section/contact-section';
import { ExperienceSection } from './experience-section/experience-section';
import { HeroSection } from './hero-section/hero-section';
import { ProjectsSection } from './projects-section/projects-section';
import { SkillsSection } from './skills-section/skills-section';

@Component({
  selector: 'app-home-page',
  imports: [HeroSection, AboutSection, ExperienceSection, ProjectsSection, SkillsSection, ContactSection],
  templateUrl: './home-page.html',
  styleUrl: './home-page.scss',
})
export class HomePage {
  protected readonly profile = httpResource<Profile>(() => '/api/profile');

  private readonly seo = inject(SeoService);
  private readonly locale = inject(LOCALE_ID);

  constructor() {
    effect(() => {
      if (this.profile.hasValue()) {
        const profile = this.profile.value();
        this.seo.setPage({
          title: `${profile.fullName} | ${$localize`:@@pageTitle:Portfolio`}`,
          description: pickLocalized(profile.headline, this.locale),
          path: '/',
        });
      }
    });
    // 'projects' and 'skills' are handled by ProjectsSection: they shift when the projects render.
    scrollToFragmentWhenReady(() => this.profile.hasValue(), ['about', 'experience']);

    // Browser only (render hooks never run during prerender): once the sections exist.
    const host = inject(ElementRef<HTMLElement>);
    let stop: (() => void) | undefined;
    afterRenderEffect(() => {
      if (this.profile.hasValue() && !stop) {
        stop = revealSectionsOnScroll(host.nativeElement);
      }
    });
    inject(DestroyRef).onDestroy(() => stop?.());
  }
}
