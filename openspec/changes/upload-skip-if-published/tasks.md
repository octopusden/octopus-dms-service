## 1. Plugin option

- [x] 1.1 Write failing tests in `UploadArtifactsSkipIfPublishedTest` (stub `DmsServiceUploadingClient` through a JDK proxy, recording `ArtifactService`):
  - [x] 1.1.1 published version: nothing uploaded, goal succeeds
  - [x] 1.1.2 unpublished version: uploaded
  - [x] 1.1.3 only another version published: uploaded
  - [x] 1.1.4 version not listed yet: uploaded
  - [x] 1.1.5 default `false`: DMS not asked, uploaded
  - [x] 1.1.6 versions request fails: goal fails, nothing uploaded
- [x] 1.2 Implement:
  - [x] 1.2.1 `DMSService.isPublished` / `DMSServiceImpl.isPublished`: reads `getComponentVersions(component, "", true)`, wraps a failure in `RuntimeMojoExecutionException`.
  - [x] 1.2.2 `UploadArtifactsMojo`: `skipIfPublished` parameter, checked after credentials and before `processArtifacts`.
- [x] 1.3 Confirm tests pass: `./gradlew :maven-dms-plugin:test`, 6 new tests green.

## 2. Metarunner

- [x] 2.1 `UploadArtifactsToDMS.xml`: `SKIP_IF_PUBLISHED` checkbox, default `false`, passed as `-DskipIfPublished=%SKIP_IF_PUBLISHED%`.

## 3. Finalization

- [x] 3.1 `./gradlew :maven-dms-plugin:build qualityCheck` green: plugin 42 tests, 0 failed. (added on review) detekt `UseCheckOrError` in the test stub, fixed with `error()`.
- [x] 3.2 Out of scope holds: no server, API or other goal changed (`git diff --stat`).: only the plugin, its test, the metarunner and this folder changed.
