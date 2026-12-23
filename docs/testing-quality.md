# Testing and Code Quality

## Automated Testing

DineLink uses JUnit for automated unit testing.

- Total unit tests: 128
- Test classes: 15
- JaCoCo is used to generate code coverage reports.
- The CI workflow includes a 70% core-logic coverage threshold.

## Code Quality

The project includes refactoring to improve readability and maintainability.

- Long methods were divided into smaller methods.
- Duplicated code was moved into reusable components.
- Exceptions are handled and logged.
- Order state transitions are validated.

## Continuous Integration

GitHub Actions automates testing, coverage verification, and APK building when changes are pushed or pull requests are created.

## Quality Goal

The goal is to maintain reliable functionality, reduce code duplication, and make the project easier to maintain.
