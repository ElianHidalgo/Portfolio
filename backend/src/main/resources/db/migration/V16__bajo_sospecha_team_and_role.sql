-- Bajo Sospecha was a two-person course project: say so, and which part was the owner's
-- (owner's own words, 2026-12-05). Prepended once, keeping any later edits from the admin panel.
update projects.project set
    description_es = E'Proyecto de la materia Desarrollo de Videojuegos (UDLA), en equipo de dos. Mi parte: la migración de la lógica a Visual Scripting y mejoras del terreno.\n\n' || description_es,
    description_en = E'Built for the Video Game Development course (UDLA) in a team of two. My part: migrating the game logic to Visual Scripting and improving the terrain.\n\n' || description_en
where slug = 'bajo-sospecha'
  and description_es not like 'Proyecto de la materia%';
