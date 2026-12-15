## Why

- A release can rerun after its component version is published in DMS.
- Some artifacts must keep what the first release delivered on a rerun, for example generated compliance files whose content can change between runs.
- `failOnAlreadyExists` can't express that:
  - On a published version, DMS rejects a changed artifact of a non re-registrable type whatever the flag says, so the rerun fails.
  - Setting the flag to `true` also fails the normal flow, where the release checklist uploads an artifact and the release uploads the same artifact again.

## What Changes

- `upload-artifacts` gets a `skipIfPublished` parameter, default `false`.
- When it is `true`, the goal asks DMS for the component's versions before it builds or uploads any artifact.
  - The version DMS lists as published and equal to `version`: the goal logs a warning and uploads nothing. It succeeds.
  - Not published, or not listed yet: the goal uploads as today.
  - DMS can't answer: the goal fails, the same way a failed upload does. Uploading without knowing could replace files of a published version where DMS allows it.
- Blank coordinates keep the existing "Do nothing" warning, and DMS isn't asked.
- The `Upload artifacts to DMS` metarunner gets `SKIP_IF_PUBLISHED`, a checkbox defaulting to `false`, passed as `-DskipIfPublished`.

## Affected areas

- `client/maven-dms-plugin`: `UploadArtifactsMojo`, `DMSService.isPublished` and its implementation.
- `metarunners/metarunners/UploadArtifactsToDMS.xml`.
- No server or API change. The goal uses the existing `GET rest/api/3/components/{component}/versions`, which needs `ACCESS_META` or read access to the component.
- Existing callers see no change: the default leaves the goal as it is, and DMS isn't asked.

## Out of scope

- `validate-artifacts` and `publish-component-version`: neither uploads, so neither needs a skip.
- Matching `version` to a release version the way the server's registration does: the goal compares the version string DMS lists with `version` as given. TeamCity steps pass the release version, so the two are equal.

## Rollout note

- Ships in the next `maven-dms-plugin` release. A template turns it on by raising `DMS_CLIENT_VERSION` to that release and ticking `SKIP_IF_PUBLISHED` on its upload step.
- With an older plugin version, `-DskipIfPublished=true` is an unknown property and is ignored, so the step uploads as before.
