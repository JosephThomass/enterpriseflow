# Exercise 1 — Users and roles persistence (M1, part 1)

Spec: `docs/03-er-diagram.md` tables `users`, `roles`, `user_roles`.

## 1. Add test dependencies to `backend/ef-core/pom.xml`
`org.springframework.boot:spring-boot-testcontainers`, `org.testcontainers:postgresql`,
`org.testcontainers:junit-jupiter` — all `<scope>test</scope>`, no versions (Boot manages them).

## 2. Write `ef-core/src/main/resources/db/migration/V1__users_and_roles.sql`
- roles (id integer PK, name varchar(30) unique not null); seed ADMIN=1, MANAGER=2, DEVELOPER=3
- users per the ER diagram: uuid PK, unique email, timestamptz times, `version bigint not null default 0`
- user_roles with composite PK and FKs (what should happen to its rows when a user is deleted?)

## 3. Write in `dev.enterpriseflow.core.auth`
`RoleEntity`, `UserEntity`, `RoleRepository`, `UserRepository`.
- `@Version` on version; `@ManyToMany` + `@JoinTable(name = "user_roles")` — LAZY or EAGER? Justify.
- `createdAt` / `updatedAt` in `@PrePersist` / `@PreUpdate`.
- `UserEntity(String email, String passwordHash, String fullName)` constructor, `addRole(RoleEntity)`.
- `UserRepository.findByEmailIgnoreCase`, `RoleRepository.findByName`.

## 4. Make the provided tests pass (do not edit them)
Copy `docs/exercises/01-files/TestApplication.java` to `ef-core/src/test/java/dev/enterpriseflow/core/`
and `UserRepositoryIT.java` to `ef-core/src/test/java/dev/enterpriseflow/core/auth/`.
`ef-core/src/test/java/dev/enterpriseflow/core/auth/UserRepositoryIT.java`

Run: `mvn -pl ef-core verify` (Docker Desktop must be running).

Stretch: should `DUP@example.com` be allowed if `dup@example.com` exists? Enforce your answer in the database.
