## Purpose

Defines the `skipIfPublished` option of `maven-dms-plugin`'s `upload-artifacts` goal: whether the goal uploads anything to a component version DMS already lists as published. It doesn't change what DMS accepts for an upload.

## ADDED Requirements

### Requirement: A published version gets no upload when skipIfPublished is set

When `skipIfPublished` is `true` and DMS lists `version` of `component` as published, the goal SHALL upload no artifact, SHALL log a warning naming the component and version, and SHALL succeed.

#### Scenario: Version is published

- **WHEN** `skipIfPublished` is `true` and DMS lists the version as published
- **THEN** no artifact is uploaded and the goal succeeds

### Requirement: An unpublished version uploads as usual

When `skipIfPublished` is `true` and DMS doesn't list `version` as published, the goal SHALL upload the artifacts as it does without the option.

#### Scenario: Version is not published

- **WHEN** DMS lists the version with `published` false
- **THEN** the artifacts are uploaded

#### Scenario: Only another version is published

- **WHEN** DMS lists a different version of the component as published, and not this one
- **THEN** the artifacts are uploaded

#### Scenario: Version is not listed yet

- **WHEN** DMS lists no such version
- **THEN** the artifacts are uploaded

### Requirement: A failed status check fails the goal

When `skipIfPublished` is `true` and the versions request fails, the goal SHALL fail and SHALL upload nothing.

#### Scenario: DMS can't answer

- **WHEN** the versions request throws
- **THEN** the goal fails and no artifact is uploaded

### Requirement: The default leaves the goal unchanged

When `skipIfPublished` is `false`, the default, the goal SHALL NOT ask DMS for versions and SHALL upload as before.

#### Scenario: Default on a published version

- **WHEN** `skipIfPublished` is not set and the version is published
- **THEN** DMS isn't asked for versions and the artifacts are uploaded, leaving DMS to accept or reject each one
