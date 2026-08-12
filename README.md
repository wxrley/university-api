<p align="center">
  Language:
  <a href="README.md">English</a> |
  <a href="README.pt.md">Português</a>
</p>

# University API
The **University API** organizes the people of a university into REST resources: **universities** contain
**departments**; departments gather **teachers**, **employees**, and **students**. The head of a department can be a
teacher **or** an employee; a student carries a **student card** and may — or may not — have a teacher as an
**advisor**; employees associate with both teachers and students. Everything — including the API's own **users** — is
served through **paginated CRUD** endpoints, and the API's root leads straight to **Swagger**, where every route is
documented and ready to be executed.

No data reaches the database without crossing **three barriers**. Request fields are validated on arrival; then the
services check **uniqueness** — and a duplication response points out **all** the duplicated fields at once, not a new
one at each attempt. That uniqueness ignores category boundaries:
**CPF and institutional email apply across the entire staff**, so an employee does not register a CPF that already
belongs to a teacher. And if two identical requests pass the checks **at the same instant**, the last barrier decides:
the database constraints let one write and return a **conflict** to the other — a concurrent registration never becomes
a duplicate.

Before any validation, every incoming string is trimmed of Unicode whitespace — including the **NBSP**, invisible to the
naked eye and to most validations — and, if nothing is left, it becomes null. Enums forgive accents, casing, and
hyphens, and when the text matches no value at all, the error returns the list of what is accepted. The exception is the
**password**, which passes through untouched: a space in a password is part of the password. And every failure —
validation, duplication, missing resource, concurrency, authentication — comes out in the **same response format**: a
single error contract for the entire API.

Authentication is **stateless via JWT**, and the token carries a **credential version**: changing the password
invalidates, on the spot, every token issued before — including a stolen one. Any authenticated user reads the
university's roster; **only ADMIN writes** — and the API's own users, only ADMIN reads them. Five failed logins in a row
**lock the account for fifteen minutes**, before the credentials are even checked — and no sequence of requests, not
even simultaneous ones, can leave the system without an administrator:
**deleting or demoting the last ADMIN is refused**.

Under concurrency, every record has a **version**, and the client receives it when fetching one: changing or deleting it
requires sending the version back. Whoever saves over a version that someone else has already changed is **rejected**,
instead of silently overwriting the other person's edit — what is left is to reload the record and redo the change over
what is there. Deletions are resolved **by the database itself**: deleting a teacher is not blocked by their advisees —
they are left **without an advisor**, awaiting reassignment; deleting a student **takes the student card along**;
deleting a participant in an association erases **only their links**, never the other side.

In production, the schema does not come from the ORM: **Flyway migrations** build it version by version, and Hibernate
only **verifies** that the database matches the entities. The stack comes up on **Docker Compose or Kubernetes**, with
liveness/readiness probes, **Prometheus** metrics, and JSON logs in which every line carries the **ID of the request**
that generated it.

## Tech Stack
**Language / Platform**
- Java 25
- Spring Boot 4.1.0
- Maven Wrapper

**Web / API**
- Spring Web MVC
- springdoc-openapi 3.0.3
- Jackson 3.1.4
- Hibernate Validator 9.1.0

**Persistence**
- Spring Data JPA
- Hibernate ORM 7.4.1
- PostgreSQL 16
- Flyway 12.4.0
- H2 2.4.240

**Security**
- Spring Security
- JJWT 0.13.0
- BCrypt
- Caffeine 3.2.4

**Mapping**
- MapStruct 1.6.3

**Observability**
- Spring Boot Actuator
- Micrometer 1.17.0
- Micrometer Tracing 1.7.0

**Tests**
- JUnit 6.0.3
- Mockito 5.23.0
- Testcontainers 2.0.5
- JaCoCo 0.8.15

**Infrastructure**
- Docker
- Docker Compose
- Kubernetes
- Kustomize
- nginx

