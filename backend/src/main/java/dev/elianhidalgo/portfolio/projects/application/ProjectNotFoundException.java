package dev.elianhidalgo.portfolio.projects.application;

/** Raised when a project is missing; unpublished projects count as missing on the public side. */
public class ProjectNotFoundException extends RuntimeException {

    public ProjectNotFoundException() {
        super("Project not found");
    }
}
