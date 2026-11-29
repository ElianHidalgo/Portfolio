import { Component, computed, input } from '@angular/core';
import { Profile } from '../../../core/models/profile';
import { groupSkills } from './group-skills';
import { SkillIcon, skillIcon } from './skill-icons';

@Component({
  selector: 'app-skills-section',
  templateUrl: './skills-section.html',
  styleUrl: './skills-section.scss',
})
export class SkillsSection {
  readonly profile = input.required<Profile>();

  protected readonly groups = computed(() =>
    groupSkills(this.profile().skills).map((group) => ({
      ...group,
      skills: group.skills.map((skill) => {
        const icon = skillIcon(skill.name, skill.category);
        return { ...skill, icon, hoverColours: hoverColours(icon) };
      }),
    })),
  );
}

/** Brand hover colours as CSS custom properties; missing ones fall back to the accent in CSS. */
function hoverColours(icon: SkillIcon): Record<string, string> {
  const colours: Record<string, string> = {};
  if (icon.brandLight) colours['--brand-light'] = icon.brandLight;
  if (icon.brandDark) colours['--brand-dark'] = icon.brandDark;
  return colours;
}