## Structure
```
📁 university-api/
├── 📁 .github/
│   └── 📁 workflows/
│       └── tests.yaml
│
├── 📁 k8s/
│   ├── namespace.yaml
│   ├── app-deployment.yaml
│   ├── app-service.yaml
│   ├── app-ingress.yaml
│   ├── ingress-nginx-controller-patch.yaml
│   ├── network-policy.yaml
│   ├── postgres-deployment.yaml
│   └── postgres-service.yaml
│
├── 📁 src/
│   ├── 📁 main/
│   │   ├── 📁 java/
│   │   │   └── 📁 com.wxrley.universityapi/
│   │   │       ├── 📁 config/
│   │   │       │   ├── AdminSeedConfig.java
│   │   │       │   ├── JpaAuditingConfig.java
│   │   │       │   ├── Lowercase.java
│   │   │       │   ├── LowercaseStringDeserializer.java
│   │   │       │   ├── OpenApiConfig.java
│   │   │       │   ├── PreserveWhitespace.java
│   │   │       │   ├── StringTrimDeserializer.java
│   │   │       │   ├── Uppercase.java
│   │   │       │   ├── UppercaseStringDeserializer.java
│   │   │       │   └── WebConfig.java
│   │   │       │
│   │   │       ├── 📁 controller/
│   │   │       │   ├── AuthController.java
│   │   │       │   ├── DepartmentController.java
│   │   │       │   ├── EmployeeController.java
│   │   │       │   ├── GlobalErrorController.java
│   │   │       │   ├── StudentCardController.java
│   │   │       │   ├── StudentController.java
│   │   │       │   ├── TeacherController.java
│   │   │       │   ├── UniversityController.java
│   │   │       │   └── UserController.java
│   │   │       │
│   │   │       ├── 📁 dto/
│   │   │       │   ├── 📁 mapper/
│   │   │       │   │   ├── CentralMapperConfig.java
│   │   │       │   │   ├── DepartmentMapper.java
│   │   │       │   │   ├── EmployeeMapper.java
│   │   │       │   │   ├── StudentCardMapper.java
│   │   │       │   │   ├── StudentMapper.java
│   │   │       │   │   ├── TeacherMapper.java
│   │   │       │   │   ├── UniversityMapper.java
│   │   │       │   │   └── UserMapper.java
│   │   │       │   │
│   │   │       │   ├── 📁 request/
│   │   │       │   │   ├── AuthLoginRequestDTO.java
│   │   │       │   │   ├── AuthRegisterRequestDTO.java
│   │   │       │   │   ├── DepartmentRequestDTO.java
│   │   │       │   │   ├── EmployeeRequestDTO.java
│   │   │       │   │   ├── StudentCardRequestDTO.java
│   │   │       │   │   ├── StudentRequestDTO.java
│   │   │       │   │   ├── TeacherRequestDTO.java
│   │   │       │   │   ├── UniversityRequestDTO.java
│   │   │       │   │   ├── UserRequestDTO.java
│   │   │       │   │   └── UserUpdateRequestDTO.java
│   │   │       │   │
│   │   │       │   └── 📁 response/
│   │   │       │       ├── AuthLoginResponseDTO.java
│   │   │       │       ├── DepartmentResponseDTO.java
│   │   │       │       ├── EmployeeResponseDTO.java
│   │   │       │       ├── PageResponseDTO.java
│   │   │       │       ├── StudentCardResponseDTO.java
│   │   │       │       ├── StudentResponseDTO.java
│   │   │       │       ├── TeacherResponseDTO.java
│   │   │       │       ├── UniversityResponseDTO.java
│   │   │       │       ├── UserResponseDTO.java
│   │   │       │       └── Versioned.java
│   │   │       │
│   │   │       ├── 📁 enums/
│   │   │       │   ├── EmployeeContractType.java
│   │   │       │   ├── EmployeePosition.java
│   │   │       │   ├── StaffType.java
│   │   │       │   ├── TeacherAcademicDegree.java
│   │   │       │   ├── TeacherWorkSchedule.java
│   │   │       │   ├── UniversityType.java
│   │   │       │   └── UserRole.java
│   │   │       │
│   │   │       ├── 📁 exception/
│   │   │       │   ├── ApiProblemDetail.java
│   │   │       │   ├── ConflictException.java
│   │   │       │   ├── GlobalExceptionHandler.java
│   │   │       │   ├── PreconditionFailedException.java
│   │   │       │   ├── PreconditionRequiredException.java
│   │   │       │   ├── ResourceNotFoundException.java
│   │   │       │   ├── TooManyRequestsException.java
│   │   │       │   ├── ValidationErrors.java
│   │   │       │   └── ValidationException.java
│   │   │       │
│   │   │       ├── 📁 model/
│   │   │       │   ├── BaseEntity.java
│   │   │       │   ├── Department.java
│   │   │       │   ├── Employee.java
│   │   │       │   ├── Staff.java
│   │   │       │   ├── Student.java
│   │   │       │   ├── StudentCard.java
│   │   │       │   ├── StudentEmployee.java
│   │   │       │   ├── StudentEmployeeId.java
│   │   │       │   ├── Teacher.java
│   │   │       │   ├── TeacherEmployee.java
│   │   │       │   ├── TeacherEmployeeId.java
│   │   │       │   ├── University.java
│   │   │       │   └── User.java
│   │   │       │
│   │   │       ├── 📁 repository/
│   │   │       │   ├── DepartmentRepository.java
│   │   │       │   ├── EmployeeRepository.java
│   │   │       │   ├── StaffRepository.java
│   │   │       │   ├── StudentCardRepository.java
│   │   │       │   ├── StudentRepository.java
│   │   │       │   ├── TeacherRepository.java
│   │   │       │   ├── UniversityRepository.java
│   │   │       │   └── UserRepository.java
│   │   │       │
│   │   │       ├── 📁 security/
│   │   │       │   ├── CustomAccessDenied.java
│   │   │       │   ├── CustomAuthenticationEntryPoint.java
│   │   │       │   ├── JwtAuthenticationFilter.java
│   │   │       │   ├── JwtUtil.java
│   │   │       │   ├── LoginAttemptService.java
│   │   │       │   ├── PasswordEncoderConfig.java
│   │   │       │   └── SecurityConfig.java
│   │   │       │
│   │   │       ├── 📁 service/
│   │   │       │   ├── AuthService.java
│   │   │       │   ├── DepartmentService.java
│   │   │       │   ├── EmployeeAssociationService.java
│   │   │       │   ├── EmployeeService.java
│   │   │       │   ├── StudentCardService.java
│   │   │       │   ├── StudentService.java
│   │   │       │   ├── TeacherService.java
│   │   │       │   ├── UniversityService.java
│   │   │       │   └── UserService.java
│   │   │       │
│   │   │       ├── 📁 util/
│   │   │       │   ├── ETagUtils.java
│   │   │       │   ├── EnumUtils.java
│   │   │       │   └── PageableUtils.java
│   │   │       │
│   │   │       ├── 📁 validation/
│   │   │       │   ├── ExpiryAfterIssueDate.java
│   │   │       │   ├── ExpiryAfterIssueDateValidator.java
│   │   │       │   ├── ReasonableBirthDate.java
│   │   │       │   ├── ReasonableBirthDateValidator.java
│   │   │       │   ├── StrongPassword.java
│   │   │       │   ├── StrongPasswordValidator.java
│   │   │       │   ├── ValidCPF.java
│   │   │       │   ├── ValidCPFValidator.java
│   │   │       │   ├── ValidEmail.java
│   │   │       │   ├── ValueOfEnum.java
│   │   │       │   └── ValueOfEnumValidator.java
│   │   │       │
│   │   │       └── UniversityApiApplication.java
│   │   │
│   │   └── 📁 resources/
│   │       ├── 📁 db/migration/
│   │       │   └── V1__init.sql
│   │       │
│   │       ├── application.properties
│   │       ├── application-container.properties
│   │       └── application-local.properties
│   │
│   └── 📁 test/
│       ├── 📁 java/
│       │   └── 📁 com.wxrley.universityapi/
│       │       ├── 📁 config/
│       │       │   ├── ActuatorEndpointsTest.java
│       │       │   ├── AdminSeedConfigTest.java
│       │       │   ├── ApiAuthorizationTest.java
│       │       │   ├── ConditionalWriteTest.java
│       │       │   ├── DataJpaTestWithAuditing.java
│       │       │   ├── DefaultListingOrderTest.java
│       │       │   ├── EnumFieldConstraintTest.java
│       │       │   ├── ForwardedHeadersTest.java
│       │       │   ├── LowercaseStringDeserializerTest.java
│       │       │   ├── OpenApiContractTest.java
│       │       │   ├── PageSizeLimitsTest.java
│       │       │   ├── ResponseFieldOrderTest.java
│       │       │   ├── StringTrimDeserializerTest.java
│       │       │   ├── TestSecurityConfig.java
│       │       │   ├── TracingCorrelationTest.java
│       │       │   └── UppercaseStringDeserializerTest.java
│       │       │
│       │       ├── 📁 controller/
│       │       │   ├── AuthControllerTest.java
│       │       │   ├── DepartmentControllerTest.java
│       │       │   ├── EmployeeControllerTest.java
│       │       │   ├── GlobalErrorControllerTest.java
│       │       │   ├── StudentCardControllerTest.java
│       │       │   ├── StudentControllerTest.java
│       │       │   ├── TeacherControllerTest.java
│       │       │   ├── UniversityControllerTest.java
│       │       │   └── UserControllerTest.java
│       │       │
│       │       ├── 📁 dto/mapper/
│       │       │   └── DepartmentHeadTypeTest.java
│       │       │
│       │       ├── 📁 dto/response/
│       │       │   └── PageResponseDTOTest.java
│       │       │
│       │       ├── 📁 exception/
│       │       │   └── GlobalExceptionHandlerTest.java
│       │       │
│       │       ├── 📁 integration/
│       │       │   ├── AbstractPostgresIT.java
│       │       │   ├── CommitTimeConstraintIT.java
│       │       │   ├── DatabaseBehaviorIT.java
│       │       │   ├── EnumCheckConstraintIT.java
│       │       │   ├── LostUpdateIT.java
│       │       │   └── SchemaMigrationIT.java
│       │       │
│       │       ├── 📁 model/
│       │       │   └── BaseEntityTest.java
│       │       │
│       │       ├── 📁 repository/
│       │       │   ├── DepartmentRepositoryTest.java
│       │       │   ├── EmployeeRepositoryTest.java
│       │       │   ├── EntityGraphFetchTest.java
│       │       │   ├── OptimisticLockingTest.java
│       │       │   ├── StaffRepositoryTest.java
│       │       │   ├── StudentCardRepositoryTest.java
│       │       │   ├── StudentRepositoryTest.java
│       │       │   ├── TeacherRepositoryTest.java
│       │       │   ├── UniversityRepositoryTest.java
│       │       │   └── UserRepositoryTest.java
│       │       │
│       │       ├── 📁 security/
│       │       │   ├── JwtUtilTest.java
│       │       │   └── LoginAttemptServiceTest.java
│       │       │
│       │       ├── 📁 service/
│       │       │   ├── AuthServiceTest.java
│       │       │   ├── DepartmentServiceTest.java
│       │       │   ├── EmployeeAssociationServiceTest.java
│       │       │   ├── EmployeeServiceTest.java
│       │       │   ├── HeadDeletionTest.java
│       │       │   ├── StudentCardServiceTest.java
│       │       │   ├── StudentServiceTest.java
│       │       │   ├── TeacherServiceTest.java
│       │       │   ├── UniversityServiceTest.java
│       │       │   └── UserServiceTest.java
│       │       │
│       │       ├── 📁 util/
│       │       │   ├── ETagUtilsTest.java
│       │       │   ├── EnumUtilsTest.java
│       │       │   └── PageableUtilsTest.java
│       │       │
│       │       ├── 📁 validation/
│       │       │   ├── ReasonableBirthDateTest.java
│       │       │   ├── StrongPasswordTest.java
│       │       │   ├── ValidCPFTest.java
│       │       │   └── ValidEmailTest.java
│       │       │
│       │       └── UniversityApiApplicationTests.java
│       │
│       └── 📁 resources/
│           ├── application-it.properties
│           └── application-test.properties
│
├── .dockerignore
├── .env.example
├── .gitignore
├── CLAUDE.md
├── docker-compose.yaml
├── Dockerfile
├── kustomization.yaml
├── nginx.conf
├── pom.xml
├── README.md
└── README.pt.md
```

## Relationships
The table below shows how the **six domain entities** relate to each other, with the cardinality of each relationship and what happens to the other side **on delete** of one of the participants. The model's seventh entity — the API **user** — takes part in no relationship: whoever authenticates is not a teacher, an employee, or a student.

| Relationship | Cardinality | On delete |
|---|---|---|
| University → Department | 1 → N | Blocked at the database (`409`) while there are linked departments |
| Department → Teacher / Employee | 1 → N | Blocked at the database (`409`) while there are linked teachers or employees |
| Department → Student | 1 → N | Blocked at the database (`409`) while there are linked students |
| Department → head (teacher **or** employee, optional) | N → 0..1 | `SET NULL` — the department is left without a head |
| Teacher → Student (advisor, optional) | 0..1 → N | `SET NULL` — the student is left without an advisor, awaiting reassignment |
| Student → Student card | 1 → 0..1 | `CASCADE` — takes the student card along |
| Teacher ↔ Employee (association) | N ↔ N | `CASCADE` — erases only their links, never the other side |
| Student ↔ Employee (association) | N ↔ N | `CASCADE` — erases only their links, never the other side |

