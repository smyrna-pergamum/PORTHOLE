# Contributing to Android Desktop Companion

Thank you for your interest in contributing!

## Branch Strategy

| Branch | Purpose |
|--------|---------|
| `main` | Stable, always releasable |
| `feature/*` | New features |
| `fix/*` | Bug fixes |
| `release/*` | Release preparation |
| `hotfix/*` | Critical production fixes |

## Pull Request Requirements

All PRs must pass:
1. `cargo fmt --check` + `cargo clippy`
2. `cargo test` (unit + integration)
3. Android Lint + Detekt
4. ESLint + TypeScript check
5. Security scan (CodeQL + cargo-audit)
6. Driver and protocol changes require additional review (see CODEOWNERS)

## Definition of Done

- [ ] Acceptance criteria met
- [ ] Unit and integration tests pass
- [ ] Physical device test (if hardware-related)
- [ ] Documentation updated
- [ ] No critical security findings
- [ ] CI green

## Code Style

- Rust: `rustfmt` defaults, `#[deny(clippy::all)]`
- Kotlin: ktfmt + Android Lint
- TypeScript: ESLint + Prettier
- C++: clang-format (Google style)

## Commit Messages

```
type(scope): short description

Longer explanation if needed.

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>
```

Types: `feat`, `fix`, `docs`, `chore`, `refactor`, `test`, `perf`, `security`

## Security Issues

Please report security vulnerabilities via GitHub Security Advisories, NOT as public issues.
