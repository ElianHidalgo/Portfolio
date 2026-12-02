-- Work experience and certifications (source: the owner's CV), shown on the home page.
create table profile.experience (
    id               bigserial    primary key,
    role_es          varchar(120) not null,
    role_en          varchar(120) not null,
    organization     varchar(120) not null,
    started_on       date         not null,
    ended_on         date         check (ended_on >= started_on),
    metric_value_es  varchar(20),
    metric_value_en  varchar(20),
    metric_label_es  varchar(120),
    metric_label_en  varchar(120),
    highlights_es    varchar(300)[] not null default '{}',
    highlights_en    varchar(300)[] not null default '{}',
    check (num_nulls(metric_value_es, metric_value_en, metric_label_es, metric_label_en) in (0, 4))
);

create table profile.certification (
    id        bigserial    primary key,
    name      varchar(160) not null,
    issuer    varchar(120) not null,
    issued_in smallint     not null
);

-- The application only reads them: content changes arrive as migrations.
revoke insert, update, delete on profile.experience, profile.certification from portfolio_app;

insert into profile.experience (role_es, role_en, organization, started_on, ended_on,
                                metric_value_es, metric_value_en, metric_label_es, metric_label_en,
                                highlights_es, highlights_en)
values
(
    'Pasante de Automatización y Soporte de Aplicaciones',
    'Automation and Application Support Intern',
    'Universidad de las Américas (UDLA)', '2026-05-01', '2026-11-12',
    '75 %', '75%',
    'menos tiempo de procesamiento manual, sumando los tres bots',
    'less manual processing time across the three bots combined',
    array[
        'Desarrollé un bot RPA desde cero y actualicé dos existentes en Automation Anywhere.',
        'Di soporte N2 sobre el ERP Banner Ellucian, resolviendo incidencias de los procesos institucionales.',
        'Escribí consultas SQL y PL/SQL para extraer, verificar y analizar información de distintas áreas.',
        'Prototipé mockups funcionales con IA generativa (Claude Code) para validar requisitos antes del desarrollo.'],
    array[
        'Developed one RPA bot from scratch and updated two existing ones in Automation Anywhere.',
        'Provided Level 2 support on the Banner Ellucian ERP, resolving incidents in institutional processes.',
        'Wrote SQL and PL/SQL queries to extract, verify and analyse information for several departments.',
        'Prototyped functional mockups with generative AI (Claude Code) to validate requirements before development.']
),
(
    'Pasante de Soporte TI',
    'IT Support Intern',
    'Tecnik.ec', '2026-02-01', '2026-03-31',
    '+70', '70+',
    'equipos migrados de Windows 10 a 11',
    'workstations migrated from Windows 10 to 11',
    array[
        'Automaticé la migración con scripts y Microsoft USMT.',
        'Integré los equipos al dominio corporativo y gestioné cuentas y accesos con Active Directory.',
        'Di soporte a los usuarios finales después del despliegue, en hardware y software.'],
    array[
        'Automated the migration with scripts and Microsoft USMT.',
        'Joined the machines to the corporate domain and managed accounts and access with Active Directory.',
        'Supported end users after the deployment, on hardware and software.']
);

insert into profile.certification (name, issuer, issued_in)
values ('Cisco Certified Support Technician (CCST) IT Support', 'Cisco', 2026);

-- The 75% is the combined figure of the three bots, not of a single one.
update profile.profile set
    about_es   = replace(about_es, 'uno de los bots redujo', 'tres bots redujeron en conjunto'),
    about_en   = replace(about_en, 'one of the bots cut', 'three bots together cut'),
    updated_at = now();

-- Coursework is listed apart from the main projects.
alter table projects.project add column academic boolean not null default false;
update projects.project set academic = true, featured = false where slug = 'proxy-cache-api';

-- The owner's video game takes GameVault's place in the list.
insert into projects.project (slug, display_order, featured, title_es, title_en, summary_es, summary_en,
                              description_es, description_en, technologies, repo_url, demo_url)
select
    'bajo-sospecha', coalesce((select display_order from projects.project where slug = 'gamevault'), 2), false,
    'Bajo Sospecha',
    'Bajo Sospecha',
    'Videojuego 3D en Unity 6, jugable en el navegador: copia en el examen sin que el profesor te descubra.',
    'A 3D Unity 6 video game, playable in the browser: cheat on the exam without the teacher catching you.',
    E'Bajo Sospecha es un juego de sigilo en un aula. Tienes un tiempo limitado para completar el examen copiando de tus compañeros o recogiendo «chivos», mientras el profesor patrulla, se gira a mirar la clase y hace rondas por los pasillos. Si te ve, sube la sospecha.\n\n'
     'El diseño gira en torno al riesgo: copiar sentado avanza despacio, y los chivos rinden más pero obligan a levantarse. Hay tres niveles de dificultad, estrellas según el resultado y un récord guardado.\n\n'
     'Toda la lógica de juego está en grafos de Unity Visual Scripting: el profesor, la cámara, el movimiento, la sospecha, la interfaz y el sonido. El render usa Universal Render Pipeline.',
    E'Bajo Sospecha ("Under Suspicion") is a stealth game set in a classroom. You have limited time to complete the exam by copying from classmates or picking up cheat sheets, while the teacher patrols, turns to watch the class and walks the aisles. Being seen raises suspicion.\n\n'
     'The design is about risk: copying from your seat is slow, and cheat sheets are worth more but force you to stand up. There are three difficulty levels, stars based on the result and a saved record.\n\n'
     'All the game logic lives in Unity Visual Scripting graphs: the teacher, camera, movement, suspicion, interface and sound. Rendering uses the Universal Render Pipeline.',
    array['Unity 6', 'Visual Scripting', 'URP'],
    'https://github.com/ElianHidalgo/Bajo-Sospecha',
    'https://play.unity.com/en/games/19b8e5a5-fada-4aa9-9ba2-86ee50c7a282/bajo-sospecha';

-- Hidden, not deleted, until its code implements MVVM and real storage; it stops claiming MVVM.
update projects.project set
    published      = false,
    featured       = false,
    display_order  = (select max(display_order) + 1 from projects.project),
    technologies   = array_remove(technologies, 'MVVM'),
    description_es = replace(description_es, ', sobre una estructura preparada para MVVM', ''),
    description_en = replace(description_en, ', on an MVVM-ready structure', '')
where slug = 'gamevault';
