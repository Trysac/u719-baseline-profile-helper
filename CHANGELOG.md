# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed

- Class rules without flags and method rules with wildcards follow the baseline profile format, and malformed descriptors are rejected.

### Added

- Added baseline profile parser, JAR class index via ASM, coverage reporting, redundant rule detection, startup suggestion, normalization, and CLI.
- Initial project structure from the factory utility template.
