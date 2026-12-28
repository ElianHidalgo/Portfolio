-- The owner started an SRE internship at Banco Pichincha in December 2026 (chaos engineering,
-- Kubernetes, Docker, resilience). The owner approved naming the bank. No metric yet: the
-- internship has just begun, so the highlights describe the work, not results.

insert into profile.experience (role_es, role_en, organization, started_on, ended_on,
                                highlights_es, highlights_en)
values (
    'Pasante SRE', 'SRE Intern', 'Banco Pichincha', '2026-12-01', null,
    array[
        'Participo en experimentos de chaos engineering para comprobar cómo resisten los servicios ante fallos.',
        'Trabajo con contenedores Docker y clústeres de Kubernetes.',
        'Apoyo al equipo SRE en prácticas de confiabilidad y resiliencia de la plataforma.'],
    array[
        'Take part in chaos engineering experiments that test how services withstand failures.',
        'Work with Docker containers and Kubernetes clusters.',
        'Support the SRE team on platform reliability and resilience practices.']
);

-- The "about" text no longer says the owner is looking for an internship. Only the opening is
-- replaced, so the owner's own edits to the rest (made in the admin Perfil page) are kept.
do $$
declare
    old_es constant text := E'en Quito, y busco una pasantía en desarrollo backend, DevOps o infraestructura.\n\nEntre mayo y noviembre de 2026 hice';
    new_es constant text := E'en Quito. Desde diciembre de 2026 hago mi pasantía como SRE en Banco Pichincha, donde trabajo con chaos engineering, Kubernetes, Docker y resiliencia de servicios.\n\nAntes, entre mayo y noviembre de 2026, hice';
    old_en constant text := E'in Quito, looking for an internship in backend development, DevOps or infrastructure.\n\nFrom May to November 2026 I interned';
    new_en constant text := E'in Quito. Since December 2026 I have been an SRE intern at Banco Pichincha, working on chaos engineering, Kubernetes, Docker and service resilience.\n\nBefore that, from May to November 2026, I interned';
begin
    update profile.profile set
        about_es   = replace(about_es, old_es, new_es),
        about_en   = replace(about_en, old_en, new_en),
        updated_at = now()
    where strpos(about_es, old_es) > 0 and strpos(about_en, old_en) > 0;
    if not found then
        raise exception 'V17: the about text no longer starts as expected; update the migration';
    end if;
end $$;
