# Profile content

Approved 2026-11-15 and loaded by migration `V4__owner_profile_content.sql`; the UDLA internship
was marked as finished (ended 2026-11-12) by `V10__udla_internship_finished.sql`.
To change it before the admin panel exists (part 8), edit this file and ask Claude
for a new migration.

- Write each text in **both languages**. Leave a field empty if you don't want it shown.
- Everything here becomes **public** (the site and this GitHub repository).

## Basics

- Full name: Victor Hidalgo
- Location: Quito, Ecuador
- Public email: victor.hidalgo.escalante@outlook.com
- LinkedIn URL: https://www.linkedin.com/in/victor-hidalgo-889249303/
- GitHub URL: https://github.com/ElianHidalgo

## Headline (one line, under your name)

- ES: Estudiante de Ingeniería de Software enfocado en backend y DevOps
- EN: Software Engineering student focused on backend and DevOps

## About me (blank line between paragraphs)

### ES

Estudio Ingeniería de Software en la Universidad de las Américas (UDLA), en Quito, y busco una pasantía en desarrollo backend, DevOps o infraestructura.

Entre mayo y noviembre de 2026 hice mi pasantía en la UDLA: automaticé procesos con RPA —tres bots redujeron en conjunto un 75 % el tiempo de procesamiento manual—, di soporte N2 sobre el ERP Banner y escribí consultas en SQL Server y PL/SQL.

Fuera del trabajo construyo proyectos propios con Java, Spring Boot y .NET. Este portafolio es uno de ellos: una API en Spring Boot y un frontend en Angular, con el código abierto en GitHub.

### EN

I'm a Software Engineering student at Universidad de las Américas (UDLA) in Quito, looking for an internship in backend development, DevOps or infrastructure.

From May to November 2026 I interned at UDLA, where I automated processes with RPA — three bots together cut manual processing time by 75% — provided Level 2 support on the Banner ERP, and wrote SQL Server and PL/SQL queries.

Outside work I build my own projects with Java, Spring Boot and .NET. This portfolio is one of them: a Spring Boot API and an Angular front end, with the source code open on GitHub.

## Skills

One per line, in display order. Categories: Backend, Frontend, Databases, DevOps, Tools.
Angular, TypeScript and PostgreSQL are not in the CVs but this site is built with them.

### Backend
- Java
- Spring Boot
- C#
- .NET
- Python

### Frontend
- Angular
- TypeScript
- .NET MAUI

### Databases
- SQL Server
- PL/SQL
- PostgreSQL
- SQLite

### DevOps
- Docker
- Git
- GitHub
- Linux
- Bash

### Tools
- Automation Anywhere (RPA)
- Banner Ellucian
- Active Directory

## Experience and certifications

Source: the CVs. Loaded by `V14__experience_certifications_and_academic_projects.sql`; to change
them, write a new migration.

## Files

| What | Location | Status |
|---|---|---|
| CV in Spanish | `frontend/public/cv/cv-es.pdf` | Generated from `content/cv/cv-es.html` (`node content/cv/build-cv.mjs`) |
| CV in English | `frontend/public/cv/cv-en.pdf` | Generated from `content/cv/cv-en.html` (same command) |
| Profile photo (optional) | `frontend/public/images/avatar.jpg` | Not uploaded — square, ≥ 640×640 px, JPG/WebP, < 300 KB |
