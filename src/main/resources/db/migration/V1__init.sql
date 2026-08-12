-- Baseline do schema (Flyway V1).
-- Gerado a partir do metadata das entidades pelo Hibernate (org.hibernate.dialect.PostgreSQLDialect,
-- PostgreSQL 16) e curado: ordem de colunas convencional e nomes de constraint estáveis. Por ter sido
-- gerado das próprias entidades, o schema é fiel a elas (tipos, nulabilidades, uniques, checks de enum,
-- índices e as ações ON DELETE (SET NULL/CASCADE)).
--
-- Escopo do `ddl-auto=validate`: ele confere existência de tabelas/colunas e seus tipos, mas NÃO valida
-- unique constraints, FKs/ações ON DELETE, CHECK de enum nem índices. Portanto a fidelidade desses
-- elementos vem de terem sido gerados a partir das entidades e é exercitada pelos testes *IT
-- (DatabaseBehaviorIT, EnumCheckConstraintIT) — não pelo validate. Em particular, os CHECK abaixo espelham os enums Java:
-- alterar um enum exige uma nova migration com ALTER ... DROP/ADD CONSTRAINT, pois o validate não
-- detecta divergência de CHECK.
--
-- Cada tabela-raiz de entidade tem uma coluna `version bigint not null`: locking otimista do JPA
-- (@Version em BaseEntity). O Hibernate atribui 0 no insert e incrementa a cada update; um update
-- concorrente sobre uma versão defasada afeta 0 linhas -> ObjectOptimisticLockingFailureException -> 409.
-- Em herança JOINED a versão fica só na raiz (staff), não em teacher/employee.
--
-- Universidade: raiz do domínio (1 -> N departamentos).
create table university (
    id uuid not null,
    name varchar(120) not null,
    acronym varchar(10) not null unique,
    university_type varchar(20) not null check (university_type in ('PUBLIC','PRIVATE')),
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    version bigint not null,
    primary key (id)
);

-- Departamento: pertence a uma universidade e tem um chefe opcional polimórfico (head_id -> staff).
create table department (
    id uuid not null,
    name varchar(120) not null,
    acronym varchar(10) not null unique,
    academic_unit varchar(100),
    location varchar(150),
    contact_email varchar(100) unique,
    phone varchar(20),
    university_id uuid not null,
    head_id uuid,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    version bigint not null,
    primary key (id)
);

-- Staff: superclasse abstrata (herança JOINED) de teacher e employee. Concentra a identidade comum;
-- document_number e institutional_email são únicos GLOBALMENTE entre todo o staff.
create table staff (
    id uuid not null,
    name varchar(120) not null,
    document_number varchar(11) not null unique,
    institutional_email varchar(100) not null unique,
    phone varchar(20),
    department_id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    version bigint not null,
    primary key (id)
);

-- Teacher: subtipo de staff (PK = FK para staff.id).
create table teacher (
    id uuid not null,
    academic_degree varchar(20) not null check (academic_degree in ('BACHELOR','SPECIALIZATION','MASTER','DOCTORATE','POSTDOCTORATE')),
    work_schedule varchar(25) not null check (work_schedule in ('TWENTY_HOURS','FORTY_HOURS','EXCLUSIVE_DEDICATION')),
    work_area varchar(100),
    primary key (id)
);

-- Employee: subtipo de staff (PK = FK para staff.id).
create table employee (
    id uuid not null,
    contract_type varchar(20) not null check (contract_type in ('PERMANENT','STATUTORY','OUTSOURCED','SCHOLARSHIP_HOLDER')),
    position varchar(30) not null check (position in ('SIGN_LANGUAGE_INTERPRETER','ACCESSIBILITY_ASSISTANT','BRAILLE_READER','EDUCATIONAL_PSYCHOLOGIST','EDUCATIONAL_COUNSELOR','SOCIAL_WORKER','PEDAGOGUE','LABORATORY_TECHNICIAN','LABORATORY_ASSISTANT','LIBRARIAN','LIBRARY_ASSISTANT','ACADEMIC_SECRETARY','SECRETARIAL_ASSISTANT','IT_ANALYST','IT_TECHNICIAN','IT_COORDINATOR','HR_ANALYST','HR_ASSISTANT','HR_COORDINATOR','FINANCIAL_ANALYST','FINANCIAL_ASSISTANT','FINANCIAL_COORDINATOR','ADMINISTRATIVE_TECHNICIAN','ADMINISTRATIVE_ASSISTANT','ADMINISTRATIVE_ANALYST','ADMINISTRATIVE_COORDINATOR','ADMINISTRATIVE_MANAGER','MAINTENANCE_TECHNICIAN','CLEANING_SUPERVISOR','SECURITY_GUARD')),
    primary key (id)
);

