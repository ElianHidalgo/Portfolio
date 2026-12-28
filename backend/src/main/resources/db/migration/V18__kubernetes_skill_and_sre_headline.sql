-- The owner works with Kubernetes in the SRE internship (V17) and asked for it in the skills
-- and for the headline to say SRE. Kubernetes goes right after Docker; later skills move one
-- place down so the owner's own order (set in the admin Skills page) is kept.

update profile.skill set display_order = display_order + 1
where display_order > (select display_order from profile.skill where lower(name) = 'docker');

insert into profile.skill (name, category, display_order)
select 'Kubernetes', 'DEVOPS', coalesce((select display_order + 1 from profile.skill where lower(name) = 'docker'),
                                        (select coalesce(max(display_order), 0) + 1 from profile.skill))
where not exists (select 1 from profile.skill where lower(name) = 'kubernetes');

update profile.profile set
    headline_es = 'Estudiante de Ingeniería de Software enfocado en SRE y DevOps',
    headline_en = 'Software Engineering student focused on SRE and DevOps',
    updated_at  = now();
