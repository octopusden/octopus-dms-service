package org.octopusden.octopus.dms.client.service;

import feign.Response;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import javax.inject.Named;
import javax.inject.Singleton;
import org.apache.commons.lang3.Validate;
import org.apache.maven.plugin.logging.Log;
import org.octopusden.octopus.dms.client.DmsServiceUploadingClient;
import org.octopusden.octopus.dms.client.RuntimeMojoExecutionException;
import org.octopusden.octopus.dms.client.common.dto.ArtifactCoordinatesDTO;
import org.octopusden.octopus.dms.client.common.dto.ArtifactDTO;
import org.octopusden.octopus.dms.client.common.dto.ArtifactType;
import org.octopusden.octopus.dms.client.common.dto.ComponentVersionsDTO;
import org.octopusden.octopus.dms.client.common.dto.RepositoryType;
import org.octopusden.octopus.dms.client.common.dto.ValidationPropertiesDTO;
import org.octopusden.octopus.dms.client.util.Utils;
import org.octopusden.octopus.dms.client.validation.ArtifactValidator;
import org.octopusden.octopus.releng.dto.ComponentVersion;

@Named
@Singleton
public class DMSServiceImpl implements DMSService {

    private static final EnumSet<RepositoryType> NOT_DOWNLOADABLE_REPOSITORY_TYPES = EnumSet.of(RepositoryType.DOCKER);

    @Override
    public void validateArtifact(
            Log log,
            DmsServiceUploadingClient dmsServiceClient,
            File file,
            int uploadAttempts,
            ComponentVersion componentVersion,
            ArtifactCoordinatesDTO coordinates,
            ValidationPropertiesDTO validationConfiguration,
            boolean failOnAlreadyExists,
            Path validationLog,
            boolean dryRun
    ) {
        log.info(String.format("Validate artifact '%s' for component '%s' version '%s', dry run '%s'", coordinates, componentVersion.getComponentName(), componentVersion.getVersion(), dryRun));
        if (!dryRun) {
            try {
                ArtifactDTO artifact;
                if (file != null) {
                    artifact = executeWithFileRetry(
                            log,
                            file,
                            uploadAttempts,
                            inputStream -> dmsServiceClient.uploadArtifact(
                                    coordinates,
                                    inputStream,
                                    file.getName(),
                                    failOnAlreadyExists
                            )
                    );
                } else {
                    artifact = dmsServiceClient.addArtifact(coordinates, failOnAlreadyExists);
                }
                if (!NOT_DOWNLOADABLE_REPOSITORY_TYPES.contains(coordinates.getRepositoryType())) {
                    validateArtifact(log, dmsServiceClient, coordinates, validationConfiguration, validationLog, artifact.getId());
                }
            } catch (Exception e) {
                if (e.getMessage() != null) {
                    Utils.writeToLogFile(e.getMessage(), validationLog);
                }
                throw new RuntimeMojoExecutionException(String.format("Failed to validate artifact '%s' for component '%s' version '%s'", coordinates, componentVersion.getComponentName(), componentVersion.getVersion()), e);
            }
            Utils.writeToLogFile(String.format("Artifact '%s' is validated.", coordinates.toPath()), validationLog);
            log.info(String.format("Validated artifact '%s' for component '%s' version '%s'", coordinates.toPath(), componentVersion.getComponentName(), componentVersion.getVersion()));
        }
    }

    /**
     * Registers an artifact for the specified component version.
     * If a file is provided, uploads it first; otherwise, registers the artifact
     * using the provided coordinates.
     *
     * @param file artifact file to upload, or {@code null} if the artifact already exists in the repository
     */
    @Override
    public void registerComponentVersionArtifact(
            Log log,
            DmsServiceUploadingClient dmsServiceClient,
            File file,
            int uploadAttempts,
            ComponentVersion componentVersion,
            ArtifactType type,
            ArtifactCoordinatesDTO coordinates,
            boolean failOnAlreadyExists,
            Path validationLog,
            boolean dryRun
    ) {
        log.info(String.format("Upload %s artifact '%s' for component '%s' version '%s', dry run '%s'", type.value(), coordinates, componentVersion.getComponentName(), componentVersion.getVersion(), dryRun));
        if (!dryRun) {
            try {
                if (file != null) {
                    executeWithFileRetry(
                            log,
                            file,
                            uploadAttempts,
                            inputStream -> dmsServiceClient.uploadAndRegisterComponentVersionArtifact(
                                    componentVersion.getComponentName(),
                                    componentVersion.getVersion(),
                                    coordinates,
                                    inputStream,
                                    file.getName(),
                                    type,
                                    failOnAlreadyExists
                            )
                    );
                } else {
                    dmsServiceClient.addAndRegisterComponentVersionArtifact(
                            componentVersion.getComponentName(),
                            componentVersion.getVersion(),
                            coordinates,
                            type,
                            failOnAlreadyExists
                    );
                }
            } catch (Exception e) {
                if (e.getMessage() != null) {
                    Utils.writeToLogFile(e.getMessage(), validationLog);
                }
                throw new RuntimeMojoExecutionException(String.format("Failed to upload %s artifact '%s' for component '%s' version '%s'", type.value(), coordinates, componentVersion.getComponentName(), componentVersion.getVersion()), e);
            }
            log.info(String.format("Uploaded %s artifact '%s' for component '%s' version '%s'", type.value(), coordinates.toPath(), componentVersion.getComponentName(), componentVersion.getVersion()));
        }
    }

