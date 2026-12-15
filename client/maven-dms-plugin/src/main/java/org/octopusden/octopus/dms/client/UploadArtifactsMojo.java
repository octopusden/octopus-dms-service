package org.octopusden.octopus.dms.client;

import org.octopusden.octopus.dms.client.service.ArtifactService;
import org.octopusden.octopus.dms.client.service.DMSService;
import org.octopusden.octopus.releng.dto.ComponentVersion;
import javax.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

@Mojo(name = "upload-artifacts", requiresProject = false)
public class UploadArtifactsMojo extends AbstractArtifactCoordinatesMojo {
    private final ArtifactService artifactService;
    private final DMSService dmsService;

    /**
     * Upload nothing when DMS already lists the version as published, for artifacts that must keep what the
     * first release delivered. Without it, DMS itself decides per artifact type on a published version.
     */
    @Parameter(property = "skipIfPublished", defaultValue = "false")
    protected boolean skipIfPublished;

    @Inject
    public UploadArtifactsMojo(ArtifactService artifactService, DMSService dmsService) {
        this.artifactService = artifactService;
        this.dmsService = dmsService;
    }

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        final Log log = getLog();
        if (StringUtils.isBlank(artifactsCoordinates) &&
                StringUtils.isBlank(artifactsCoordinatesDeb) &&
                StringUtils.isBlank(artifactsCoordinatesRpm) &&
                StringUtils.isBlank(artifactsCoordinatesDocker) &&
                StringUtils.isBlank(artifactsCoordinatesGeneric)
        ) {
            log.warn("Artifacts coordinates are not set. Do nothing");
            return;
        }
        validateCredentials();
        final DmsServiceUploadingClient dmsServiceClient = getDmsServiceClient();
        if (skipIfPublished && dmsService.isPublished(dmsServiceClient, ComponentVersion.create(component, version))) {
            log.warn(String.format("Component '%s' version '%s' is already published. Do nothing", component, version));
            return;
        }
        artifactService.processArtifacts(log,
                dmsServiceClient.getConfiguration().getMavenGroupPrefix(),
                component, version,
                name, type, classifier,
                artifactsCoordinates,
                artifactsCoordinatesVersion,
                artifactsCoordinatesDeb,
                artifactsCoordinatesRpm,
                artifactsCoordinatesDocker,
                artifactsCoordinatesGeneric,
                parallelism,
                targetArtifact ->
                        dmsService.registerComponentVersionArtifact(
                                log,
                                dmsServiceClient,
                                targetArtifact.file,
                                uploadAttempts,
                                ComponentVersion.create(component, version),
                                targetArtifact.type,
                                targetArtifact.coordinates,
                                isFailOnAlreadyExists(),
                                validationLog == null ? null : validationLog.toPath(),
                                dryRun
                        )
        );
    }
}