-- Student: vinculado a um departamento e a um professor orientador.
create table student (
    id uuid not null,
    name varchar(120) not null,
    document_number varchar(11) not null unique,
    institutional_email varchar(100) not null unique,
    registration_number varchar(20) not null unique,
    birth_date date not null,
    phone varchar(20),
    department_id uuid not null,
    teacher_id uuid,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    version bigint not null,
    primary key (id)
);

-- StudentCard: carteira 1:1 do estudante (student_id único).
create table student_card (
    id uuid not null,
    card_number varchar(50) not null unique,
    issue_date date not null,
    expiry_date date not null,
    student_id uuid not null unique,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    version bigint not null,
    primary key (id)
);

-- Users: credenciais e papel (autenticação JWT).
create table users (
    id uuid not null,
    username varchar(50) not null unique,
    password varchar(255) not null,
    role varchar(20) not null check (role in ('ADMIN','USER')),
    token_version integer not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    version bigint not null,
    primary key (id)
);

-- Tabela de junção M2M teacher <-> employee, mapeada como link entity (TeacherEmployee). O par é a PK
-- composta: backstop de concorrência do check-then-act das associações (insert duplicado -> 23505 -> 409).
-- Os FKs usam ON DELETE CASCADE, gerado pelo @OnDelete nos @ManyToOne da link entity.
create table teacher_employee (
    teacher_id uuid not null,
    employee_id uuid not null,
    primary key (teacher_id, employee_id)
);

-- Tabela de junção M2M student <-> employee, link entity (StudentEmployee). O par é a PK composta,
-- mesmo backstop; os FKs usam ON DELETE CASCADE via @OnDelete nos @ManyToOne da link entity.
create table student_employee (
    student_id uuid not null,
    employee_id uuid not null,
    primary key (student_id, employee_id)
);

-- Índices que espelham os @Index declarados nas entidades (parte da paridade do schema). A maioria
-- cobre colunas de FK usadas em consultas por relação; idx_student_card_student_id recai sobre
-- student_id, que já é UNIQUE (logo já indexado) — mantido por fidelidade à entidade.
create index idx_department_university_id on department (university_id);
create index idx_department_head_id on department (head_id);
create index idx_staff_department_id on staff (department_id);
create index idx_student_department_id on student (department_id);
create index idx_student_teacher_id on student (teacher_id);
create index idx_student_card_student_id on student_card (student_id);
-- Lado reverso (employee_id) das join tables M2M: a PK composta indexa o lado teacher_id/student_id,
-- este índice cobre as buscas por employee_id e o ON DELETE CASCADE ao deletar um employee.
create index idx_teacher_employee_employee_id on teacher_employee (employee_id);
create index idx_student_employee_employee_id on student_employee (employee_id);

-- Chaves estrangeiras com ação de delete no banco. department.head_id e student.teacher_id usam ON
-- DELETE SET NULL (gerado pelo Hibernate @OnDelete nas entidades) — deletar o staff-chefe / o professor-
-- orientador apenas zera a referencia, sem apagar o departamento nem o aluno (ambas as colunas são
-- nullable). student_card.student_id usa ON DELETE CASCADE (idem @OnDelete) — deletar o aluno apaga junto
-- a carteira 1:1. Os 4 FKs das join tables M2M (teacher_employee, student_employee) usam ON DELETE CASCADE
-- gerado pelo Hibernate a partir do @OnDelete nos @ManyToOne das link entities (mesmo mecanismo de head e
-- student_card) — deletar qualquer participante (teacher, student ou employee) remove só as linhas de
-- associação dele, nunca o outro lado.
alter table department add constraint fk_department_university foreign key (university_id) references university;
alter table department add constraint fk_department_head foreign key (head_id) references staff on delete set null;
alter table staff add constraint fk_staff_department foreign key (department_id) references department;
alter table teacher add constraint fk_teacher_staff foreign key (id) references staff;
alter table employee add constraint fk_employee_staff foreign key (id) references staff;
alter table student add constraint fk_student_department foreign key (department_id) references department;
alter table student add constraint fk_student_teacher foreign key (teacher_id) references teacher on delete set null;
alter table student_card add constraint fk_student_card_student foreign key (student_id) references student on delete cascade;
alter table teacher_employee add constraint fk_teacher_employee_teacher foreign key (teacher_id) references teacher on delete cascade;
alter table teacher_employee add constraint fk_teacher_employee_employee foreign key (employee_id) references employee on delete cascade;
alter table student_employee add constraint fk_student_employee_student foreign key (student_id) references student on delete cascade;
alter table student_employee add constraint fk_student_employee_employee foreign key (employee_id) references employee on delete cascade;