    @Override
    public boolean isPublished(
            DmsServiceUploadingClient dmsServiceClient,
            ComponentVersion componentVersion
    ) {
        final ComponentVersionsDTO versions;
        try {
            versions = dmsServiceClient.getComponentVersions(componentVersion.getComponentName(), "", true);
        } catch (Exception e) {
            throw new RuntimeMojoExecutionException(String.format("Failed to read whether component '%s' version '%s' is published", componentVersion.getComponentName(), componentVersion.getVersion()), e);
        }
        return versions.getVersions().stream()
                .anyMatch(v -> v.getVersion().equals(componentVersion.getVersion()) && v.getPublished());
    }

    @Override
    public void publish(
            Log log,
            DmsServiceUploadingClient dmsServiceClient,
            ComponentVersion componentVersion,
            boolean dryRun
    ) {
        log.info(String.format("Publish component '%s' version '%s', dry run '%s'", componentVersion.getComponentName(), componentVersion.getVersion(), dryRun));
        if (!dryRun) {
            try {
                dmsServiceClient.publishComponentVersion(
                        componentVersion.getComponentName(),
                        componentVersion.getVersion()
                );
            } catch (Exception e) {
                throw new RuntimeMojoExecutionException(String.format("Failed to publish component '%s' version '%s'", componentVersion.getComponentName(), componentVersion.getVersion()), e);
            }
            log.info(String.format("Published component '%s' version '%s'", componentVersion.getComponentName(), componentVersion.getVersion()));
        }
    }

    /**
     * Validate artifact by downloading it and running validation rules.
     *
     * @param log                     - logger
     * @param dmsServiceClient        - DMS service client
     * @param coordinates             - artifact coordinates
     * @param validationConfiguration - validation configuration
     * @param validationLog           - validation log file
     * @param artifactId              - artifact ID
     * @throws Exception
     */
    private void validateArtifact(
            Log log,
            DmsServiceUploadingClient dmsServiceClient,
            ArtifactCoordinatesDTO coordinates,
            ValidationPropertiesDTO validationConfiguration,
            Path validationLog,
            Long artifactId
    ) throws Exception {
        Path artifactTempFile = Files.createTempFile(null, null);
        artifactTempFile.toFile().deleteOnExit();
        try (Response response = dmsServiceClient.downloadArtifact(artifactId)) {
            if (response.status() == 200) {
                Utils.writeToFile(response.body().asInputStream(), artifactTempFile);
            } else {
                Utils.writeToFile(response.body().asInputStream(), validationLog);
                throw new Exception("HTTP response status - " + response.status());
            }
        }
        String artifactPath = coordinates.toPath();
        int artifactNameStartPosition = artifactPath.lastIndexOf('/');
        List<String> validationErrors = ArtifactValidator.validate(
                log,
                validationConfiguration,
                (artifactNameStartPosition == -1) ? artifactPath : artifactPath.substring(artifactPath.lastIndexOf('/') + 1),
                artifactTempFile
        );
        if (!validationErrors.isEmpty()) {
            StringBuilder message = new StringBuilder(String.format("Artifact '%s' validation errors:", coordinates.toPath()));
            for (String validationError : validationErrors) {
                message.append('\n').append(validationError);
            }
            log.error(message.toString());
            Utils.writeToLogFile(message.toString(), validationLog);
            throw new Exception(String.format("Artifact '%s' is invalidated.", coordinates.toPath()));
        }
    }

    private <T> T executeWithFileRetry(
            Log log,
            File file,
            int attempts,
            FileAction<T> action
    ) throws Exception {
        Validate.isTrue(file.isFile(), "File should exist at " + file.getAbsolutePath());
        Validate.isTrue(attempts > 0, "attempts must be greater than zero");

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try (InputStream inputStream = Files.newInputStream(file.toPath())) {
                return action.execute(inputStream);
            } catch (IOException e) {
                log.warn(String.format("File operation failed (attempt %d of %d)", attempt, attempts), e);
                if (attempt == attempts) {
                    throw e;
                }
                Thread.sleep(5000);
            }
        }

        throw new IllegalStateException("Unreachable");
    }

    @FunctionalInterface
    private interface FileAction<T> {
        T execute(InputStream inputStream) throws Exception;
    }
}
