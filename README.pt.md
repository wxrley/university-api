<p align="center">
  Language:
  <a href="README.md">English</a> |
  <a href="README.pt.md">Português</a>
</p>

# University API
A **University API** organiza o quadro de pessoas de uma universidade em recursos REST: **universidades** contêm
**departamentos**; departamentos reúnem **professores**, **funcionários** e **alunos**. A chefia de um departamento cabe
a um professor **ou** a um funcionário; um aluno carrega uma **carteirinha** e pode — ou não — ter um professor
**orientador**; funcionários associam-se tanto a professores quanto a alunos. Tudo — inclusive os **usuários** da
própria API — é servido em endpoints **CRUD paginados**, e a raiz da API leva direto ao **Swagger**, onde cada rota está
documentada e pronta para ser executada.

Nenhum dado chega ao banco sem atravessar **três barreiras**. Os campos da requisição são validados na entrada; depois,
os serviços verificam **unicidade** — e uma resposta de duplicidade aponta **todos** os campos repetidos de uma só vez,
não um novo a cada tentativa. Essa unicidade ignora fronteiras de categoria:
**CPF e e-mail institucional valem para o quadro inteiro**, então um funcionário não registra o CPF que já pertence a um
professor. E se duas requisições idênticas passam pelas verificações **no mesmo instante**, a última barreira decide: as
constraints do banco deixam uma gravar e devolvem **conflito** à outra — um registro concorrente nunca vira duplicata.

Antes de qualquer validação, toda string recebida é aparada de espaços em branco Unicode — inclusive o **NBSP**,
invisível a olho nu e à maioria das validações — e, se não sobrar nada, vira nulo. Enums perdoam acento, caixa e hífen,
e quando o texto não corresponde a valor nenhum, o erro devolve a lista do que é aceito. A exceção é a **senha**, que
atravessa intacta: espaço em senha é senha. E toda falha — validação, duplicidade, recurso ausente, concorrência,
autenticação — sai no **mesmo formato de resposta**: um contrato de erro único para a API inteira.

A autenticação é **stateless por JWT**, e o token carrega uma **versão de credencial**: trocar a senha invalida, na
hora, todo token emitido antes — inclusive um roubado. Qualquer usuário autenticado lê o quadro da universidade;
**só ADMIN escreve** — e os usuários da própria API, só ADMIN os lê. Cinco falhas de login seguidas
**trancam a conta por quinze minutos**, antes mesmo de as credenciais serem conferidas — e não existe sequência de
requisições, nem simultâneas, capaz de deixar o sistema sem administrador:
**excluir ou rebaixar o último ADMIN é recusado**.

Sob concorrência, cada registro tem **versão**, e o cliente a recebe ao buscar um deles: alterá-lo ou excluí-lo exige
devolvê-la. Quem salva sobre uma versão que outra pessoa já mudou é **recusado**, em vez de sobrescrever a edição alheia
em silêncio — resta recarregar o registro e refazer a alteração sobre o que está lá. Exclusões são resolvidas
**pelo próprio banco**: excluir um professor não é barrado pelos orientandos — eles ficam **sem orientador**, aguardando
reatribuição; excluir um aluno **leva a carteirinha junto**; excluir um participante de uma associação apaga
**apenas os vínculos dele**, nunca o outro lado.

Em produção, o schema não vem do ORM: as **migrations do Flyway** o constroem versão a versão, e o Hibernate apenas
**confere** se o banco corresponde às entidades. A stack sobe em **Docker Compose ou Kubernetes**, com probes de
liveness/readiness, métricas **Prometheus** e logs JSON em que cada linha traz o **ID da requisição** que a gerou.

## Stack de Tecnologias
**Linguagem / Plataforma**
- Java 25
- Spring Boot 4.1.0
- Maven Wrapper

**Web / API**
- Spring Web MVC
- springdoc-openapi 3.0.3
- Jackson 3.1.4
- Hibernate Validator 9.1.0

**Persistência**
- Spring Data JPA
- Hibernate ORM 7.4.1
- PostgreSQL 16
- Flyway 12.4.0
- H2 2.4.240

**Segurança**
- Spring Security
- JJWT 0.13.0
- BCrypt
- Caffeine 3.2.4

**Mapeamento**
- MapStruct 1.6.3

**Observabilidade**
- Spring Boot Actuator
- Micrometer 1.17.0
- Micrometer Tracing 1.7.0

**Testes**
- JUnit 6.0.3
- Mockito 5.23.0
- Testcontainers 2.0.5
- JaCoCo 0.8.15

**Infraestrutura**
- Docker
- Docker Compose
- Kubernetes
- Kustomize
- nginx

## Estrutura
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

## Relacionamentos
A tabela abaixo mostra como as **seis entidades do domínio** se relacionam entre si, com a cardinalidade de cada relação e o que acontece do outro lado **ao excluir** um dos participantes. A sétima entidade do modelo — o **usuário** da API — não participa de nenhuma relação: quem autentica não é professor, funcionário nem aluno.

| Relacionamento | Cardinalidade | Ao excluir |
|---|---|---|
| Universidade → Departamento | 1 → N | Bloqueado no banco (`409`) enquanto houver departamentos vinculados |
| Departamento → Professor / Funcionário | 1 → N | Bloqueado no banco (`409`) enquanto houver professores ou funcionários vinculados |
| Departamento → Aluno | 1 → N | Bloqueado no banco (`409`) enquanto houver alunos vinculados |
| Departamento → chefe (professor **ou** funcionário, opcional) | N → 0..1 | `SET NULL` — o departamento fica sem chefia |
| Professor → Aluno (orientador, opcional) | 0..1 → N | `SET NULL` — o aluno fica sem orientador, aguardando reatribuição |
| Aluno → Carteirinha | 1 → 0..1 | `CASCADE` — leva a carteirinha junto |
| Professor ↔ Funcionário (associação) | N ↔ N | `CASCADE` — apaga apenas os vínculos dele, nunca o outro lado |
| Aluno ↔ Funcionário (associação) | N ↔ N | `CASCADE` — apaga apenas os vínculos dele, nunca o outro lado |

