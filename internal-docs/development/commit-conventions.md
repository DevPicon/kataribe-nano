# Commit Conventions

Kataribe Nano follows the Conventional Commits specification.

Commit messages must follow this format:

```
<type>(optional-scope): <short description>
```

Examples:
```
docs: add AI assistant guidance files
chore: update gitignore for local AI artifacts
feat(game): add dice rolling engine
feat(character): add basic character creation
refactor(memory): extract context builder
test(game): add dice engine tests
build(android): update LiteRT dependency
ci: add GitHub workflow
```

## Commit Types

### feat

A new feature.

Examples:
```
feat(game): add combat resolution
feat(character): implement stat generation
```

### fix

A bug fix.

Examples:

```
fix(memory): prevent duplicated recap entries
fix(ui): resolve broken loading state
```

### docs

Documentation changes.

Examples:
```
docs: add architecture overview
docs(gameplay): define MVP rules
```

### chore

Maintenance or repository housekeeping.

Examples:
```
chore: update gitignore
chore: reorganize documentation folders
```

### refactor

Internal code changes without changing behavior.

Examples:
```
refactor(memory): simplify context builder
```

### test

Tests added or updated.

Examples:
```
test(game): add dice engine tests
```

### build

Build system or dependency changes.

Examples:
```
build(android): add LiteRT dependency
```

### ci

Continuous integration changes.

Examples:
```
ci: add GitHub Actions workflow
```

### perf

Performance improvements.

Examples:

```
perf(inference): reduce context assembly cost
```

### style

Formatting-only changes with no behavior changes.

Examples:
```
style: format Kotlin files
```

---

## Branch Integration

- Bring the latest `main` into a working branch with `git rebase origin/main`. Never merge `main` into it.
- If the branch was already pushed, update it with `git push --force-with-lease`. Never force-push `main`.
- Integrate a pull request into `main` with squash or rebase, once the three CI checks pass. Merge commits are disabled.

---

## Commit Guidelines

- Prefer small, focused commits.
- One logical change per commit.
- Avoid mixing unrelated concerns in a single commit.
- Documentation changes should be committed together with architectural decisions when relevant.
- Large features should be split into multiple commits.

Bad:
```
feat: implement combat, UI redesign, docs update, inference optimization
```

Good:
```
feat(game): add dice resolution
feat(ui): add action input screen
docs(gameplay): define combat flow
```

---

## Task Completion Rule

A development task is considered complete when:

1. The implementation is finished.
2. The project builds successfully.
3. Relevant tests are added or updated (when applicable).
4. Documentation is updated if a relevant decision was made.
5. A Conventional Commit is created.

---

## Pull Request Policy

For now, the project prioritizes local commits.

Pull Requests are optional until the repository is connected to GitHub.

When GitHub workflows are introduced:

- Prefer one feature per branch.
- Prefer small PRs.
- Keep PRs reviewable.
