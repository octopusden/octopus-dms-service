package org.octopusden.octopus.dms.client.service;

import org.octopusden.octopus.dms.client.DmsServiceUploadingClient;
import org.octopusden.octopus.dms.client.common.dto.ArtifactCoordinatesDTO;
import org.octopusden.octopus.dms.client.common.dto.ArtifactType;
import org.octopusden.octopus.dms.client.common.dto.ValidationPropertiesDTO;
import org.octopusden.octopus.releng.dto.ComponentVersion;
import java.io.File;
import java.nio.file.Path;
import org.apache.maven.plugin.logging.Log;

public interface DMSService {
    void validateArtifact(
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
    );

    void registerComponentVersionArtifact(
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
    );

    /**
     * Whether DMS lists {@code componentVersion} as published. The version is matched as given, against the
     * release versions DMS stores; a version DMS does not list yet is not published.
     */
    boolean isPublished(
            DmsServiceUploadingClient dmsServiceClient,
            ComponentVersion componentVersion
    );

    void publish(
            Log log,
            DmsServiceUploadingClient dmsServiceClient,
            ComponentVersion componentVersion,
            boolean dryRun
    );
}