## Instalação
**1.** Verifique se o **Java 25** e o **PostgreSQL** estão instalados em sua máquina — necessários para a [execução via Maven](#opção-1--via-maven) e para os testes (o PostgreSQL, apenas para a execução):
> Para confirmar, execute no terminal:
> ```bash
> java -version
> psql --version
> ```
> Caso não estejam instalados, baixe o [Java 25](https://www.oracle.com/java/technologies/downloads/#java25) ou [PostgreSQL](https://www.postgresql.org/download/).

> [!NOTE]
> **Maven não é necessário:** o projeto traz o **Maven Wrapper**. \
> Use sempre `./mvnw` no **Linux Ubuntu/macOS** ou `.\mvnw.cmd` no **Windows** — ele baixa e usa a versão correta do Maven automaticamente.

**2.** Verifique se o **Docker** e o **Docker Compose** estão instalados em sua máquina — necessários para a [execução via Docker Compose](#opção-2--via-docker-compose) e para os testes de integração:
> Para confirmar, execute no terminal:
> ```bash
> docker --version
> docker compose version
> ```
> Caso não estejam instalados, baixe o [Docker](https://www.docker.com/products/docker-desktop/).
> No Linux com o Docker Engine, adicione o seu usuário ao grupo `docker` — sem isso o daemon recusa a conexão:
> ```bash
> sudo usermod -aG docker $USER
> newgrp docker
> ```

**3.** Verifique se o **Minikube** e o **kubectl** estão instalados em sua máquina — necessários apenas para a [execução via Kubernetes](#opção-3--via-kubernetes-minikube):
> Para confirmar, execute no terminal:
> ```bash
> minikube version
> kubectl version --client
> ```
> Caso não estejam instalados, baixe o [Minikube](https://minikube.sigs.k8s.io/docs/start/) ou [kubectl](https://kubernetes.io/docs/tasks/tools/).

**4.** Baixe ou clone o repositório:
> ```bash
> git clone https://github.com/wxrley/university-api.git
> ```

## Configuração
A aplicação lê as configurações sensíveis de **variáveis de ambiente** e **não inicia sem elas**. As três formas de execução partem do mesmo arquivo `.env`.

**1.** Navegue até a raiz do projeto e crie o seu `.env` a partir do modelo versionado:
> No Linux e macOS:
> ```bash
> cp .env.example .env
> ```
> No Windows (PowerShell):
> ```powershell
> Copy-Item .env.example .env
> ```
> O comando sobrescreve um `.env` já existente.

**2.** Abra o `.env` e preencha os valores:

| Variável | Obrigatória | Descrição |
|----------|:-----------:|-----------|
| `DB_NAME` | Sim | Nome do banco PostgreSQL. |
| `DB_USERNAME` | Sim | Usuário do banco. |
| `DB_PASSWORD` | Sim | Senha do banco. |
| `JWT_SECRET` | Sim | Segredo de assinatura dos tokens JWT (**mínimo 256 bits**). |
| `JWT_EXPIRATION` | Sim | Validade do token, em **milissegundos** (ex.: `86400000` = 24 h). |
| `ADMIN_PASSWORD` | Sim | Senha do admin criado no primeiro boot (**sem valor padrão**). Entre 8 e 72 caracteres (no máximo 72 bytes em UTF-8), com ao menos uma letra maiúscula, uma minúscula e um número. |
| `ADMIN_USERNAME` | — | Usuário do admin (padrão: `admin`). |

> [!TIP]
> Gere um `JWT_SECRET` forte (256 bits):
>
> No Linux e macOS:
> ```bash
> openssl rand -base64 32
> ```
> No Windows (PowerShell):
> ```powershell
> $b = [byte[]]::new(32); [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
> ```

> [!IMPORTANT]
> Sem as variáveis **obrigatórias**, a aplicação não inicia (os placeholders `${...}` não são resolvidos). \
> No **Docker Compose**, a falta de qualquer variável obrigatória aborta o `docker compose up` com uma mensagem explícita. \
> A **execução local**, o **Docker Compose** e o **Kubernetes** leem o `.env` automaticamente.

## Execução
A aplicação pode ser executada de **três formas**. Nenhuma opção utiliza banco de dados embutido — todas usam **PostgreSQL**.

> [!TIP]
> O projeto utiliza o **Swagger (OpenAPI)** para visualizar e executar todos os endpoints diretamente pelo navegador.

> [!WARNING]
> Cada modo tem o **seu próprio** PostgreSQL, todos independentes — o local nativo em `5432`, o do Docker em `5433` e o do Kubernetes isolado no cluster. **Nenhum dado é compartilhado entre eles** (só o `.env`), e como ficam em portas distintas os bancos **podem rodar ao mesmo tempo** — útil para [inspecioná-los lado a lado](#visualizar-o-banco). \
> O que ainda conflita é a **porta `8080`** da API, servida pelas três opções: rode **uma aplicação por vez** e, antes de alternar, encerre a que estiver em execução (o último passo de cada opção indica como).

### Opção 1 — Via Maven
Executa a aplicação diretamente na máquina, no perfil `local`, com um PostgreSQL local e dedicado em `localhost:5432` (instalação nativa, à parte). O **Hibernate** recria o schema a cada boot (`ddl-auto=create`), portanto os dados locais são descartáveis.

**1.** Inicie o PostgreSQL local e crie o banco **uma única vez**:
> Inicie o serviço:
>
> No Linux:
> ```bash
> sudo systemctl start postgresql
> ```
> No macOS (Homebrew):
> ```bash
> brew services start postgresql@<versão>
> ```
> No Windows (PowerShell, como Administrador):
> ```powershell
> Start-Service postgresql*
> ```
> No Linux, o papel `postgres` vem sem senha e a conexão local é `peer` — defina a senha pelo usuário do sistema, sem ela nada conecta por TCP, nem a aplicação nem um cliente gráfico:
> ```bash
> sudo -u postgres psql -c "ALTER USER postgres PASSWORD 'sua_senha';"
> ```
> Crie o banco, pelo `psql` ou por qualquer cliente PostgreSQL:
> ```sql
> CREATE DATABASE university;
> ```
> O nome do banco deve corresponder a `DB_NAME`; o usuário e a senha, a `DB_USERNAME`/`DB_PASSWORD` do `.env`. \
> O cliente abre com `sudo -u postgres psql` no Linux, `psql postgres` no macOS com Homebrew e `psql -U postgres` no Windows. \
> O superusuário é `postgres` no Linux e no Windows, e o seu próprio usuário do sistema no macOS com Homebrew. \
> No Windows, a senha do `postgres` é a definida na instalação. \
> Para um `DB_USERNAME` diferente de `postgres`, crie o usuário e dê a ele a posse do banco — desde o PostgreSQL 15 o schema `public` pertence ao dono do banco, e o `GRANT ALL PRIVILEGES` não basta:
> ```sql
> CREATE USER <DB_USERNAME> WITH PASSWORD '<DB_PASSWORD>';
> ALTER DATABASE university OWNER TO <DB_USERNAME>;
> ```

**2.** Navegue até a raiz do projeto e execute o comando para iniciar a aplicação:
> ```bash
> ./mvnw spring-boot:run
> ```
> O console exibe o log do Spring indicando que o servidor subiu.

**3.** Acesse a documentação: http://localhost:8080/swagger-ui/index.html

**4.** Encerre a execução:
> Pressione `ctrl+c` no terminal da aplicação. \
> Para parar o serviço do PostgreSQL, execute o comando de início com `stop` no lugar de `start`.

### Opção 2 — Via Docker Compose
Sobe a aplicação e o PostgreSQL em contêineres, no perfil `container`, com um **nginx** à frente da aplicação aplicando rate-limit por IP na borda. O banco é criado no primeiro boot do volume e o **Flyway** aplica as migrations.

**1.** Navegue até a raiz do projeto e suba a stack:
> Sobe em primeiro plano, com os logs no terminal:
> ```bash
> docker compose up
> ```
> Para subir em segundo plano (detached):
> ```bash
> docker compose up -d
> ```

**2.** Confirme que os três contêineres estão `Up`:
> ```bash
> docker compose ps
> ```

**3.** Acesse a documentação: http://localhost:8080/swagger-ui/index.html

**4.** Acompanhe os logs da aplicação em tempo real (formato JSON ECS):
> ```bash
> docker compose logs -f app
> ```
> O comando permanece em primeiro plano — mantenha o terminal aberto.

**5.** Encerre a execução:
> Os dados do banco são preservados no volume:
> ```bash
> docker compose down
> ```
> Para encerrar e **apagar** os dados do banco:
> ```bash
> docker compose down -v
> ```
> Para encerrar apenas a aplicação e o nginx, mantendo o banco em execução — por exemplo, para [inspecioná-lo](#visualizar-o-banco) ou liberar a porta `8080`:
> ```bash
> docker compose stop app nginx
> ```

> [!TIP]
> **Subida limpa** — se a aplicação reiniciar em loop (`UnknownHostException: postgres`), um contêiner órfão permaneceu de uma execução anterior. Recrie a stack do zero:
> ```bash
> docker compose down --remove-orphans
> docker compose up -d
> ```
> O primeiro comando remove os contêineres, a rede e os órfãos; o segundo sobe a stack do zero.

### Opção 3 — Via Kubernetes (Minikube)
Sobe a aplicação e o PostgreSQL como pods em um cluster local Minikube, no perfil `container`, com o **ingress-nginx** à frente da aplicação aplicando rate-limit por IP na borda. O banco é criado no primeiro boot do PVC e o **Flyway** aplica as migrations.

**1.** Suba o cluster local:
> ```bash
> minikube start
> ```

**2.** Navegue até a raiz do projeto e construa a imagem dentro do Docker do Minikube (a aplicação usa `imagePullPolicy: Never`):
> No Linux e macOS:
> ```bash
> eval $(minikube docker-env)
> docker build -t university-api:latest .
> ```
> No Windows (PowerShell):
> ```powershell
> minikube docker-env | Invoke-Expression
> docker build -t university-api:latest .
> ```

**3.** Aplique tudo com o Kustomize — ele gera o Secret (a partir do `.env`) e o ConfigMap, e cria os recursos:
> ```bash
> kubectl apply -k .
> ```

**4.** Confirme que os dois pods estão `Running` e prontos (`1/1` na coluna `READY`):
> ```bash
> kubectl get pods -n university-api
> ```

**5.** Exponha a API:
> **Via port-forward** — a API sobe em `http://localhost:8080`. O `port-forward` permanece em primeiro plano — mantenha o terminal aberto:
> ```bash
> kubectl port-forward -n university-api svc/university-api-service 8080:8080
> ```
> O túnel passa pelo API server e não sofre o rate-limit na borda — o acesso fica restrito à máquina local.
>
> **Via Ingress** — a API sobe em `http://university-api.local`, com rate-limit por IP na borda. Os dois Ingress já foram aplicados no passo 3 — resta habilitar o controller, mapear o host e aplicar o patch do `429`:
>
> No Linux e macOS:
> ```bash
> minikube addons enable ingress
> echo "$(minikube ip) university-api.local" | sudo tee -a /etc/hosts
> ```
> No Windows (PowerShell, como Administrador):
> ```powershell
> minikube addons enable ingress
> Add-Content -Path "$env:windir\System32\drivers\etc\hosts" -Value "$(minikube ip) university-api.local"
> ```
> No macOS e no Windows com **Docker Desktop**, o IP de `minikube ip` não é alcançável do host: deixe `minikube tunnel` rodando em outro terminal e mapeie `127.0.0.1` no lugar dele.
>
> Ajuste o código de resposta do rate-limit — o controller responde `503` por padrão; o patch versionado alinha a borda ao `429` da API:
> ```bash
> kubectl -n ingress-nginx patch configmap ingress-nginx-controller --type merge --patch-file k8s/ingress-nginx-controller-patch.yaml
> ```
> Reabilitar o addon recria o ConfigMap do zero — nesse caso, reaplique o patch.

**6.** Acesse a documentação:
> **Via port-forward** — http://localhost:8080/swagger-ui/index.html
>
> **Via Ingress** — http://university-api.local/swagger-ui/index.html

**7.** Acompanhe os logs da aplicação em tempo real (formato JSON ECS):
> ```bash
> kubectl logs -f deploy/university-api -n university-api
> ```
> O comando permanece em primeiro plano — mantenha o terminal aberto.

**8.** Encerre a execução:
> Remove todos os recursos (aplicação + PostgreSQL) e **apaga** os dados do banco:
> ```bash
> kubectl delete namespace university-api
> ```
> Para parar o cluster preservando o estado:
> ```bash
> minikube stop
> ```

### Visualizar o banco
Cada modo expõe o seu PostgreSQL em uma porta distinta do host, o que permite abrir os três ao mesmo tempo em qualquer cliente PostgreSQL, cada um em uma conexão. Todas as conexões usam o mesmo `DB_NAME`/`DB_USERNAME`/`DB_PASSWORD` do `.env`:

| Modo | Host | Porta | Como |
|------|------|:-----:|------|
| Maven | `localhost` | `5432` | Porta padrão da instalação nativa. |
| Docker Compose | `localhost` | `5433` | Publicada pelo compose, com a stack em execução. |
| Kubernetes (Minikube) | `localhost` | `5434` | Aberta pelo túnel `port-forward` abaixo. |

Para o Kubernetes, abra o túnel antes de conectar e mantenha o terminal aberto:
> ```bash
> kubectl port-forward -n university-api svc/postgres 5434:5432
> ```
> No mapeamento `5434:5432`, a esquerda é a porta **local** do túnel; a direita, a porta em que o Postgres escuta **dentro do cluster**. \
> O `5434` evita colisão com o PostgreSQL nativo (`5432`) e o do Docker (`5433`). \
> O túnel passa pelo API server e não sofre a NetworkPolicy — o acesso fica restrito à máquina local.

## Testes
O projeto tem **quatro camadas de teste** identificadas por sufixo: três rápidas e a de integração (`*IT`), em um PostgreSQL real.

| Sufixo | O que testa | Roda em |
|--------|-------------|---------|
| `*ServiceTest` | Regra de negócio, em unidade (Mockito, repositórios mockados) | JVM (sem banco) |
| `*RepositoryTest` | Mapeamento e queries JPA, em slice | H2 em memória |
| `*ControllerTest` | Camada web/MVC, em slice (segurança mockada) | JVM (sem banco) |
| `*IT` | Fluxo completo de integração | PostgreSQL real (Testcontainers) |

**1.** Execute os testes rápidos — unitários + de slice (Surefire):
> ```bash
> ./mvnw test
> ```
> Não roda os `*IT`. \
> Gera o relatório de cobertura **JaCoCo** em `target/site/jacoco/index.html`.

**2.** Execute a suíte completa — inclui os testes de integração `*IT` (Failsafe):
> ```bash
> ./mvnw verify
> ```
> Exige um **daemon do Docker** em execução — o Testcontainers sobe um PostgreSQL real para os `*IT`.

**3.** Execute um alvo específico:
> Uma camada inteira:
> ```bash
> ./mvnw test -Dtest="*ServiceTest"
> ```
> Uma classe:
> ```bash
> ./mvnw test -Dtest=StudentServiceTest
> ```
> Um único método:
> ```bash
> ./mvnw test -Dtest=StudentServiceTest#create_ShouldReturnResponseDTO_WhenDataIsValid
> ```
> Um teste de integração específico (o Failsafe usa `-Dit.test`):
> ```bash
> ./mvnw verify -Dit.test=DatabaseBehaviorIT
> ```

## Endpoints
Base URL local: `http://localhost:8080`. A documentação **interativa** (schemas + *try it out*) fica no **Swagger UI** — as tabelas abaixo são a referência rápida.

**Autenticação:** exceto as rotas marcadas como `Público`, **toda** requisição exige um token JWT no header `Authorization: Bearer <token>`. Obtenha o token em `POST /auth/login` e envie-o nas demais chamadas. Papéis: `USER` e `ADMIN`.

**Convenções:**
- **Listagens** — paginadas: `?page=0&size=20&sort=campo,asc` (size máximo: 100). Sem `sort`, a ordenação é por `name` — por `cardNumber` nas carteirinhas e por `username` nos usuários; em qualquer caso o `id` entra como critério final de desempate, para que registros empatados não se repitam em uma página nem desapareçam de outra.
- **Escrita condicional** — `PUT` e `DELETE` exigem o header `If-Match` com o `ETag` da leitura: busque o registro, guarde o `ETag` da resposta e envie-o de volta. Sem o header, a escrita é recusada com `428`; sobre uma versão que já mudou, com `412`. O `ETag` vem da busca por ID e da criação — listagens e a resposta do `PUT` não o devolvem (o corpo devolvido não é cópia do que foi enviado), então uma segunda edição em sequência exige reler o registro.
- **Normalização** — `acronym` e `cardNumber` são normalizados para maiúsculas; `username` e e-mails, para minúsculas.
- **Acesso** — `Público`: sem token · `USER · ADMIN`: qualquer autenticado · `ADMIN`: somente administrador.
- **Erros** — `400` (validação / identificador malformado na URL / propriedade de `sort` inválida), `401` (sem token / inválido), `403` (papel insuficiente), `404` (não encontrado), `409` (duplicidade / concorrência / dependências), `412` (versão do registro mudou desde a leitura), `428` (header `If-Match` ausente), `429` (excesso de tentativas de login / rate-limit por IP na borda).
- **Headers de erro** — o `401` acompanha `WWW-Authenticate: Bearer`; o `429` do bloqueio de login acompanha `Retry-After` com os segundos restantes.
- **Formato do erro** — toda falha respondida pela API sai como um *problem detail* em `application/problem+json`: `title` diz o tipo do problema, `detail` diz o que houve nesta ocorrência, `instance` traz a rota, `errors` (só nas falhas de validação) lista cada campo recusado e o motivo, e o `traceId` é o mesmo identificador que carimba as linhas de log daquela requisição — informá-lo é o que permite localizá-la sem procurar por horário. A exceção é o `429` do rate-limit por IP: a requisição é recusada na borda, antes de chegar na API, e a resposta é a página de erro do nginx.

### Autenticação — `/auth`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| POST | `/auth/register` | Auto-registro de um novo usuário (papel `USER`) | Público |
| POST | `/auth/login` | Autentica e retorna o token JWT | Público |

<details>
<summary><code>POST /auth/register</code> — Auto-registro de um novo usuário (papel <code>USER</code>)</summary>

> **URL:** `/auth/register` \
> **Headers:** `Content-Type: application/json` — rota pública, não exige token.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `username` | string | Sim | Entre 3 e 50 caracteres · único entre usuários |
| `password` | string | Sim | Entre 8 e 72 caracteres (no máximo 72 bytes em UTF-8), com ao menos uma letra maiúscula, uma minúscula e um número |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd"
}
```

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Erros:** `400` (validação / username já registrado) · `409` (registro concorrente com username duplicado).

</details>

<details>
<summary><code>POST /auth/login</code> — Autentica e retorna o token JWT</summary>

> **URL:** `/auth/login` \
> **Headers:** `Content-Type: application/json` — rota pública, não exige token.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `username` | string | Sim | Entre 3 e 50 caracteres |
| `password` | string | Sim | — |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd"
}
```

**Resposta — `200 OK`:**

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.payload.signature",
  "type": "Bearer",
  "username": "john.smith",
  "role": "USER"
}
```

O contador de falhas vive na memória de cada instância da aplicação: com mais de uma réplica em execução, o limite de 5 tentativas passa a valer por réplica.

**Erros:** `400` (validação) · `401` (credenciais inválidas) · `429` (conta temporariamente bloqueada após 5 falhas — header `Retry-After` com os segundos restantes).

</details>

### Universidades — `/universities`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/universities` | Lista universidades | USER · ADMIN |
| GET | `/universities/{id}` | Busca por ID | USER · ADMIN |
| POST | `/universities` | Cria | ADMIN |
| PUT | `/universities/{id}` | Atualiza | ADMIN |
| DELETE | `/universities/{id}` | Remove | ADMIN |

<details>
<summary><code>GET /universities</code> — Lista universidades</summary>

> **URL:** `/universities?page=0&size=20&sort=name,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido).

</details>

<details>
<summary><code>GET /universities/{id}</code> — Busca por ID</summary>

> **URL:** `/universities/{id}` \
> **Path:** `id` — UUID da universidade. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (universidade não encontrada).

</details>

<details>
<summary><code>POST /universities</code> — Cria</summary>

> **URL:** `/universities` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `acronym` | string | Sim | Até 10 caracteres · única entre universidades |
| `universityType` | enum | Sim | `PUBLIC` ou `PRIVATE` |

```json
{
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC"
}
```

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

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

**Erros:** `400` (validação / sigla já registrada) · `401` (sem token / inválido) · `403` (papel insuficiente) · `409` (registro concorrente com sigla duplicada).

</details>

<details>
<summary><code>PUT /universities/{id}</code> — Atualiza</summary>

> **URL:** `/universities/{id}` \
> **Path:** `id` — UUID da universidade. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `acronym` | string | Sim | Até 10 caracteres · única entre universidades |
| `universityType` | enum | Sim | `PUBLIC` ou `PRIVATE` |

```json
{
  "name": "University of California",
  "acronym": "UC",
  "universityType": "PUBLIC"
}
```

**Resposta — `200 OK`:**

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

**Erros:** `400` (validação / identificador malformado na URL / sigla já registrada) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (universidade não encontrada) · `409` (registro concorrente com sigla duplicada / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /universities/{id}</code> — Remove</summary>

> **URL:** `/universities/{id}` \
> **Path:** `id` — UUID da universidade. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (universidade não encontrada) · `409` (a universidade possui departamentos e não pode ser removida / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

### Departamentos — `/departments`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/departments` | Lista departamentos | USER · ADMIN |
| GET | `/departments/by-university/{universityId}` | Lista os de uma universidade | USER · ADMIN |
| GET | `/departments/{id}` | Busca por ID | USER · ADMIN |
| POST | `/departments` | Cria | ADMIN |
| PUT | `/departments/{id}` | Atualiza | ADMIN |
| DELETE | `/departments/{id}` | Remove | ADMIN |

<details>
<summary><code>GET /departments</code> — Lista departamentos</summary>

> **URL:** `/departments?page=0&size=20&sort=name,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

> `headId`, `headName` e `headType` ficam nulos quando o departamento não possui chefe.

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido).

</details>

<details>
<summary><code>GET /departments/by-university/{universityId}</code> — Lista os de uma universidade</summary>

> **URL:** `/departments/by-university/{universityId}?page=0&size=20&sort=name,asc` \
> **Path:** `universityId` — UUID da universidade. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

> `headId`, `headName` e `headType` ficam nulos quando o departamento não possui chefe.

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (universidade não encontrada).

</details>

<details>
<summary><code>GET /departments/{id}</code> — Busca por ID</summary>

> **URL:** `/departments/{id}` \
> **Path:** `id` — UUID do departamento. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

> `headId`, `headName` e `headType` ficam nulos quando o departamento não possui chefe.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (departamento não encontrado).

</details>

<details>
<summary><code>POST /departments</code> — Cria</summary>

> **URL:** `/departments` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `acronym` | string | Sim | Até 10 caracteres · única entre departamentos |
| `academicUnit` | string | Não | Até 100 caracteres |
| `headId` | UUID | Não | Chefe — deve referenciar um professor ou funcionário existente |
| `contactEmail` | string | Não | E-mail válido · até 100 caracteres · único entre departamentos |
| `phone` | string | Não | Até 20 caracteres |
| `location` | string | Não | Até 150 caracteres |
| `universityId` | UUID | Sim | Deve referenciar uma universidade existente |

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

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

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

> `headId`, `headName` e `headType` ficam nulos quando o departamento não possui chefe.

**Erros:** `400` (validação / sigla ou e-mail de contato já registrados) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (universidade ou chefe referenciados não encontrados) · `409` (registro concorrente com valor único duplicado).

</details>

<details>
<summary><code>PUT /departments/{id}</code> — Atualiza</summary>

> **URL:** `/departments/{id}` \
> **Path:** `id` — UUID do departamento. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `acronym` | string | Sim | Até 10 caracteres · única entre departamentos |
| `academicUnit` | string | Não | Até 100 caracteres |
| `headId` | UUID | Não | Chefe — deve referenciar um professor ou funcionário existente |
| `contactEmail` | string | Não | E-mail válido · até 100 caracteres · único entre departamentos |
| `phone` | string | Não | Até 20 caracteres |
| `location` | string | Não | Até 150 caracteres |
| `universityId` | UUID | Sim | Deve referenciar uma universidade existente |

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

**Resposta — `200 OK`:**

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

> `headId`, `headName` e `headType` ficam nulos quando o departamento não possui chefe.

**Erros:** `400` (validação / identificador malformado na URL / sigla ou e-mail de contato já registrados) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (departamento, universidade ou chefe não encontrados) · `409` (registro concorrente com valor único duplicado / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /departments/{id}</code> — Remove</summary>

> **URL:** `/departments/{id}` \
> **Path:** `id` — UUID do departamento. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (departamento não encontrado) · `409` (o departamento possui dependentes — professores, funcionários ou alunos — e não pode ser removido / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

### Professores — `/teachers`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/teachers` | Lista professores | USER · ADMIN |
| GET | `/teachers/by-department/{departmentId}` | Lista os de um departamento | USER · ADMIN |
| GET | `/teachers/{id}` | Busca por ID | USER · ADMIN |
| GET | `/teachers/{teacherId}/employees` | Lista funcionários associados ao professor | USER · ADMIN |
| POST | `/teachers` | Cria | ADMIN |
| PUT | `/teachers/{id}` | Atualiza | ADMIN |
| DELETE | `/teachers/{id}` | Remove | ADMIN |

<details>
<summary><code>GET /teachers</code> — Lista professores</summary>

> **URL:** `/teachers?page=0&size=20&sort=name,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido).

</details>

<details>
<summary><code>GET /teachers/by-department/{departmentId}</code> — Lista os de um departamento</summary>

> **URL:** `/teachers/by-department/{departmentId}?page=0&size=20&sort=name,asc` \
> **Path:** `departmentId` — UUID do departamento. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (departamento não encontrado).

</details>

<details>
<summary><code>GET /teachers/{id}</code> — Busca por ID</summary>

> **URL:** `/teachers/{id}` \
> **Path:** `id` — UUID do professor. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (professor não encontrado).

</details>

<details>
<summary><code>GET /teachers/{teacherId}/employees</code> — Lista funcionários associados ao professor</summary>

> **URL:** `/teachers/{teacherId}/employees?page=0&size=20&sort=name,asc` \
> **Path:** `teacherId` — UUID do professor. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (professor não encontrado).

</details>

<details>
<summary><code>POST /teachers</code> — Cria</summary>

> **URL:** `/teachers` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `documentNumber` | string | Sim | CPF válido com exatamente 11 dígitos · único entre todo o quadro (professores e funcionários) |
| `institutionalEmail` | string | Sim | E-mail válido · até 100 caracteres · único entre todo o quadro (professores e funcionários) |
| `phone` | string | Não | Até 20 caracteres |
| `academicDegree` | enum | Sim | `BACHELOR`, `SPECIALIZATION`, `MASTER`, `DOCTORATE` ou `POSTDOCTORATE` |
| `workArea` | string | Não | Até 100 caracteres |
| `workSchedule` | enum | Sim | `TWENTY_HOURS`, `FORTY_HOURS` ou `EXCLUSIVE_DEDICATION` |
| `departmentId` | UUID | Sim | Deve referenciar um departamento existente |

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

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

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

**Erros:** `400` (validação / CPF ou e-mail institucional já registrados no quadro) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (departamento referenciado não encontrado) · `409` (registro concorrente com valor único duplicado).

</details>

<details>
<summary><code>PUT /teachers/{id}</code> — Atualiza</summary>

> **URL:** `/teachers/{id}` \
> **Path:** `id` — UUID do professor. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `documentNumber` | string | Sim | CPF válido com exatamente 11 dígitos · único entre todo o quadro (professores e funcionários) |
| `institutionalEmail` | string | Sim | E-mail válido · até 100 caracteres · único entre todo o quadro (professores e funcionários) |
| `phone` | string | Não | Até 20 caracteres |
| `academicDegree` | enum | Sim | `BACHELOR`, `SPECIALIZATION`, `MASTER`, `DOCTORATE` ou `POSTDOCTORATE` |
| `workArea` | string | Não | Até 100 caracteres |
| `workSchedule` | enum | Sim | `TWENTY_HOURS`, `FORTY_HOURS` ou `EXCLUSIVE_DEDICATION` |
| `departmentId` | UUID | Sim | Deve referenciar um departamento existente |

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

**Resposta — `200 OK`:**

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

**Erros:** `400` (validação / identificador malformado na URL / CPF ou e-mail institucional já registrados no quadro) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (professor ou departamento não encontrados) · `409` (registro concorrente com valor único duplicado / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /teachers/{id}</code> — Remove</summary>

> **URL:** `/teachers/{id}` \
> **Path:** `id` — UUID do professor. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

> A exclusão não é bloqueada por vínculos: os alunos orientados ficam sem orientador, o departamento chefiado por ele fica sem chefia e as associações com funcionários são removidas.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (professor não encontrado) · `409` (requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

### Funcionários — `/employees`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/employees` | Lista funcionários | USER · ADMIN |
| GET | `/employees/by-department/{departmentId}` | Lista os de um departamento | USER · ADMIN |
| GET | `/employees/{id}` | Busca por ID | USER · ADMIN |
| GET | `/employees/{employeeId}/teachers` | Lista professores associados ao funcionário | USER · ADMIN |
| GET | `/employees/{employeeId}/students` | Lista alunos associados ao funcionário | USER · ADMIN |
| POST | `/employees` | Cria | ADMIN |
| PUT | `/employees/{id}` | Atualiza | ADMIN |
| DELETE | `/employees/{id}` | Remove | ADMIN |
| POST | `/employees/{employeeId}/teachers/{teacherId}` | Associa um professor ao funcionário | ADMIN |
| DELETE | `/employees/{employeeId}/teachers/{teacherId}` | Desassocia o professor | ADMIN |
| POST | `/employees/{employeeId}/students/{studentId}` | Associa um aluno ao funcionário | ADMIN |
| DELETE | `/employees/{employeeId}/students/{studentId}` | Desassocia o aluno | ADMIN |

<details>
<summary><code>GET /employees</code> — Lista funcionários</summary>

> **URL:** `/employees?page=0&size=20&sort=name,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido).

</details>

<details>
<summary><code>GET /employees/by-department/{departmentId}</code> — Lista os de um departamento</summary>

> **URL:** `/employees/by-department/{departmentId}?page=0&size=20&sort=name,asc` \
> **Path:** `departmentId` — UUID do departamento. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (departamento não encontrado).

</details>

<details>
<summary><code>GET /employees/{id}</code> — Busca por ID</summary>

> **URL:** `/employees/{id}` \
> **Path:** `id` — UUID do funcionário. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (funcionário não encontrado).

</details>

<details>
<summary><code>GET /employees/{employeeId}/teachers</code> — Lista professores associados ao funcionário</summary>

> **URL:** `/employees/{employeeId}/teachers?page=0&size=20&sort=name,asc` \
> **Path:** `employeeId` — UUID do funcionário. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (funcionário não encontrado).

</details>

<details>
<summary><code>GET /employees/{employeeId}/students</code> — Lista alunos associados ao funcionário</summary>

> **URL:** `/employees/{employeeId}/students?page=0&size=20&sort=name,asc` \
> **Path:** `employeeId` — UUID do funcionário. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

> `teacherId` e `teacherName` ficam nulos quando o aluno não possui orientador.

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (funcionário não encontrado).

</details>

<details>
<summary><code>POST /employees</code> — Cria</summary>

> **URL:** `/employees` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `documentNumber` | string | Sim | CPF válido com exatamente 11 dígitos · único entre todo o quadro (professores e funcionários) |
| `institutionalEmail` | string | Sim | E-mail válido · até 100 caracteres · único entre todo o quadro (professores e funcionários) |
| `phone` | string | Não | Até 20 caracteres |
| `position` | enum | Sim | Cargo — um dos valores listados abaixo da tabela |
| `contractType` | enum | Sim | `PERMANENT`, `STATUTORY`, `OUTSOURCED` ou `SCHOLARSHIP_HOLDER` |
| `departmentId` | UUID | Sim | Deve referenciar um departamento existente |

Valores válidos de `position`: `SIGN_LANGUAGE_INTERPRETER` · `ACCESSIBILITY_ASSISTANT` · `BRAILLE_READER` · `EDUCATIONAL_PSYCHOLOGIST` · `EDUCATIONAL_COUNSELOR` · `SOCIAL_WORKER` · `PEDAGOGUE` · `LABORATORY_TECHNICIAN` · `LABORATORY_ASSISTANT` · `LIBRARIAN` · `LIBRARY_ASSISTANT` · `ACADEMIC_SECRETARY` · `SECRETARIAL_ASSISTANT` · `IT_ANALYST` · `IT_TECHNICIAN` · `IT_COORDINATOR` · `HR_ANALYST` · `HR_ASSISTANT` · `HR_COORDINATOR` · `FINANCIAL_ANALYST` · `FINANCIAL_ASSISTANT` · `FINANCIAL_COORDINATOR` · `ADMINISTRATIVE_TECHNICIAN` · `ADMINISTRATIVE_ASSISTANT` · `ADMINISTRATIVE_ANALYST` · `ADMINISTRATIVE_COORDINATOR` · `ADMINISTRATIVE_MANAGER` · `MAINTENANCE_TECHNICIAN` · `CLEANING_SUPERVISOR` · `SECURITY_GUARD`.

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

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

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

**Erros:** `400` (validação / CPF ou e-mail institucional já registrados no quadro) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (departamento referenciado não encontrado) · `409` (registro concorrente com valor único duplicado).

</details>

<details>
<summary><code>PUT /employees/{id}</code> — Atualiza</summary>

> **URL:** `/employees/{id}` \
> **Path:** `id` — UUID do funcionário. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `documentNumber` | string | Sim | CPF válido com exatamente 11 dígitos · único entre todo o quadro (professores e funcionários) |
| `institutionalEmail` | string | Sim | E-mail válido · até 100 caracteres · único entre todo o quadro (professores e funcionários) |
| `phone` | string | Não | Até 20 caracteres |
| `position` | enum | Sim | Cargo — um dos valores listados abaixo da tabela |
| `contractType` | enum | Sim | `PERMANENT`, `STATUTORY`, `OUTSOURCED` ou `SCHOLARSHIP_HOLDER` |
| `departmentId` | UUID | Sim | Deve referenciar um departamento existente |

Valores válidos de `position`: `SIGN_LANGUAGE_INTERPRETER` · `ACCESSIBILITY_ASSISTANT` · `BRAILLE_READER` · `EDUCATIONAL_PSYCHOLOGIST` · `EDUCATIONAL_COUNSELOR` · `SOCIAL_WORKER` · `PEDAGOGUE` · `LABORATORY_TECHNICIAN` · `LABORATORY_ASSISTANT` · `LIBRARIAN` · `LIBRARY_ASSISTANT` · `ACADEMIC_SECRETARY` · `SECRETARIAL_ASSISTANT` · `IT_ANALYST` · `IT_TECHNICIAN` · `IT_COORDINATOR` · `HR_ANALYST` · `HR_ASSISTANT` · `HR_COORDINATOR` · `FINANCIAL_ANALYST` · `FINANCIAL_ASSISTANT` · `FINANCIAL_COORDINATOR` · `ADMINISTRATIVE_TECHNICIAN` · `ADMINISTRATIVE_ASSISTANT` · `ADMINISTRATIVE_ANALYST` · `ADMINISTRATIVE_COORDINATOR` · `ADMINISTRATIVE_MANAGER` · `MAINTENANCE_TECHNICIAN` · `CLEANING_SUPERVISOR` · `SECURITY_GUARD`.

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

**Resposta — `200 OK`:**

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

**Erros:** `400` (validação / identificador malformado na URL / CPF ou e-mail institucional já registrados no quadro) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (funcionário ou departamento não encontrados) · `409` (registro concorrente com valor único duplicado / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /employees/{id}</code> — Remove</summary>

> **URL:** `/employees/{id}` \
> **Path:** `id` — UUID do funcionário. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

> A exclusão não é bloqueada por vínculos: o departamento chefiado por ele fica sem chefia e as associações com professores e alunos são removidas.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (funcionário não encontrado) · `409` (requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>POST /employees/{employeeId}/teachers/{teacherId}</code> — Associa um professor ao funcionário</summary>

> **URL:** `/employees/{employeeId}/teachers/{teacherId}` \
> **Path:** `employeeId` — UUID do funcionário · `teacherId` — UUID do professor. \
> **Headers:** `Authorization: Bearer <token>` — requer papel `ADMIN`.

Sem corpo de requisição — os dois IDs são informados na URL.

**Resposta — `204 No Content`** — sem corpo.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (funcionário ou professor não encontrados) · `409` (a associação já existe).

</details>

<details>
<summary><code>DELETE /employees/{employeeId}/teachers/{teacherId}</code> — Desassocia o professor</summary>

> **URL:** `/employees/{employeeId}/teachers/{teacherId}` \
> **Path:** `employeeId` — UUID do funcionário · `teacherId` — UUID do professor. \
> **Headers:** `Authorization: Bearer <token>` — requer papel `ADMIN`.

Sem corpo de requisição — os dois IDs são informados na URL.

**Resposta — `204 No Content`** — sem corpo.

Duas desassociações simultâneas do mesmo par respondem `204` às duas: a segunda não encontra mais o vínculo para apagar e não trata isso como erro — ao contrário da associação, em que a segunda recebe `409`.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (funcionário, professor ou associação não encontrados).

</details>

<details>
<summary><code>POST /employees/{employeeId}/students/{studentId}</code> — Associa um aluno ao funcionário</summary>

> **URL:** `/employees/{employeeId}/students/{studentId}` \
> **Path:** `employeeId` — UUID do funcionário · `studentId` — UUID do aluno. \
> **Headers:** `Authorization: Bearer <token>` — requer papel `ADMIN`.

Sem corpo de requisição — os dois IDs são informados na URL.

**Resposta — `204 No Content`** — sem corpo.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (funcionário ou aluno não encontrados) · `409` (a associação já existe).

</details>

<details>
<summary><code>DELETE /employees/{employeeId}/students/{studentId}</code> — Desassocia o aluno</summary>

> **URL:** `/employees/{employeeId}/students/{studentId}` \
> **Path:** `employeeId` — UUID do funcionário · `studentId` — UUID do aluno. \
> **Headers:** `Authorization: Bearer <token>` — requer papel `ADMIN`.

Sem corpo de requisição — os dois IDs são informados na URL.

**Resposta — `204 No Content`** — sem corpo.

Duas desassociações simultâneas do mesmo par respondem `204` às duas: a segunda não encontra mais o vínculo para apagar e não trata isso como erro — ao contrário da associação, em que a segunda recebe `409`.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (funcionário, aluno ou associação não encontrados).

</details>

### Alunos — `/students`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/students` | Lista alunos | USER · ADMIN |
| GET | `/students/by-department/{departmentId}` | Lista os de um departamento | USER · ADMIN |
| GET | `/students/by-teacher/{teacherId}` | Lista os orientados por um professor | USER · ADMIN |
| GET | `/students/{id}` | Busca por ID | USER · ADMIN |
| GET | `/students/{studentId}/employees` | Lista funcionários associados ao aluno | USER · ADMIN |
| POST | `/students` | Cria | ADMIN |
| PUT | `/students/{id}` | Atualiza | ADMIN |
| DELETE | `/students/{id}` | Remove | ADMIN |

<details>
<summary><code>GET /students</code> — Lista alunos</summary>

> **URL:** `/students?page=0&size=20&sort=name,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

> `teacherId` e `teacherName` ficam nulos quando o aluno não possui orientador.

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido).

</details>

<details>
<summary><code>GET /students/by-department/{departmentId}</code> — Lista os de um departamento</summary>

> **URL:** `/students/by-department/{departmentId}?page=0&size=20&sort=name,asc` \
> **Path:** `departmentId` — UUID do departamento. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

> `teacherId` e `teacherName` ficam nulos quando o aluno não possui orientador.

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (departamento não encontrado).

</details>

<details>
<summary><code>GET /students/by-teacher/{teacherId}</code> — Lista os orientados por um professor</summary>

> **URL:** `/students/by-teacher/{teacherId}?page=0&size=20&sort=name,asc` \
> **Path:** `teacherId` — UUID do professor. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (professor não encontrado).

</details>

<details>
<summary><code>GET /students/{id}</code> — Busca por ID</summary>

> **URL:** `/students/{id}` \
> **Path:** `id` — UUID do aluno. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

> `teacherId` e `teacherName` ficam nulos quando o aluno não possui orientador.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (aluno não encontrado).

</details>

<details>
<summary><code>GET /students/{studentId}/employees</code> — Lista funcionários associados ao aluno</summary>

> **URL:** `/students/{studentId}/employees?page=0&size=20&sort=name,asc` \
> **Path:** `studentId` — UUID do aluno. \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (identificador malformado na URL / propriedade de `sort` inválida) · `401` (sem token / inválido) · `404` (aluno não encontrado).

</details>

<details>
<summary><code>POST /students</code> — Cria</summary>

> **URL:** `/students` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `birthDate` | data | Sim | Formato `AAAA-MM-DD` · deve estar no passado · idade entre 10 e 120 anos |
| `documentNumber` | string | Sim | CPF válido com exatamente 11 dígitos · único entre alunos |
| `registrationNumber` | string | Sim | Matrícula — até 20 caracteres · única entre alunos |
| `institutionalEmail` | string | Sim | E-mail válido · até 100 caracteres · único entre alunos |
| `phone` | string | Não | Até 20 caracteres |
| `departmentId` | UUID | Sim | Deve referenciar um departamento existente |
| `teacherId` | UUID | Não | Orientador — deve referenciar um professor existente quando informado |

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

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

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

> `teacherId` e `teacherName` ficam nulos quando o aluno não possui orientador.

**Erros:** `400` (validação / CPF, matrícula ou e-mail institucional já registrados) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (departamento ou professor referenciados não encontrados) · `409` (registro concorrente com valor único duplicado).

</details>

<details>
<summary><code>PUT /students/{id}</code> — Atualiza</summary>

> **URL:** `/students/{id}` \
> **Path:** `id` — UUID do aluno. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `name` | string | Sim | Até 120 caracteres |
| `birthDate` | data | Sim | Formato `AAAA-MM-DD` · deve estar no passado · idade entre 10 e 120 anos |
| `documentNumber` | string | Sim | CPF válido com exatamente 11 dígitos · único entre alunos |
| `registrationNumber` | string | Sim | Matrícula — até 20 caracteres · única entre alunos |
| `institutionalEmail` | string | Sim | E-mail válido · até 100 caracteres · único entre alunos |
| `phone` | string | Não | Até 20 caracteres |
| `departmentId` | UUID | Sim | Deve referenciar um departamento existente |
| `teacherId` | UUID | Não | Orientador — deve referenciar um professor existente quando informado |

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

**Resposta — `200 OK`:**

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

> `teacherId` e `teacherName` ficam nulos quando o aluno não possui orientador.

**Erros:** `400` (validação / identificador malformado na URL / CPF, matrícula ou e-mail institucional já registrados) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (aluno, departamento ou professor não encontrados) · `409` (registro concorrente com valor único duplicado / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /students/{id}</code> — Remove</summary>

> **URL:** `/students/{id}` \
> **Path:** `id` — UUID do aluno. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

> A exclusão não é bloqueada por vínculos: a carteirinha do aluno é removida junto e as associações com funcionários são removidas.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (aluno não encontrado) · `409` (requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

### Carteirinhas — `/student-cards`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/student-cards` | Lista carteirinhas | USER · ADMIN |
| GET | `/student-cards/by-student/{studentId}` | Busca a carteirinha de um aluno | USER · ADMIN |
| GET | `/student-cards/{id}` | Busca por ID | USER · ADMIN |
| POST | `/student-cards` | Cria | ADMIN |
| PUT | `/student-cards/{id}` | Atualiza | ADMIN |
| DELETE | `/student-cards/{id}` | Remove | ADMIN |

<details>
<summary><code>GET /student-cards</code> — Lista carteirinhas</summary>

> **URL:** `/student-cards?page=0&size=20&sort=cardNumber,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`:**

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

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido).

</details>

<details>
<summary><code>GET /student-cards/by-student/{studentId}</code> — Busca a carteirinha de um aluno</summary>

> **URL:** `/student-cards/by-student/{studentId}` \
> **Path:** `studentId` — UUID do aluno. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (aluno não encontrado, ou o aluno não possui carteirinha).

</details>

<details>
<summary><code>GET /student-cards/{id}</code> — Busca por ID</summary>

> **URL:** `/student-cards/{id}` \
> **Path:** `id` — UUID da carteirinha. \
> **Headers:** `Authorization: Bearer <token>`

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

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

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `404` (carteirinha não encontrada).

</details>

<details>
<summary><code>POST /student-cards</code> — Cria</summary>

> **URL:** `/student-cards` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `cardNumber` | string | Sim | Até 50 caracteres · único entre carteirinhas |
| `issueDate` | data | Sim | Formato `AAAA-MM-DD` · não pode estar no futuro · não pode ser anterior ao aluno completar 10 anos |
| `expiryDate` | data | Sim | Formato `AAAA-MM-DD` · deve ser posterior à emissão |
| `studentId` | UUID | Sim | Deve referenciar um aluno existente · um aluno só pode ter uma carteirinha |

```json
{
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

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

**Erros:** `400` (validação / número de carteirinha já registrado, aluno já possui carteirinha ou data de emissão anterior ao aluno completar 10 anos) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (aluno referenciado não encontrado) · `409` (registro concorrente com valor único duplicado).

</details>

<details>
<summary><code>PUT /student-cards/{id}</code> — Atualiza</summary>

> **URL:** `/student-cards/{id}` \
> **Path:** `id` — UUID da carteirinha. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `cardNumber` | string | Sim | Até 50 caracteres · único entre carteirinhas |
| `issueDate` | data | Sim | Formato `AAAA-MM-DD` · não pode estar no futuro · não pode ser anterior ao aluno completar 10 anos |
| `expiryDate` | data | Sim | Formato `AAAA-MM-DD` · deve ser posterior à emissão |
| `studentId` | UUID | Sim | Deve referenciar um aluno existente · um aluno só pode ter uma carteirinha |

```json
{
  "cardNumber": "STU-2024-0001",
  "issueDate": "2024-03-01",
  "expiryDate": "2028-03-01",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

**Resposta — `200 OK`:**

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

**Erros:** `400` (validação / identificador malformado na URL / número de carteirinha já registrado, aluno já possui carteirinha ou data de emissão anterior ao aluno completar 10 anos) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (carteirinha ou aluno não encontrados) · `409` (registro concorrente com valor único duplicado / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /student-cards/{id}</code> — Remove</summary>

> **URL:** `/student-cards/{id}` \
> **Path:** `id` — UUID da carteirinha. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (carteirinha não encontrada) · `409` (requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

### Usuários — `/users` _(somente ADMIN)_
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/users` | Lista usuários | ADMIN |
| GET | `/users/{id}` | Busca por ID | ADMIN |
| POST | `/users` | Cria usuário (papel arbitrário) | ADMIN |
| PUT | `/users/{id}` | Atualiza (username / senha / papel) | ADMIN |
| DELETE | `/users/{id}` | Remove | ADMIN |

<details>
<summary><code>GET /users</code> — Lista usuários</summary>

> **URL:** `/users?page=0&size=20&sort=username,asc` \
> **Query (opcionais):** `page` — número da página, começa em `0` · `size` — itens por página, máximo `100` · `sort` — `campo,asc` ou `campo,desc`. \
> **Headers:** `Authorization: Bearer <token>` — requer papel `ADMIN`.

**Resposta — `200 OK`:**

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

**Erros:** `400` (propriedade de `sort` inválida) · `401` (sem token / inválido) · `403` (papel insuficiente).

</details>

<details>
<summary><code>GET /users/{id}</code> — Busca por ID</summary>

> **URL:** `/users/{id}` \
> **Path:** `id` — UUID do usuário. \
> **Headers:** `Authorization: Bearer <token>` — requer papel `ADMIN`.

**Resposta — `200 OK`** — header `ETag` com a versão do registro:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (usuário não encontrado).

</details>

<details>
<summary><code>POST /users</code> — Cria usuário (papel arbitrário)</summary>

> **URL:** `/users` \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `username` | string | Sim | Entre 3 e 50 caracteres · único entre usuários |
| `password` | string | Sim | Entre 8 e 72 caracteres (no máximo 72 bytes em UTF-8), com ao menos uma letra maiúscula, uma minúscula e um número |
| `role` | enum | Sim | `ADMIN` ou `USER` |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd",
  "role": "USER"
}
```

**Resposta — `201 Created`** — headers `Location` com a URL do recurso criado e `ETag` com a versão do registro:

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Erros:** `400` (validação / username já registrado) · `401` (sem token / inválido) · `403` (papel insuficiente) · `409` (registro concorrente com username duplicado).

</details>

<details>
<summary><code>PUT /users/{id}</code> — Atualiza (username / senha / papel)</summary>

> **URL:** `/users/{id}` \
> **Path:** `id` — UUID do usuário. \
> **Headers:** `Authorization: Bearer <token>` · `Content-Type: application/json` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Corpo da requisição:**

| Campo | Tipo | Obrigatório | Restrições |
|-------|------|-------------|------------|
| `username` | string | Sim | Entre 3 e 50 caracteres · único entre usuários |
| `password` | string | Não | Ausente, mantém a senha atual; presente, deve ter entre 8 e 72 caracteres (no máximo 72 bytes em UTF-8), com ao menos uma letra maiúscula, uma minúscula e um número |
| `role` | enum | Sim | `ADMIN` ou `USER` |

```json
{
  "username": "john.smith",
  "password": "Str0ng@Passw0rd",
  "role": "USER"
}
```

> A troca de senha revoga os tokens JWT em aberto do usuário.

**Resposta — `200 OK`:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "username": "john.smith",
  "role": "USER",
  "createdAt": "2026-06-24T12:00:00.482913Z",
  "updatedAt": "2026-06-24T12:00:00.482913Z"
}
```

**Erros:** `400` (validação / identificador malformado na URL / username já registrado) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (usuário não encontrado) · `409` (registro concorrente com username duplicado / requisição simultânea alterou o registro / rebaixamento do último administrador) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

<details>
<summary><code>DELETE /users/{id}</code> — Remove</summary>

> **URL:** `/users/{id}` \
> **Path:** `id` — UUID do usuário. \
> **Headers:** `Authorization: Bearer <token>` · `If-Match: "<versão>"` — requer papel `ADMIN`.

**Resposta — `204 No Content`** — sem corpo.

**Erros:** `400` (identificador malformado na URL) · `401` (sem token / inválido) · `403` (papel insuficiente) · `404` (usuário não encontrado) · `409` (remoção do último administrador / requisição simultânea alterou o registro) · `412` (versão do registro mudou desde a leitura) · `428` (header `If-Match` ausente).

</details>

### Observabilidade — `/actuator`
| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| GET | `/actuator/health` | Status agregado + probes `liveness`/`readiness` | Público |
| GET | `/actuator/health/liveness` | Probe de liveness (estado interno da aplicação) | Público |
| GET | `/actuator/health/readiness` | Probe de readiness (se a aplicação recebe tráfego) | Público |
| GET | `/actuator/info` | Build-info (versão, artefato, horário do build) | Público |
| GET | `/actuator/prometheus` | Métricas no formato Prometheus | ADMIN |