## Installation
**1.** Check if **Java 25** and **PostgreSQL** are installed on your machine — required for [running via Maven](#option-1--via-maven) and for the tests (PostgreSQL, only for running):
> To confirm, run in the terminal:
> ```bash
> java -version
> psql --version
> ```
> If not installed, download [Java 25](https://www.oracle.com/java/technologies/downloads/#java25) or [PostgreSQL](https://www.postgresql.org/download/).

> [!NOTE]
> **Maven is not required:** the project ships the **Maven Wrapper**. \
> Always use `./mvnw` on **Linux Ubuntu/macOS** or `.\mvnw.cmd` on **Windows** — it downloads and uses the correct Maven version automatically.

**2.** Check if **Docker** and **Docker Compose** are installed on your machine — required for [running via Docker Compose](#option-2--via-docker-compose) and for the integration tests:
> To confirm, run in the terminal:
> ```bash
> docker --version
> docker compose version
> ```
> If not installed, download [Docker](https://www.docker.com/products/docker-desktop/).
> On Linux with Docker Engine, add your user to the `docker` group — without it the daemon refuses the connection:
> ```bash
> sudo usermod -aG docker $USER
> newgrp docker
> ```

**3.** Check if **Minikube** and **kubectl** are installed on your machine — required only for [running via Kubernetes](#option-3--via-kubernetes-minikube):
> To confirm, run in the terminal:
> ```bash
> minikube version
> kubectl version --client
> ```
> If not installed, download [Minikube](https://minikube.sigs.k8s.io/docs/start/) or [kubectl](https://kubernetes.io/docs/tasks/tools/).

**4.** Download or clone the repository:
> ```bash
> git clone https://github.com/wxrley/university-api.git
> ```

## Configuration
The application reads its sensitive settings from **environment variables** and **does not start without them**. The three ways of running start from the same `.env` file.

**1.** Navigate to the project root and create your `.env` from the versioned template:
> On Linux and macOS:
> ```bash
> cp .env.example .env
> ```
> On Windows (PowerShell):
> ```powershell
> Copy-Item .env.example .env
> ```
> The command overwrites an existing `.env`.

**2.** Open the `.env` and fill in the values:

| Variable | Required | Description |
|----------|:-----------:|-----------|
| `DB_NAME` | Yes | Name of the PostgreSQL database. |
| `DB_USERNAME` | Yes | Database username. |
| `DB_PASSWORD` | Yes | Database password. |
| `JWT_SECRET` | Yes | Signing secret of the JWT tokens (**minimum 256 bits**). |
| `JWT_EXPIRATION` | Yes | Token validity, in **milliseconds** (e.g. `86400000` = 24 h). |
| `ADMIN_PASSWORD` | Yes | Password of the admin created on first boot (**no default value**). Between 8 and 72 characters (at most 72 bytes in UTF-8), with at least one uppercase letter, one lowercase letter and one number. |
| `ADMIN_USERNAME` | — | Admin username (default: `admin`). |

> [!TIP]
> Generate a strong `JWT_SECRET` (256 bits):
>
> On Linux and macOS:
> ```bash
> openssl rand -base64 32
> ```
> On Windows (PowerShell):
> ```powershell
> $b = [byte[]]::new(32); [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
> ```

> [!IMPORTANT]
> Without the **required** variables, the application does not start (the `${...}` placeholders are not resolved). \
> In **Docker Compose**, a missing required variable aborts `docker compose up` with an explicit message. \
> The **local run**, **Docker Compose**, and **Kubernetes** read the `.env` automatically.

## Running
The application can be run in **three ways**. No option uses an embedded database — all of them use **PostgreSQL**.

> [!TIP]
> The project uses **Swagger (OpenAPI)** to visualize and execute all endpoints directly in the browser.

> [!WARNING]
> Each mode has **its own** PostgreSQL, all independent — the native local one on `5432`, the Docker one on `5433`, and the Kubernetes one isolated in the cluster. **No data is shared between them** (only the `.env`), and since they sit on distinct ports the databases **can run at the same time** — useful for [inspecting them side by side](#viewing-the-database). \
> What still conflicts is the API's **port `8080`**, served by all three options: run **one application at a time** and, before switching, shut down the one that is running (the last step of each option indicates how).

### Option 1 — Via Maven
Runs the application directly on the machine, under the `local` profile, with a local and dedicated PostgreSQL on `localhost:5432` (a native, separate installation). **Hibernate** recreates the schema on every boot (`ddl-auto=create`), therefore the local data is disposable.

**1.** Start the local PostgreSQL and create the database **only once**:
> Start the service:
>
> On Linux:
> ```bash
> sudo systemctl start postgresql
> ```
> On macOS (Homebrew):
> ```bash
> brew services start postgresql@<version>
> ```
> On Windows (PowerShell, as Administrator):
> ```powershell
> Start-Service postgresql*
> ```
> On Linux, the `postgres` role comes with no password and the local connection is `peer` — set the password through the operating system user, without it nothing connects over TCP, neither the application nor a graphical client:
> ```bash
> sudo -u postgres psql -c "ALTER USER postgres PASSWORD 'your_password';"
> ```
> Create the database, through `psql` or any PostgreSQL client:
> ```sql
> CREATE DATABASE university;
> ```
> The database name must match `DB_NAME`; the user and the password, `DB_USERNAME`/`DB_PASSWORD` from the `.env`. \
> The client opens with `sudo -u postgres psql` on Linux, `psql postgres` on macOS with Homebrew, and `psql -U postgres` on Windows. \
> The superuser is `postgres` on Linux and Windows, and your own operating system user on macOS with Homebrew. \
> On Windows, the `postgres` password is the one defined during installation. \
> For a `DB_USERNAME` other than `postgres`, create the user and give it ownership of the database — since PostgreSQL 15 the `public` schema belongs to the database owner, and `GRANT ALL PRIVILEGES` is not enough:
> ```sql
> CREATE USER <DB_USERNAME> WITH PASSWORD '<DB_PASSWORD>';
> ALTER DATABASE university OWNER TO <DB_USERNAME>;
> ```

**2.** Navigate to the project root and run the command to start the application:
> ```bash
> ./mvnw spring-boot:run
> ```
> The console displays the Spring log indicating the server came up.

**3.** Access the documentation: http://localhost:8080/swagger-ui/index.html

**4.** Shut down the application:
> Press `ctrl+c` in the application terminal. \
> To stop the PostgreSQL service, run the start command with `stop` in place of `start`.

### Option 2 — Via Docker Compose
Brings up the application and PostgreSQL in containers, under the `container` profile, with an **nginx** in front of the application applying per-IP rate limiting at the edge. The database is created on the volume's first boot and **Flyway** applies the migrations.

**1.** Navigate to the project root and bring up the stack:
> Comes up in the foreground, with the logs in the terminal:
> ```bash
> docker compose up
> ```
> To bring it up in the background (detached):
> ```bash
> docker compose up -d
> ```

**2.** Confirm that the three containers are `Up`:
> ```bash
> docker compose ps
> ```

**3.** Access the documentation: http://localhost:8080/swagger-ui/index.html

**4.** Follow the application logs in real time (ECS JSON format):
> ```bash
> docker compose logs -f app
> ```
> The command remains in the foreground — keep the terminal open.

**5.** Shut down the application:
> The database data is preserved in the volume:
> ```bash
> docker compose down
> ```
> To shut down and **erase** the database data:
> ```bash
> docker compose down -v
> ```
> To shut down only the application and the nginx, keeping the database up — for example, to [inspect it](#viewing-the-database) or free port `8080`:
> ```bash
> docker compose stop app nginx
> ```

> [!TIP]
> **Clean startup** — if the application restarts in a loop (`UnknownHostException: postgres`), an orphan container remained from a previous run. Recreate the stack from scratch:
> ```bash
> docker compose down --remove-orphans
> docker compose up -d
> ```
> The first command removes the containers, the network, and the orphans; the second brings the stack up from scratch.

### Option 3 — Via Kubernetes (Minikube)
Brings up the application and PostgreSQL as pods in a local Minikube cluster, under the `container` profile, with the **ingress-nginx** in front of the application applying per-IP rate limiting at the edge. The database is created on the PVC's first boot and **Flyway** applies the migrations.

**1.** Bring up the local cluster:
> ```bash
> minikube start
> ```

**2.** Navigate to the project root and build the image inside Minikube's Docker (the application uses `imagePullPolicy: Never`):
> On Linux and macOS:
> ```bash
> eval $(minikube docker-env)
> docker build -t university-api:latest .
> ```
> On Windows (PowerShell):
> ```powershell
> minikube docker-env | Invoke-Expression
> docker build -t university-api:latest .
> ```

**3.** Apply everything with Kustomize — it generates the Secret (from the `.env`) and the ConfigMap, and creates the resources:
> ```bash
> kubectl apply -k .
> ```

**4.** Confirm that both pods are `Running` and ready (`1/1` in the `READY` column):
> ```bash
> kubectl get pods -n university-api
> ```

**5.** Expose the API:
> **Via port-forward** — the API comes up at `http://localhost:8080`. The `port-forward` remains in the foreground — keep the terminal open:
> ```bash
> kubectl port-forward -n university-api svc/university-api-service 8080:8080
> ```
> The tunnel goes through the API server and is not subject to the rate limiting at the edge — access stays restricted to the local machine.
>
> **Via Ingress** — the API comes up at `http://university-api.local`, with per-IP rate limiting at the edge. The two Ingress resources were already applied in step 3 — all that remains is to enable the controller, map the host, and apply the `429` patch:
>
> On Linux and macOS:
> ```bash
> minikube addons enable ingress
> echo "$(minikube ip) university-api.local" | sudo tee -a /etc/hosts
> ```
> On Windows (PowerShell, as Administrator):
> ```powershell
> minikube addons enable ingress
> Add-Content -Path "$env:windir\System32\drivers\etc\hosts" -Value "$(minikube ip) university-api.local"
> ```
> On macOS and Windows with **Docker Desktop**, the `minikube ip` address is not reachable from the host: keep `minikube tunnel` running in another terminal and map `127.0.0.1` in its place.
>
> Adjust the rate limit response code — the controller responds `503` by default; the versioned patch aligns the edge with the API's `429`:
> ```bash
> kubectl -n ingress-nginx patch configmap ingress-nginx-controller --type merge --patch-file k8s/ingress-nginx-controller-patch.yaml
> ```
> Re-enabling the addon recreates the ConfigMap from scratch — reapply the patch in that case.

**6.** Access the documentation:
> **Via port-forward** — http://localhost:8080/swagger-ui/index.html
>
> **Via Ingress** — http://university-api.local/swagger-ui/index.html

**7.** Follow the application logs in real time (ECS JSON format):
> ```bash
> kubectl logs -f deploy/university-api -n university-api
> ```
> The command remains in the foreground — keep the terminal open.

**8.** Shut down the application:
> Removes all the resources (application + PostgreSQL) and **erases** the database data:
> ```bash
> kubectl delete namespace university-api
> ```
> To stop the cluster preserving its state:
> ```bash
> minikube stop
> ```

### Viewing the database
Each mode exposes its PostgreSQL on a distinct host port, which allows opening all three at the same time in any PostgreSQL client, each in its own connection. All connections use the same `DB_NAME`/`DB_USERNAME`/`DB_PASSWORD` from the `.env`:

| Mode | Host | Port | How |
|------|------|:-----:|------|
| Maven | `localhost` | `5432` | Default port of the native installation. |
| Docker Compose | `localhost` | `5433` | Published by compose, with the stack up. |
| Kubernetes (Minikube) | `localhost` | `5434` | Opened by the `port-forward` tunnel below. |

For Kubernetes, open the tunnel before connecting and keep the terminal open:
> ```bash
> kubectl port-forward -n university-api svc/postgres 5434:5432
> ```
> In the `5434:5432` mapping, the left is the tunnel's **local** port; the right, the port Postgres listens on **inside the cluster**. \
> The `5434` avoids collision with the native PostgreSQL (`5432`) and the Docker one (`5433`). \
> The tunnel goes through the API server and is not subject to the NetworkPolicy — access stays restricted to the local machine.

## Tests
The project has **four test layers** identified by suffix: three fast ones and the integration one (`*IT`), on a real PostgreSQL.

| Suffix | What it tests | Runs on |
|--------|-------------|---------|
| `*ServiceTest` | Business rules, at the unit level (Mockito, mocked repositories) | JVM (no database) |
| `*RepositoryTest` | JPA mapping and queries, at the slice level | In-memory H2 |
| `*ControllerTest` | Web/MVC layer, at the slice level (mocked security) | JVM (no database) |
| `*IT` | Full integration flow | Real PostgreSQL (Testcontainers) |

**1.** Run the fast tests — unit + slice (Surefire):
> ```bash
> ./mvnw test
> ```
> Does not run the `*IT`. \
> Generates the **JaCoCo** coverage report at `target/site/jacoco/index.html`.

**2.** Run the full suite — includes the `*IT` integration tests (Failsafe):
> ```bash
> ./mvnw verify
> ```
> Requires a running **Docker daemon** — Testcontainers brings up a real PostgreSQL for the `*IT`.

**3.** Run a specific target:
> An entire layer:
> ```bash
> ./mvnw test -Dtest="*ServiceTest"
> ```
> A class:
> ```bash
> ./mvnw test -Dtest=StudentServiceTest
> ```
> A single method:
> ```bash
> ./mvnw test -Dtest=StudentServiceTest#create_ShouldReturnResponseDTO_WhenDataIsValid
> ```
> A specific integration test (Failsafe uses `-Dit.test`):
> ```bash
> ./mvnw verify -Dit.test=DatabaseBehaviorIT
> ```

## Endpoints
Local base URL: `http://localhost:8080`. The **interactive** documentation (schemas + *try it out*) lives in the **Swagger UI** — the tables below are the quick reference.

**Authentication:** except for the routes marked `Public`, **every** request requires a JWT token in the `Authorization: Bearer <token>` header. Obtain the token at `POST /auth/login` and send it in the remaining calls. Roles: `USER` and `ADMIN`.

**Conventions:**
- **Listings** — paginated: `?page=0&size=20&sort=field,asc` (maximum size: 100). Without `sort`, ordering is by `name` — by `cardNumber` on student cards and by `username` on users; in every case `id` is appended as the final tiebreaker, so that tied records neither repeat on one page nor vanish from another.
- **Conditional writes** — `PUT` and `DELETE` require the `If-Match` header with the `ETag` from a read: fetch the record, keep the `ETag` of the response, and send it back. Without the header, the write is rejected with `428`; over a version that has already changed, with `412`. The `ETag` comes from the get by ID and the creation — listings and the `PUT` response do not return it (the returned body is not a copy of what was sent), so a second edit in sequence requires reading the record again.
- **Normalization** — `acronym` and `cardNumber` are normalized to uppercase; `username` and emails, to lowercase.
- **Access** — `Public`: no token · `USER · ADMIN`: any authenticated user · `ADMIN`: administrator only.
- **Errors** — `400` (validation / malformed identifier in the URL / invalid `sort` property), `401` (missing / invalid token), `403` (insufficient role), `404` (not found), `409` (duplication / concurrency / dependencies), `412` (the record version changed since it was read), `428` (missing `If-Match` header), `429` (too many login attempts / per-IP rate limiting at the edge).
- **Error headers** — the `401` comes with `WWW-Authenticate: Bearer`; the `429` of the login lock comes with `Retry-After` carrying the remaining seconds.
- **Error format** — every failure the API answers comes out as a problem detail in `application/problem+json`: `title` states the problem type, `detail` states what happened in this occurrence, `instance` carries the route, `errors` (validation failures only) lists each rejected field and the reason, and the `traceId` is the same identifier that stamps the log lines of that request — reporting it is what allows the request to be located without searching by time. The exception is the `429` of the per-IP rate limiting: the request is rejected at the edge, before reaching the API, and the response is nginx's error page.

### Authentication — `/auth`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| POST | `/auth/register` | Self-registration of a new user (`USER` role) | Public |
| POST | `/auth/login` | Authenticates and returns the JWT token | Public |

<details>
<summary><code>POST /auth/register</code> — Self-registration of a new user (<code>USER</code> role)</summary>

> **URL:** `/auth/register` \
> **Headers:** `Content-Type: application/json` — public route, no token required.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `username` | string | Yes | Between 3 and 50 characters · unique among users |
| `password` | string | Yes | Between 8 and 72 characters (at most 72 bytes in UTF-8), with at least one uppercase letter, one lowercase letter and one number |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / username already registered) · `409` (concurrent registration with a duplicate username).

</details>

<details>
<summary><code>POST /auth/login</code> — Authenticates and returns the JWT token</summary>

> **URL:** `/auth/login` \
> **Headers:** `Content-Type: application/json` — public route, no token required.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `username` | string | Yes | Between 3 and 50 characters |
| `password` | string | Yes | — |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd"
}
```

**Response — `200 OK`:**

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.payload.signature",
  "type": "Bearer",
  "username": "john.smith",
  "role": "USER"
}
```

The failure counter lives in the memory of each application instance: with more than one replica running, the limit of 5 attempts applies per replica.

**Errors:** `400` (validation) · `401` (invalid credentials) · `429` (account temporarily locked after 5 failures — `Retry-After` header carrying the remaining seconds).

</details>

### Universities — `/universities`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/universities` | Lists universities | USER · ADMIN |
| GET | `/universities/{id}` | Finds by ID | USER · ADMIN |
| POST | `/universities` | Creates | ADMIN |
| PUT | `/universities/{id}` | Updates | ADMIN |
| DELETE | `/universities/{id}` | Removes | ADMIN |

<details>
<summary><code>GET /universities</code> — Lists universities</summary>

> **URL:** `/universities?page=0&size=20&sort=name,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "University of California",
      "acronym": "UC",
      "universityType": "PUBLIC",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token).

</details>

<details>
<summary><code>GET /universities/{id}</code> — Finds by ID</summary>

> **URL:** `/universities/{id}` \
> **Path:** `id` — UUID of the university. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (university not found).

</details>

<details>
<summary><code>POST /universities</code> — Creates</summary>

> **URL:** `/universities` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `acronym` | string | Yes | Up to 10 characters · unique among universities |
| `universityType` | enum | Yes | `PUBLIC` or `PRIVATE` |

```json
{
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / acronym already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `409` (concurrent registration with a duplicate acronym).

</details>

<details>
<summary><code>PUT /universities/{id}</code> — Updates</summary>

> **URL:** `/universities/{id}` \
> **Path:** `id` — UUID of the university. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `acronym` | string | Yes | Up to 10 characters · unique among universities |
| `universityType` | enum | Yes | `PUBLIC` or `PRIVATE` |

```json
{
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC"
}
```

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / malformed identifier in the URL / acronym already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (university not found) · `409` (concurrent registration with a duplicate acronym / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /universities/{id}</code> — Removes</summary>

> **URL:** `/universities/{id}` \
> **Path:** `id` — UUID of the university. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (university not found) · `409` (the university has departments and cannot be removed / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

### Departments — `/departments`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/departments` | Lists departments | USER · ADMIN |
| GET | `/departments/by-university/{universityId}` | Lists those of a university | USER · ADMIN |
| GET | `/departments/{id}` | Finds by ID | USER · ADMIN |
| POST | `/departments` | Creates | ADMIN |
| PUT | `/departments/{id}` | Updates | ADMIN |
| DELETE | `/departments/{id}` | Removes | ADMIN |

<details>
<summary><code>GET /departments</code> — Lists departments</summary>

> **URL:** `/departments?page=0&size=20&sort=name,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "Computer Science Department",
      "acronym": "CS",
      "academicUnit": "Exact Sciences",
      "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "headName": "John Smith",
      "headType": "TEACHER",
      "contactEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "location": "Building A, Room 101",
      "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "universityName": "University of California",
      "universityAcronym": "UC",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

> `headId`, `headName`, and `headType` are null when the department has no head.

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token).

</details>

<details>
<summary><code>GET /departments/by-university/{universityId}</code> — Lists those of a university</summary>

> **URL:** `/departments/by-university/{universityId}?page=0&size=20&sort=name,asc` \
> **Path:** `universityId` — UUID of the university. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "Computer Science Department",
      "acronym": "CS",
      "academicUnit": "Exact Sciences",
      "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "headName": "John Smith",
      "headType": "TEACHER",
      "contactEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "location": "Building A, Room 101",
      "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "universityName": "University of California",
      "universityAcronym": "UC",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

> `headId`, `headName`, and `headType` are null when the department has no head.

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (university not found).

</details>

<details>
<summary><code>GET /departments/{id}</code> — Finds by ID</summary>

> **URL:** `/departments/{id}` \
> **Path:** `id` — UUID of the department. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "Computer Science Department",
  "acronym": "CS",
  "academicUnit": "Exact Sciences",
  "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "headName": "John Smith",
  "headType": "TEACHER",
  "contactEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "location": "Building A, Room 101",
  "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "universityName": "University of California",
  "universityAcronym": "UC",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

> `headId`, `headName`, and `headType` are null when the department has no head.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (department not found).

</details>

<details>
<summary><code>POST /departments</code> — Creates</summary>

> **URL:** `/departments` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `acronym` | string | Yes | Up to 10 characters · unique among departments |
| `academicUnit` | string | No | Up to 100 characters |
| `headId` | UUID | No | Head — must reference an existing teacher or employee |
| `contactEmail` | string | No | Valid email · up to 100 characters · unique among departments |
| `phone` | string | No | Up to 20 characters |
| `location` | string | No | Up to 150 characters |
| `universityId` | UUID | Yes | Must reference an existing university |

```json
{
  "name": "Computer Science Department",
  "acronym": "CS",
  "academicUnit": "Exact Sciences",
  "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "contactEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "location": "Building A, Room 101",
  "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "Computer Science Department",
  "acronym": "CS",
  "academicUnit": "Exact Sciences",
  "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "headName": "John Smith",
  "headType": "TEACHER",
  "contactEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "location": "Building A, Room 101",
  "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "universityName": "University of California",
  "universityAcronym": "UC",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

> `headId`, `headName`, and `headType` are null when the department has no head.

**Errors:** `400` (validation / acronym or contact email already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (referenced university or head not found) · `409` (concurrent registration with a duplicate unique value).

</details>

<details>
<summary><code>PUT /departments/{id}</code> — Updates</summary>

> **URL:** `/departments/{id}` \
> **Path:** `id` — UUID of the department. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `acronym` | string | Yes | Up to 10 characters · unique among departments |
| `academicUnit` | string | No | Up to 100 characters |
| `headId` | UUID | No | Head — must reference an existing teacher or employee |
| `contactEmail` | string | No | Valid email · up to 100 characters · unique among departments |
| `phone` | string | No | Up to 20 characters |
| `location` | string | No | Up to 150 characters |
| `universityId` | UUID | Yes | Must reference an existing university |

```json
{
  "name": "Computer Science Department",
  "acronym": "CS",
  "academicUnit": "Exact Sciences",
  "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "contactEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "location": "Building A, Room 101",
  "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "Computer Science Department",
  "acronym": "CS",
  "academicUnit": "Exact Sciences",
  "headId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "headName": "John Smith",
  "headType": "TEACHER",
  "contactEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "location": "Building A, Room 101",
  "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "universityName": "University of California",
  "universityAcronym": "UC",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

> `headId`, `headName`, and `headType` are null when the department has no head.

**Errors:** `400` (validation / malformed identifier in the URL / acronym or contact email already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (department, university, or head not found) · `409` (concurrent registration with a duplicate unique value / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /departments/{id}</code> — Removes</summary>

> **URL:** `/departments/{id}` \
> **Path:** `id` — UUID of the department. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (department not found) · `409` (the department has dependents — teachers, employees, or students — and cannot be removed / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

### Teachers — `/teachers`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/teachers` | Lists teachers | USER · ADMIN |
| GET | `/teachers/by-department/{departmentId}` | Lists those of a department | USER · ADMIN |
| GET | `/teachers/{id}` | Finds by ID | USER · ADMIN |
| GET | `/teachers/{teacherId}/employees` | Lists employees associated with the teacher | USER · ADMIN |
| POST | `/teachers` | Creates | ADMIN |
| PUT | `/teachers/{id}` | Updates | ADMIN |
| DELETE | `/teachers/{id}` | Removes | ADMIN |

<details>
<summary><code>GET /teachers</code> — Lists teachers</summary>

> **URL:** `/teachers?page=0&size=20&sort=name,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "academicDegree": "MASTER",
      "workArea": "Artificial Intelligence",
      "workSchedule": "FORTY_HOURS",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token).

</details>

<details>
<summary><code>GET /teachers/by-department/{departmentId}</code> — Lists those of a department</summary>

> **URL:** `/teachers/by-department/{departmentId}?page=0&size=20&sort=name,asc` \
> **Path:** `departmentId` — UUID of the department. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "academicDegree": "MASTER",
      "workArea": "Artificial Intelligence",
      "workSchedule": "FORTY_HOURS",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (department not found).

</details>

<details>
<summary><code>GET /teachers/{id}</code> — Finds by ID</summary>

> **URL:** `/teachers/{id}` \
> **Path:** `id` — UUID of the teacher. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "academicDegree": "MASTER",
  "workArea": "Artificial Intelligence",
  "workSchedule": "FORTY_HOURS",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (teacher not found).

</details>

<details>
<summary><code>GET /teachers/{teacherId}/employees</code> — Lists employees associated with the teacher</summary>

> **URL:** `/teachers/{teacherId}/employees?page=0&size=20&sort=name,asc` \
> **Path:** `teacherId` — UUID of the teacher. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "position": "IT_ANALYST",
      "contractType": "PERMANENT",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (teacher not found).

</details>

<details>
<summary><code>POST /teachers</code> — Creates</summary>

> **URL:** `/teachers` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `documentNumber` | string | Yes | Valid CPF with exactly 11 digits · unique across the entire staff (teachers and employees) |
| `institutionalEmail` | string | Yes | Valid email · up to 100 characters · unique across the entire staff (teachers and employees) |
| `phone` | string | No | Up to 20 characters |
| `academicDegree` | enum | Yes | `BACHELOR`, `SPECIALIZATION`, `MASTER`, `DOCTORATE` or `POSTDOCTORATE` |
| `workArea` | string | No | Up to 100 characters |
| `workSchedule` | enum | Yes | `TWENTY_HOURS`, `FORTY_HOURS` or `EXCLUSIVE_DEDICATION` |
| `departmentId` | UUID | Yes | Must reference an existing department |

```json
{
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "academicDegree": "MASTER",
  "workArea": "Artificial Intelligence",
  "workSchedule": "FORTY_HOURS",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "academicDegree": "MASTER",
  "workArea": "Artificial Intelligence",
  "workSchedule": "FORTY_HOURS",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / CPF or institutional email already registered in the staff) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (referenced department not found) · `409` (concurrent registration with a duplicate unique value).

</details>

<details>
<summary><code>PUT /teachers/{id}</code> — Updates</summary>

> **URL:** `/teachers/{id}` \
> **Path:** `id` — UUID of the teacher. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `documentNumber` | string | Yes | Valid CPF with exactly 11 digits · unique across the entire staff (teachers and employees) |
| `institutionalEmail` | string | Yes | Valid email · up to 100 characters · unique across the entire staff (teachers and employees) |
| `phone` | string | No | Up to 20 characters |
| `academicDegree` | enum | Yes | `BACHELOR`, `SPECIALIZATION`, `MASTER`, `DOCTORATE` or `POSTDOCTORATE` |
| `workArea` | string | No | Up to 100 characters |
| `workSchedule` | enum | Yes | `TWENTY_HOURS`, `FORTY_HOURS` or `EXCLUSIVE_DEDICATION` |
| `departmentId` | UUID | Yes | Must reference an existing department |

```json
{
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "academicDegree": "MASTER",
  "workArea": "Artificial Intelligence",
  "workSchedule": "FORTY_HOURS",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "academicDegree": "MASTER",
  "workArea": "Artificial Intelligence",
  "workSchedule": "FORTY_HOURS",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / malformed identifier in the URL / CPF or institutional email already registered in the staff) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (teacher or department not found) · `409` (concurrent registration with a duplicate unique value / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /teachers/{id}</code> — Removes</summary>

> **URL:** `/teachers/{id}` \
> **Path:** `id` — UUID of the teacher. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

> Deletion is not blocked by links: advised students are left without an advisor, the department they headed is left without a head, and the associations with employees are removed.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (teacher not found) · `409` (a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

### Employees — `/employees`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/employees` | Lists employees | USER · ADMIN |
| GET | `/employees/by-department/{departmentId}` | Lists those of a department | USER · ADMIN |
| GET | `/employees/{id}` | Finds by ID | USER · ADMIN |
| GET | `/employees/{employeeId}/teachers` | Lists teachers associated with the employee | USER · ADMIN |
| GET | `/employees/{employeeId}/students` | Lists students associated with the employee | USER · ADMIN |
| POST | `/employees` | Creates | ADMIN |
| PUT | `/employees/{id}` | Updates | ADMIN |
| DELETE | `/employees/{id}` | Removes | ADMIN |
| POST | `/employees/{employeeId}/teachers/{teacherId}` | Associates a teacher with the employee | ADMIN |
| DELETE | `/employees/{employeeId}/teachers/{teacherId}` | Disassociates the teacher | ADMIN |
| POST | `/employees/{employeeId}/students/{studentId}` | Associates a student with the employee | ADMIN |
| DELETE | `/employees/{employeeId}/students/{studentId}` | Disassociates the student | ADMIN |

<details>
<summary><code>GET /employees</code> — Lists employees</summary>

> **URL:** `/employees?page=0&size=20&sort=name,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "position": "IT_ANALYST",
      "contractType": "PERMANENT",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token).

</details>

<details>
<summary><code>GET /employees/by-department/{departmentId}</code> — Lists those of a department</summary>

> **URL:** `/employees/by-department/{departmentId}?page=0&size=20&sort=name,asc` \
> **Path:** `departmentId` — UUID of the department. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "position": "IT_ANALYST",
      "contractType": "PERMANENT",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (department not found).

</details>

<details>
<summary><code>GET /employees/{id}</code> — Finds by ID</summary>

> **URL:** `/employees/{id}` \
> **Path:** `id` — UUID of the employee. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "position": "IT_ANALYST",
  "contractType": "PERMANENT",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (employee not found).

</details>

<details>
<summary><code>GET /employees/{employeeId}/teachers</code> — Lists teachers associated with the employee</summary>

> **URL:** `/employees/{employeeId}/teachers?page=0&size=20&sort=name,asc` \
> **Path:** `employeeId` — UUID of the employee. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "academicDegree": "MASTER",
      "workArea": "Artificial Intelligence",
      "workSchedule": "FORTY_HOURS",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (employee not found).

</details>

<details>
<summary><code>GET /employees/{employeeId}/students</code> — Lists students associated with the employee</summary>

> **URL:** `/employees/{employeeId}/students?page=0&size=20&sort=name,asc` \
> **Path:** `employeeId` — UUID of the employee. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "birthDate": "2000-05-15",
      "documentNumber": "12345678909",
      "registrationNumber": "2024001234",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "teacherName": "John Smith",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

> `teacherId` and `teacherName` are null when the student has no advisor.

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (employee not found).

</details>

<details>
<summary><code>POST /employees</code> — Creates</summary>

> **URL:** `/employees` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `documentNumber` | string | Yes | Valid CPF with exactly 11 digits · unique across the entire staff (teachers and employees) |
| `institutionalEmail` | string | Yes | Valid email · up to 100 characters · unique across the entire staff (teachers and employees) |
| `phone` | string | No | Up to 20 characters |
| `position` | enum | Yes | Position — one of the values listed below the table |
| `contractType` | enum | Yes | `PERMANENT`, `STATUTORY`, `OUTSOURCED` or `SCHOLARSHIP_HOLDER` |
| `departmentId` | UUID | Yes | Must reference an existing department |

Valid `position` values: `SIGN_LANGUAGE_INTERPRETER` · `ACCESSIBILITY_ASSISTANT` · `BRAILLE_READER` · `EDUCATIONAL_PSYCHOLOGIST` · `EDUCATIONAL_COUNSELOR` · `SOCIAL_WORKER` · `PEDAGOGUE` · `LABORATORY_TECHNICIAN` · `LABORATORY_ASSISTANT` · `LIBRARIAN` · `LIBRARY_ASSISTANT` · `ACADEMIC_SECRETARY` · `SECRETARIAL_ASSISTANT` · `IT_ANALYST` · `IT_TECHNICIAN` · `IT_COORDINATOR` · `HR_ANALYST` · `HR_ASSISTANT` · `HR_COORDINATOR` · `FINANCIAL_ANALYST` · `FINANCIAL_ASSISTANT` · `FINANCIAL_COORDINATOR` · `ADMINISTRATIVE_TECHNICIAN` · `ADMINISTRATIVE_ASSISTANT` · `ADMINISTRATIVE_ANALYST` · `ADMINISTRATIVE_COORDINATOR` · `ADMINISTRATIVE_MANAGER` · `MAINTENANCE_TECHNICIAN` · `CLEANING_SUPERVISOR` · `SECURITY_GUARD`.

```json
{
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "position": "IT_ANALYST",
  "contractType": "PERMANENT",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "position": "IT_ANALYST",
  "contractType": "PERMANENT",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / CPF or institutional email already registered in the staff) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (referenced department not found) · `409` (concurrent registration with a duplicate unique value).

</details>

<details>
<summary><code>PUT /employees/{id}</code> — Updates</summary>

> **URL:** `/employees/{id}` \
> **Path:** `id` — UUID of the employee. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `documentNumber` | string | Yes | Valid CPF with exactly 11 digits · unique across the entire staff (teachers and employees) |
| `institutionalEmail` | string | Yes | Valid email · up to 100 characters · unique across the entire staff (teachers and employees) |
| `phone` | string | No | Up to 20 characters |
| `position` | enum | Yes | Position — one of the values listed below the table |
| `contractType` | enum | Yes | `PERMANENT`, `STATUTORY`, `OUTSOURCED` or `SCHOLARSHIP_HOLDER` |
| `departmentId` | UUID | Yes | Must reference an existing department |

Valid `position` values: `SIGN_LANGUAGE_INTERPRETER` · `ACCESSIBILITY_ASSISTANT` · `BRAILLE_READER` · `EDUCATIONAL_PSYCHOLOGIST` · `EDUCATIONAL_COUNSELOR` · `SOCIAL_WORKER` · `PEDAGOGUE` · `LABORATORY_TECHNICIAN` · `LABORATORY_ASSISTANT` · `LIBRARIAN` · `LIBRARY_ASSISTANT` · `ACADEMIC_SECRETARY` · `SECRETARIAL_ASSISTANT` · `IT_ANALYST` · `IT_TECHNICIAN` · `IT_COORDINATOR` · `HR_ANALYST` · `HR_ASSISTANT` · `HR_COORDINATOR` · `FINANCIAL_ANALYST` · `FINANCIAL_ASSISTANT` · `FINANCIAL_COORDINATOR` · `ADMINISTRATIVE_TECHNICIAN` · `ADMINISTRATIVE_ASSISTANT` · `ADMINISTRATIVE_ANALYST` · `ADMINISTRATIVE_COORDINATOR` · `ADMINISTRATIVE_MANAGER` · `MAINTENANCE_TECHNICIAN` · `CLEANING_SUPERVISOR` · `SECURITY_GUARD`.

```json
{
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "position": "IT_ANALYST",
  "contractType": "PERMANENT",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "documentNumber": "12345678909",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "position": "IT_ANALYST",
  "contractType": "PERMANENT",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / malformed identifier in the URL / CPF or institutional email already registered in the staff) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (employee or department not found) · `409` (concurrent registration with a duplicate unique value / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /employees/{id}</code> — Removes</summary>

> **URL:** `/employees/{id}` \
> **Path:** `id` — UUID of the employee. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

> Deletion is not blocked by links: the department they headed is left without a head and the associations with teachers and students are removed.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (employee not found) · `409` (a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>POST /employees/{employeeId}/teachers/{teacherId}</code> — Associates a teacher with the employee</summary>

> **URL:** `/employees/{employeeId}/teachers/{teacherId}` \
> **Path:** `employeeId` — UUID of the employee · `teacherId` — UUID of the teacher. \
> **Headers:** `Authorization: Bearer <token>` — requires the `ADMIN` role.

No request body — both IDs are given in the URL.

**Response — `204 No Content`** — no body.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (employee or teacher not found) · `409` (the association already exists).

</details>

<details>
<summary><code>DELETE /employees/{employeeId}/teachers/{teacherId}</code> — Disassociates the teacher</summary>

> **URL:** `/employees/{employeeId}/teachers/{teacherId}` \
> **Path:** `employeeId` — UUID of the employee · `teacherId` — UUID of the teacher. \
> **Headers:** `Authorization: Bearer <token>` — requires the `ADMIN` role.

No request body — both IDs are given in the URL.

**Response — `204 No Content`** — no body.

Two simultaneous disassociations of the same pair both answer `204`: the second one no longer finds the link to erase and does not treat that as an error — unlike the association, where the second one receives `409`.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (employee, teacher or association not found).

</details>

<details>
<summary><code>POST /employees/{employeeId}/students/{studentId}</code> — Associates a student with the employee</summary>

> **URL:** `/employees/{employeeId}/students/{studentId}` \
> **Path:** `employeeId` — UUID of the employee · `studentId` — UUID of the student. \
> **Headers:** `Authorization: Bearer <token>` — requires the `ADMIN` role.

No request body — both IDs are given in the URL.

**Response — `204 No Content`** — no body.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (employee or student not found) · `409` (the association already exists).

</details>

<details>
<summary><code>DELETE /employees/{employeeId}/students/{studentId}</code> — Disassociates the student</summary>

> **URL:** `/employees/{employeeId}/students/{studentId}` \
> **Path:** `employeeId` — UUID of the employee · `studentId` — UUID of the student. \
> **Headers:** `Authorization: Bearer <token>` — requires the `ADMIN` role.

No request body — both IDs are given in the URL.

**Response — `204 No Content`** — no body.

Two simultaneous disassociations of the same pair both answer `204`: the second one no longer finds the link to erase and does not treat that as an error — unlike the association, where the second one receives `409`.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (employee, student or association not found).

</details>

### Students — `/students`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/students` | Lists students | USER · ADMIN |
| GET | `/students/by-department/{departmentId}` | Lists those of a department | USER · ADMIN |
| GET | `/students/by-teacher/{teacherId}` | Lists those advised by a teacher | USER · ADMIN |
| GET | `/students/{id}` | Finds by ID | USER · ADMIN |
| GET | `/students/{studentId}/employees` | Lists employees associated with the student | USER · ADMIN |
| POST | `/students` | Creates | ADMIN |
| PUT | `/students/{id}` | Updates | ADMIN |
| DELETE | `/students/{id}` | Removes | ADMIN |

<details>
<summary><code>GET /students</code> — Lists students</summary>

> **URL:** `/students?page=0&size=20&sort=name,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "birthDate": "2000-05-15",
      "documentNumber": "12345678909",
      "registrationNumber": "2024001234",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "teacherName": "John Smith",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

> `teacherId` and `teacherName` are null when the student has no advisor.

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token).

</details>

<details>
<summary><code>GET /students/by-department/{departmentId}</code> — Lists those of a department</summary>

> **URL:** `/students/by-department/{departmentId}?page=0&size=20&sort=name,asc` \
> **Path:** `departmentId` — UUID of the department. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "birthDate": "2000-05-15",
      "documentNumber": "12345678909",
      "registrationNumber": "2024001234",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "teacherName": "John Smith",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

> `teacherId` and `teacherName` are null when the student has no advisor.

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (department not found).

</details>

<details>
<summary><code>GET /students/by-teacher/{teacherId}</code> — Lists those advised by a teacher</summary>

> **URL:** `/students/by-teacher/{teacherId}?page=0&size=20&sort=name,asc` \
> **Path:** `teacherId` — UUID of the teacher. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "birthDate": "2000-05-15",
      "documentNumber": "12345678909",
      "registrationNumber": "2024001234",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "teacherName": "John Smith",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (teacher not found).

</details>

<details>
<summary><code>GET /students/{id}</code> — Finds by ID</summary>

> **URL:** `/students/{id}` \
> **Path:** `id` — UUID of the student. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "birthDate": "2000-05-15",
  "documentNumber": "12345678909",
  "registrationNumber": "2024001234",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "teacherName": "John Smith",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

> `teacherId` and `teacherName` are null when the student has no advisor.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (student not found).

</details>

<details>
<summary><code>GET /students/{studentId}/employees</code> — Lists employees associated with the student</summary>

> **URL:** `/students/{studentId}/employees?page=0&size=20&sort=name,asc` \
> **Path:** `studentId` — UUID of the student. \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "name": "John Smith",
      "documentNumber": "12345678909",
      "institutionalEmail": "john.smith@university.edu",
      "phone": "+5511999999999",
      "position": "IT_ANALYST",
      "contractType": "PERMANENT",
      "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "departmentName": "Computer Science Department",
      "departmentAcronym": "CS",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (malformed identifier in the URL / invalid `sort` property) · `401` (missing / invalid token) · `404` (student not found).

</details>

<details>
<summary><code>POST /students</code> — Creates</summary>

> **URL:** `/students` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `birthDate` | date | Yes | `YYYY-MM-DD` format · must be in the past · age between 10 and 120 years |
| `documentNumber` | string | Yes | Valid CPF with exactly 11 digits · unique among students |
| `registrationNumber` | string | Yes | Registration number — up to 20 characters · unique among students |
| `institutionalEmail` | string | Yes | Valid email · up to 100 characters · unique among students |
| `phone` | string | No | Up to 20 characters |
| `departmentId` | UUID | Yes | Must reference an existing department |
| `teacherId` | UUID | No | Advisor — must reference an existing teacher when provided |

```json
{
  "name": "John Smith",
  "birthDate": "2000-05-15",
  "documentNumber": "12345678909",
  "registrationNumber": "2024001234",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "birthDate": "2000-05-15",
  "documentNumber": "12345678909",
  "registrationNumber": "2024001234",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "teacherName": "John Smith",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

> `teacherId` and `teacherName` are null when the student has no advisor.

**Errors:** `400` (validation / CPF, registration number or institutional email already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (referenced department or teacher not found) · `409` (concurrent registration with a duplicate unique value).

</details>

<details>
<summary><code>PUT /students/{id}</code> — Updates</summary>

> **URL:** `/students/{id}` \
> **Path:** `id` — UUID of the student. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `name` | string | Yes | Up to 120 characters |
| `birthDate` | date | Yes | `YYYY-MM-DD` format · must be in the past · age between 10 and 120 years |
| `documentNumber` | string | Yes | Valid CPF with exactly 11 digits · unique among students |
| `registrationNumber` | string | Yes | Registration number — up to 20 characters · unique among students |
| `institutionalEmail` | string | Yes | Valid email · up to 100 characters · unique among students |
| `phone` | string | No | Up to 20 characters |
| `departmentId` | UUID | Yes | Must reference an existing department |
| `teacherId` | UUID | No | Advisor — must reference an existing teacher when provided |

```json
{
  "name": "John Smith",
  "birthDate": "2000-05-15",
  "documentNumber": "12345678909",
  "registrationNumber": "2024001234",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "John Smith",
  "birthDate": "2000-05-15",
  "documentNumber": "12345678909",
  "registrationNumber": "2024001234",
  "institutionalEmail": "john.smith@university.edu",
  "phone": "+5511999999999",
  "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "departmentName": "Computer Science Department",
  "departmentAcronym": "CS",
  "teacherId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "teacherName": "John Smith",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

> `teacherId` and `teacherName` are null when the student has no advisor.

**Errors:** `400` (validation / malformed identifier in the URL / CPF, registration number or institutional email already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (student, department, or teacher not found) · `409` (concurrent registration with a duplicate unique value / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /students/{id}</code> — Removes</summary>

> **URL:** `/students/{id}` \
> **Path:** `id` — UUID of the student. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

> Deletion is not blocked by links: the student's card is removed as well and the associations with employees are removed.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (student not found) · `409` (a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

### Student cards — `/student-cards`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/student-cards` | Lists student cards | USER · ADMIN |
| GET | `/student-cards/by-student/{studentId}` | Finds the card of a student | USER · ADMIN |
| GET | `/student-cards/{id}` | Finds by ID | USER · ADMIN |
| POST | `/student-cards` | Creates | ADMIN |
| PUT | `/student-cards/{id}` | Updates | ADMIN |
| DELETE | `/student-cards/{id}` | Removes | ADMIN |

<details>
<summary><code>GET /student-cards</code> — Lists student cards</summary>

> **URL:** `/student-cards?page=0&size=20&sort=cardNumber,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "cardNumber": "STU-2024-0001",
      "issueDate": "2024-03-01",
      "expiryDate": "2028-03-01",
      "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "studentName": "John Smith",
      "studentRegistrationNumber": "2024001234",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token).

</details>

<details>
<summary><code>GET /student-cards/by-student/{studentId}</code> — Finds the card of a student</summary>

> **URL:** `/student-cards/by-student/{studentId}` \
> **Path:** `studentId` — UUID of the student. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "studentName": "John Smith",
  "studentRegistrationNumber": "2024001234",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (student not found, or the student has no card).

</details>

<details>
<summary><code>GET /student-cards/{id}</code> — Finds by ID</summary>

> **URL:** `/student-cards/{id}` \
> **Path:** `id` — UUID of the student card. \
> **Headers:** `Authorization: Bearer <token>`

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "studentName": "John Smith",
  "studentRegistrationNumber": "2024001234",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `404` (student card not found).

</details>

<details>
<summary><code>POST /student-cards</code> — Creates</summary>

> **URL:** `/student-cards` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `cardNumber` | string | Yes | Up to 50 characters · unique among student cards |
| `issueDate` | date | Yes | `YYYY-MM-DD` format · cannot be in the future · cannot be before the student turns 10 |
| `expiryDate` | date | Yes | `YYYY-MM-DD` format · must be after the issue date |
| `studentId` | UUID | Yes | Must reference an existing student · a student can only have one card |

```json
{
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "studentName": "John Smith",
  "studentRegistrationNumber": "2024001234",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / card number already registered, student already has a card, or issue date before the student turns 10) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (referenced student not found) · `409` (concurrent registration with a duplicate unique value).

</details>

<details>
<summary><code>PUT /student-cards/{id}</code> — Updates</summary>

> **URL:** `/student-cards/{id}` \
> **Path:** `id` — UUID of the student card. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `cardNumber` | string | Yes | Up to 50 characters · unique among student cards |
| `issueDate` | date | Yes | `YYYY-MM-DD` format · cannot be in the future · cannot be before the student turns 10 |
| `expiryDate` | date | Yes | `YYYY-MM-DD` format · must be after the issue date |
| `studentId` | UUID | Yes | Must reference an existing student · a student can only have one card |

```json
{
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "studentName": "John Smith",
  "studentRegistrationNumber": "2024001234",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / malformed identifier in the URL / card number already registered, student already has a card, or issue date before the student turns 10) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (student card or student not found) · `409` (concurrent registration with a duplicate unique value / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /student-cards/{id}</code> — Removes</summary>

> **URL:** `/student-cards/{id}` \
> **Path:** `id` — UUID of the student card. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (student card not found) · `409` (a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

### Users — `/users` _(ADMIN only)_
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/users` | Lists users | ADMIN |
| GET | `/users/{id}` | Finds by ID | ADMIN |
| POST | `/users` | Creates a user (arbitrary role) | ADMIN |
| PUT | `/users/{id}` | Updates (username / password / role) | ADMIN |
| DELETE | `/users/{id}` | Removes | ADMIN |

<details>
<summary><code>GET /users</code> — Lists users</summary>

> **URL:** `/users?page=0&size=20&sort=username,asc` \
> **Query (optional):** `page` — page number, starts at `0` · `size` — items per page, maximum `100` · `sort` — `field,asc` or `field,desc`. \
> **Headers:** `Authorization: Bearer <token>` — requires the `ADMIN` role.

**Response — `200 OK`:**

```json
{
  "content": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "username": "john.smith",
      "role": "USER",
      "createdAt": "2026-06-24T12:00:00.482913Z",
      "updatedAt": "2026-06-24T12:00:00.482913Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**Errors:** `400` (invalid `sort` property) · `401` (missing / invalid token) · `403` (insufficient role).

</details>

<details>
<summary><code>GET /users/{id}</code> — Finds by ID</summary>

> **URL:** `/users/{id}` \
> **Path:** `id` — UUID of the user. \
> **Headers:** `Authorization: Bearer <token>` — requires the `ADMIN` role.

**Response — `200 OK`** — `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (user not found).

</details>

<details>
<summary><code>POST /users</code> — Creates a user (arbitrary role)</summary>

> **URL:** `/users` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `username` | string | Yes | Between 3 and 50 characters · unique among users |
| `password` | string | Yes | Between 8 and 72 characters (at most 72 bytes in UTF-8), with at least one uppercase letter, one lowercase letter and one number |
| `role` | enum | Yes | `ADMIN` or `USER` |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd",
  "role": "USER"
}
```

**Response — `201 Created`** — `Location` header with the URL of the created resource and `ETag` header with the record version:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / username already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `409` (concurrent registration with a duplicate username).

</details>

<details>
<summary><code>PUT /users/{id}</code> — Updates (username / password / role)</summary>

> **URL:** `/users/{id}` \
> **Path:** `id` — UUID of the user. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Request body:**

| Field | Type | Required | Constraints |
|-------|------|-------------|------------|
| `username` | string | Yes | Between 3 and 50 characters · unique among users |
| `password` | string | No | Absent, keeps the current password; present, must have between 8 and 72 characters (at most 72 bytes in UTF-8), with at least one uppercase letter, one lowercase letter and one number |
| `role` | enum | Yes | `ADMIN` or `USER` |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd",
  "role": "USER"
}
```

> A password change revokes the user's outstanding JWT tokens.

**Response — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Errors:** `400` (validation / malformed identifier in the URL / username already registered) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (user not found) · `409` (concurrent registration with a duplicate username / a simultaneous request modified the record / demotion of the last administrator) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

<details>
<summary><code>DELETE /users/{id}</code> — Removes</summary>

> **URL:** `/users/{id}` \
> **Path:** `id` — UUID of the user. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<version>"` — requires the `ADMIN` role.

**Response — `204 No Content`** — no body.

**Errors:** `400` (malformed identifier in the URL) · `401` (missing / invalid token) · `403` (insufficient role) · `404` (user not found) · `409` (removal of the last administrator / a simultaneous request modified the record) · `412` (the record version changed since it was read) · `428` (missing `If-Match` header).

</details>

### Observability — `/actuator`
| Method | Route | Description | Access |
|--------|------|-----------|--------|
| GET | `/actuator/health` | Aggregate status + `liveness`/`readiness` probes | Public |
| GET | `/actuator/health/liveness` | Liveness probe (the application's internal state) | Public |
| GET | `/actuator/health/readiness` | Readiness probe (whether the application receives traffic) | Public |
| GET | `/actuator/info` | Build-info (version, artifact, build time) | Public |
| GET | `/actuator/prometheus` | Metrics in Prometheus format | ADMIN |
