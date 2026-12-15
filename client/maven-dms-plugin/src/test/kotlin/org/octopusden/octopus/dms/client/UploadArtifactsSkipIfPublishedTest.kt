package org.octopusden.octopus.dms.client

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.KotlinModule
import org.apache.maven.plugin.logging.Log
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.octopusden.octopus.dms.client.common.dto.ComponentVersionDTO
import org.octopusden.octopus.dms.client.common.dto.ComponentVersionStatus
import org.octopusden.octopus.dms.client.common.dto.ComponentVersionsDTO
import org.octopusden.octopus.dms.client.common.dto.PropertiesDTO
import org.octopusden.octopus.dms.client.common.dto.ValidationPropertiesDTO
import org.octopusden.octopus.dms.client.service.ArtifactService
import org.octopusden.octopus.dms.client.service.ArtifactServiceImpl
import org.octopusden.octopus.dms.client.service.DMSServiceImpl
import java.lang.reflect.Proxy
import java.util.function.Consumer

/**
 * `skipIfPublished` asks DMS for the component's versions before anything is built or uploaded, and stops
 * when the requested version is listed as published. Without the flag, DMS is not asked at all.
 */
class UploadArtifactsSkipIfPublishedTest {
    @Test
    @DisplayName("skipIfPublished on a published version: nothing is uploaded and the goal succeeds")
    fun publishedVersionUploadsNothing() {
        val run = Run(skipIfPublished = true, versions = listOf(version(VERSION, published = true)))

        run.mojo.execute()

        assertEquals(0, run.uploads)
        assertEquals(1, run.versionRequests)
    }

    @Test
    @DisplayName("skipIfPublished on an unpublished version: the artifacts are uploaded")
    fun unpublishedVersionUploads() {
        val run = Run(skipIfPublished = true, versions = listOf(version(VERSION, published = false)))

        run.mojo.execute()

        assertEquals(1, run.uploads)
    }

    @Test
    @DisplayName("skipIfPublished when only another version is published: the artifacts are uploaded")
    fun otherPublishedVersionDoesNotCount() {
        val run = Run(skipIfPublished = true, versions = listOf(version("2.4.0.1", published = true)))

        run.mojo.execute()

        assertEquals(1, run.uploads)
    }

    @Test
    @DisplayName("skipIfPublished on a version DMS does not list yet: the artifacts are uploaded")
    fun unknownVersionUploads() {
        val run = Run(skipIfPublished = true, versions = emptyList())

        run.mojo.execute()

        assertEquals(1, run.uploads)
    }

    @Test
    @DisplayName("default skipIfPublished: DMS is not asked and a published version is uploaded to as before")
    fun defaultLeavesBehaviourUnchanged() {
        val run = Run(skipIfPublished = false, versions = listOf(version(VERSION, published = true)))

        run.mojo.execute()

        assertEquals(1, run.uploads)
        assertEquals(0, run.versionRequests)
    }

    @Test
    @DisplayName("skipIfPublished when DMS can't answer: the goal fails and nothing is uploaded")
    fun failedStatusRequestFails() {
        val run = Run(skipIfPublished = true, versions = null)

        assertThrows(RuntimeMojoExecutionException::class.java) { run.mojo.execute() }
        assertEquals(0, run.uploads)
    }

    private fun version(
        version: String,
        published: Boolean,
    ) = ComponentVersionDTO(COMPONENT, version, published, ComponentVersionStatus.RELEASE, false)

    /** One goal invocation against a stub DMS client; [versions] null makes the versions request fail. */
    private class Run(
        skipIfPublished: Boolean,
        private val versions: List<ComponentVersionDTO>?,
    ) {
        var uploads = 0
        var versionRequests = 0

        private val client =
            Proxy.newProxyInstance(
                DmsServiceUploadingClient::class.java.classLoader,
                arrayOf(DmsServiceUploadingClient::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getComponentVersions" -> {
                        versionRequests++
                        ComponentVersionsDTO(versions ?: error("DMS is unavailable"))
                    }
                    "getConfiguration" -> PropertiesDTO("com.acme.dms", validationProperties())
                    else -> throw UnsupportedOperationException(method.name)
                }
            } as DmsServiceUploadingClient

        private val artifactService =
            object : ArtifactService {
                override fun processArtifacts(
                    log: Log,
                    groupIdPrefix: String,
                    component: String,
                    version: String,
                    name: String?,
                    type: String,
                    classifier: String?,
                    artifactsCoordinates: String?,
                    artifactsCoordinatesVersion: String?,
                    artifactsCoordinatesDeb: String?,
                    artifactsCoordinatesRpm: String?,
                    artifactsCoordinatesDocker: String?,
                    artifactsCoordinatesGeneric: String?,
                    processParallelism: Int,
                    processFunction: Consumer<ArtifactServiceImpl.TargetArtifact>,
                ) {
                    uploads++
                }
            }

        val mojo =
            object : UploadArtifactsMojo(artifactService, DMSServiceImpl()) {
                init {
                    this.skipIfPublished = skipIfPublished
                    component = COMPONENT
                    this.version = VERSION
                    token = "token"
                    type = "compliance-artifacts"
                    artifactsCoordinates = "com.acme:app:zip"
                }

                override fun getDmsServiceClient() = client
            }
    }

    private companion object {
        const val COMPONENT = "acme"
        const val VERSION = "2.4.0"

        fun validationProperties(): ValidationPropertiesDTO =
            ObjectMapper()
                .registerModule(KotlinModule.Builder().build())
                .readValue(
                    UploadArtifactsSkipIfPublishedTest::class.java.getResourceAsStream("/validation-configuration.json"),
                    ValidationPropertiesDTO::class.java,
                )
    }
}
