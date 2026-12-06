# Contributing

Thanks for taking a look at Campus Loop.

## Local checks

```bash
./mvnw clean test       # Linux/macOS
mvnw.cmd clean test     # Windows
```

The project targets Java 17. Tests do not need a database or a running server.

## Pull requests

- Keep changes focused and explain the user-visible behaviour.
- Add or update tests for business logic and authorization changes.
- Do not commit `.env`, database dumps, real student details or demo passwords for real accounts.
- Run `git diff --check` and make sure all tests pass.

## Local demo data

`app.seed.enabled=true` creates fictional demo users, sample listings and requests. The public
demo profile uses the same fake data and a disposable MySQL volume. Do not add real user records.

## Security

Read [SECURITY.md](SECURITY.md) before reporting a vulnerability. Do not publish an exploit in an
issue or pull request.
