package com.wxrley.universityapi.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Advice central que traduz toda exceção lançada nos controllers/serviços em uma resposta
 * {@link ApiProblemDetail} consistente — o problem detail da RFC 9457 —, mapeando cada tipo ao seu
 * status HTTP.
 *
 * Além das exceções de domínio, trata explicitamente várias exceções do próprio Spring (405, 415, 406,
 * 400 de binding) para devolver o status correto, em vez de deixá-las caírem no catch-all
 * {@code handleAllExceptions}, que as transformaria em 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Captura MethodArgumentNotValidException lançada automaticamente pelo Spring quando
     * um @Valid @RequestBody falha nas validações Bean Validation (@NotBlank, @Size, @Email, etc)
     * definidas nos RequestDTOs.
     *
     * Extrai os erros de campo e os erros de objeto (class-level / cross-field) e retorna 400
     * com lista detalhada no mesmo formato usado por handleValidationException(), garantindo
     * consistência nas respostas de erro.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiProblemDetail> handleValidationExceptions(
            MethodArgumentNotValidException ex) {

        // Ordem estável. A Bean Validation devolve as violações num Set, que não tem ordem definida: duas
        // requisições idênticas listavam os mesmos erros em ordens diferentes (medido: quatro ordens em seis
        // chamadas). Ordenar faz a mesma entrada produzir sempre a mesma resposta — o mesmo motivo do
        // desempate do PageableUtils. Os erros de campo vêm antes dos de classe, divisão que o cliente
        // enxerga pelo prefixo, e cada grupo é ordenado por dentro.
        List<String> errors = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .sorted()
                .forEach(errors::add);
        ex.getBindingResult().getGlobalErrors().stream()
                .map(ObjectError::getDefaultMessage)
                .sorted()
                .forEach(errors::add);

        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Validation error in the submitted data", errors);
    }

    /**
     * Captura HttpMessageNotReadableException lançada pelo Spring quando o JSON
     * da requisição não pode ser deserializado. Cobre dois cenários:
     *
     * 1. JSON malformado — sintaxe inválida no body.
     *
     * 2. Body ausente — requisição sem body quando esperado.
     *
     * Um valor de enum desconhecido não cai aqui: os campos de enum entram nos DTOs como String validada
     * por {@code @ValueOfEnum}, então o erro sai como violação de Bean Validation, somado aos dos outros
     * campos, em vez de abortar a desserialização.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiProblemDetail> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {

        log.debug("Request body could not be read at {}: {}", request.getRequestURI(), ex.getMessage());

        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Error processing the submitted data");
    }

    /**
     * Captura ValidationException lançada pelos Services — pelos métodos validateUniqueness() e
     * validateUniquenessForUpdate() quando detectam campos duplicados, ou por qualquer outra checagem
     * pontual de regra de negócio antes de salvar no banco (ex.: StudentCardService validando issueDate
     * contra o birthDate do aluno).
     *
     * Retorna 400 no mesmo formato de handleValidationExceptions() (Bean Validation),
     * garantindo consistência nas respostas de erro da API.
     *
     * @see ValidationException
     */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiProblemDetail> handleValidationException(
            ValidationException ex) {

        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Validation error in the submitted data", ex.getErrors());
    }

    /**
     * Captura MethodArgumentTypeMismatchException lançada pelo Spring quando um parâmetro
     * da URL não pode ser convertido para o tipo esperado.
     * Exemplo: GET /universities/abc — "abc" não é um UUID válido.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiProblemDetail> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException ex) {

        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Parameter with invalid format in the URL");
    }

    /**
     * Captura PropertyReferenceException lançada pelo Spring Data quando o parâmetro de ordenação
     * referencia uma propriedade que não existe na entidade — ex: GET /universities?sort=foo.
     *
     * O resolver de Pageable do springdoc/Spring Data aceita qualquer string em {@code sort}; a
     * propriedade só é validada ao montar a query no repositório, onde um nome inexistente lança esta
     * exception. Por ser uma RuntimeException (não DataAccessException), ela não passa pela tradução de
     * exceções do Spring e chega crua a este advice — sem este handler cairia no catch-all e viraria 500,
     * mascarando um erro de entrada do cliente como falha do servidor.
     *
     * Retorna 400 e nomeia a propriedade rejeitada ({@code getPropertyName}) para o cliente corrigir o sort.
     */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiProblemDetail> handlePropertyReference(
            PropertyReferenceException ex) {

        return buildErrorResponse(HttpStatus.BAD_REQUEST,
                "Invalid sort property: '" + ex.getPropertyName() + "'. Check the sort parameter.");
    }

    /**
     * Captura BadCredentialsException lançada pelo AuthenticationManager.authenticate()
     * em AuthService.login() quando username ou senha estão incorretos.
     *
     * Acompanha o desafio {@code WWW-Authenticate: Bearer} que a RFC 9110 §15.5.2 exige de TODA resposta 401
     * ("MUST send a WWW-Authenticate header field containing at least one challenge") — mesmo valor que o
     * CustomAuthenticationEntryPoint devolve nos 401 dos endpoints protegidos. É a única 401 que nasce no
     * caminho do MVC, e não na cadeia de filtros, então sem esta linha era a única a sair sem o header. O
     * desafio vai sem parâmetros porque a gramática da RFC 9110 §11.3 os deixa opcionais
     * ({@code challenge = auth-scheme [ 1*SP ( token68 / #auth-param ) ]}), e não há realm a anunciar.
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiProblemDetail> handleBadCredentialsException(
            BadCredentialsException ex) {

        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");

        return buildErrorResponse(HttpStatus.UNAUTHORIZED, "Invalid credentials. Check your username and password.", headers);
    }

    /**
     * Captura ResourceNotFoundException lançada por todos os Services quando um recurso
     * não é encontrado por ID (findById, create, update, delete) ou quando uma FK
     * referencia um registro inexistente (ex: departmentId, teacherId, universityId).
     *
     * @see ResourceNotFoundException
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiProblemDetail> handleResourceNotFoundException(
            ResourceNotFoundException ex) {

        return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Captura NoResourceFoundException lançada pelo Spring quando a URL da requisição
     * não corresponde a nenhum endpoint mapeado nos Controllers.
     * Exemplo: GET /xyz/abc — nenhum Controller mapeia este path.
     *
     * Diferente de ResourceNotFoundException (recurso de negócio não encontrado por ID),
     * esta exception indica que a rota HTTP não existe na API.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiProblemDetail> handleNoResourceFoundException(
            NoResourceFoundException ex) {

        return buildErrorResponse(HttpStatus.NOT_FOUND, "Endpoint not found");
    }

    /**
     * Captura HttpRequestMethodNotSupportedException lançada pelo Spring quando o método
     * HTTP da requisição não é suportado pelo endpoint.
     * Exemplo: PATCH /universities — endpoint só aceita GET, POST, PUT, DELETE.
     *
     * A própria exception implementa ErrorResponse e calcula o header Allow com os métodos
     * aceitos (getHeaders()); propagado na resposta em vez de reconstruído à mão.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiProblemDetail> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex) {

        return buildErrorResponse(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method not supported for this endpoint", ex.getHeaders());
    }

    /**
     * Captura HttpMediaTypeNotSupportedException lançada pelo Spring quando o Content-Type
     * da requisição não é suportado pelo endpoint.
     * Exemplo: POST com corpo em text/plain num endpoint que só consome application/json.
     *
     * Handler explícito porque, sem ele, o catch-all handleAllExceptions() interceptaria a
     * exception antes do DefaultHandlerExceptionResolver do Spring e devolveria 500 em vez de 415.
     *
     * A própria exception implementa ErrorResponse e calcula o header Accept com os media types
     * aceitos (getHeaders()); propagado na resposta em vez de reconstruído à mão.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiProblemDetail> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex) {

        return buildErrorResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Media type (Content-Type) not supported for this endpoint", ex.getHeaders());
    }

    /**
     * Captura HttpMediaTypeNotAcceptableException lançada pelo Spring quando nenhum formato
     * de resposta que o endpoint produz satisfaz o header Accept da requisição.
     * Retorna 406 — mesmo motivo de handler explícito de handleHttpMediaTypeNotSupported(), incluindo
     * a propagação do header Accept via ex.getHeaders().
     */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiProblemDetail> handleHttpMediaTypeNotAcceptable(
            HttpMediaTypeNotAcceptableException ex) {

        return buildErrorResponse(HttpStatus.NOT_ACCEPTABLE, "Response format (Accept) not supported for this endpoint", ex.getHeaders());
    }

    /**
     * Captura ServletRequestBindingException — e subclasses como
     * MissingServletRequestParameterException — lançada pelo Spring quando um valor obrigatório
     * da requisição (query param, header ou parte do multipart) está ausente ou não pôde ser
     * vinculado ao parâmetro do handler.
     * Retorna 400 — mesmo motivo de handler explícito de handleHttpMediaTypeNotSupported().
     */
    @ExceptionHandler(ServletRequestBindingException.class)
    public ResponseEntity<ApiProblemDetail> handleServletRequestBinding(
            ServletRequestBindingException ex) {

        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Required parameter missing or invalid in the request");
    }

    /**
     * Captura ConflictException lançada pelos Services quando uma operação viola uma
     * regra de negócio ligada ao estado atual (ex: remover o último administrador).
     * Retorna 409 Conflict com a mensagem da própria exception.
     *
     * Distinta do 409 de handleDataIntegrityViolation(): lá o conflito é detectado pela
     * constraint do banco (race condition); aqui é detectado na regra do Service.
     */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiProblemDetail> handleConflictException(
            ConflictException ex) {

        return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * Captura TooManyRequestsException lançada por AuthService.login quando a conta está
     * em soft-lock por excesso de falhas de login. Retorna 429 Too Many Requests com a
     * mensagem da própria exception.
     *
     * Quando a exception carrega os segundos restantes do soft-lock, eles são propagados no header
     * Retry-After (RFC 6585), para o cliente saber quando pode repetir — simétrico à propagação de
     * Allow/Accept nos handlers 405/415/406; com o valor desconhecido (0), o header é omitido.
     */
    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiProblemDetail> handleTooManyRequests(
            TooManyRequestsException ex) {

        if (ex.getRetryAfterSeconds() > 0) {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
            return buildErrorResponse(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), headers);
        }

        return buildErrorResponse(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
    }

    /**
     * Captura DataIntegrityViolationException lançada pelo Spring quando o banco recusa uma constraint.
     * Mapeia o SQLState ANSI SQL da root cause em mensagens específicas:
     *
     * 1. 23503 (foreign key) — o registro possui dependentes (ex: deletar University que possui
     *    Departments) ou referencia um registro inexistente (ex: criar/atualizar com uma FK cujo
     *    alvo foi deletado numa race condition). Mensagem neutra para cobrir os dois sentidos.
     *
     * 2. 23505 (unique constraint) — race condition: dois requests simultâneos passam
     *    pelo validateUniqueness() do Service e tentam inserir o mesmo valor; o banco
     *    rejeita o segundo. A validação primária de unicidade é feita nos Services;
     *    este handler é o fallback para o cenário concorrente.
     *
     * 3. Demais SQLStates (23502 NOT NULL, 23514 CHECK etc.) ou cause sem SQLException
     *    na chain — retorna mensagem genérica para evitar respostas enganosas.
     *
     * Todos retornam 409 Conflict.
     *
     * @see ValidationException
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiProblemDetail> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {

        String sqlState = extractSQLState(ex);
        // Loga só o SQLState — não a causa crua do driver, que no Postgres traz o valor em conflito
        // ("Key (document_number)=(...) already exists", ex.: um CPF/email) e vazaria PII no log (LGPD).
        log.warn("Database integrity violation at {} (SQLState {})", request.getRequestURI(), sqlState);
        log.debug("Database integrity violation detail at {}", request.getRequestURI(), ex);

        String message = switch (sqlState) {
            case "23503" -> "Referential integrity violation: the record has dependents or references a nonexistent record";
            case "23505" -> "Unique constraint violation: concurrent registration with a duplicate value";
            case null, default -> "Integrity violation in the submitted data";
        };

        return buildErrorResponse(HttpStatus.CONFLICT, message);
    }

    /**
     * Captura PreconditionRequiredException lançada por ETagUtils.required() quando um PUT ou DELETE
     * de recurso versionado chega sem o header If-Match.
     *
     * Retorna 428 Precondition Required (RFC 6585): o cliente deve ler o recurso, guardar o ETag da
     * resposta e repetir a escrita com ele. Um 400 diria apenas que a requisição está malformada, sem
     * dizer que a API exige requisição condicional — que é exatamente o que o 428 existe para dizer.
     */
    @ExceptionHandler(PreconditionRequiredException.class)
    public ResponseEntity<ApiProblemDetail> handlePreconditionRequired(
            PreconditionRequiredException ex) {

        return buildErrorResponse(HttpStatus.PRECONDITION_REQUIRED, ex.getMessage());
    }

    /**
     * Captura PreconditionFailedException lançada por ETagUtils.requireMatch() quando o If-Match da
     * requisição aponta para uma versão que já não é a atual — outra escrita alterou o registro entre a
     * leitura do cliente e esta requisição.
     *
     * Retorna 412 Precondition Failed: o cliente deve recarregar o recurso e repetir a operação. É o
     * par humano do 409 de handleOptimisticLockingFailure() — mesmo @Version, janelas diferentes: aqui
     * a versão já estava defasada na conferência, lá ela envelhece entre a conferência e o UPDATE.
     */
    @ExceptionHandler(PreconditionFailedException.class)
    public ResponseEntity<ApiProblemDetail> handlePreconditionFailed(
            PreconditionFailedException ex) {

        return buildErrorResponse(HttpStatus.PRECONDITION_FAILED, ex.getMessage());
    }

    /**
     * Captura ObjectOptimisticLockingFailureException (e a subclasse JPA
     * JpaOptimisticLockingFailureException, na qual o Spring converte o OptimisticLockException do
     * JPA / StaleObjectStateException do Hibernate). Ocorre quando dois updates concorrentes atingem
     * a mesma linha: o @Version em BaseEntity faz o UPDATE do perdedor restringir por
     * {@code version = ?}, afetar 0 linhas e falhar — em vez de sobrescrever em silêncio (lost update).
     *
     * Retorna 409 Conflict: o cliente deve recarregar o recurso e repetir a operação.
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiProblemDetail> handleOptimisticLockingFailure(
            ObjectOptimisticLockingFailureException ex) {

        return buildErrorResponse(HttpStatus.CONFLICT,
                "The record was modified by another request. Reload the data and try again.");
    }

    /**
     * Captura PessimisticLockingFailureException — e as subclasses CannotAcquireLockException,
     * DeadlockLoserDataAccessException e CannotSerializeTransactionException — nas quais o Spring
     * converte as falhas de lock pessimista do banco (PessimisticLockException / LockTimeoutException
     * do JPA, deadlock, falha de serialização). Tratar o supertipo cobre todas por herança.
     *
     * O lock pessimista do projeto é o {@code @Lock(PESSIMISTIC_WRITE)} de
     * UserRepository.findByRoleWithLock (SELECT ... FOR UPDATE que serializa remoções/rebaixamentos
     * concorrentes do último admin). Sob alta contenção — ou se um lock_timeout estiver configurado no
     * banco — a aquisição do lock pode falhar; sem este handler a falha cairia no catch-all e viraria
     * 500 em vez de um status de concorrência.
     *
     * Retorna 409 Conflict, simétrico a handleOptimisticLockingFailure(): é um conflito de concorrência
     * transitório, o cliente deve repetir a operação.
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ApiProblemDetail> handlePessimisticLockingFailure(
            PessimisticLockingFailureException ex, HttpServletRequest request) {

        log.warn("Pessimistic lock acquisition failed at {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());

        return buildErrorResponse(HttpStatus.CONFLICT,
                "The operation could not be completed due to a concurrent access conflict. Please try again.");
    }

    /**
     * Captura qualquer exception não tratada pelos handlers acima.
     * Retorna 500 com mensagem genérica, sem expor detalhes internos da aplicação, acompanhada do
     * identificador de correlação da requisição.
     *
     * A mensagem é opaca de propósito — detalhe interno não vai para o cliente —, e é aqui que o traceId
     * (carimbado em toda resposta de erro pelo problemDetail) mais pesa: sem ele, quem recebe o 500 não tem
     * o que reportar, e quem investiga volta a procurar no log por horário e path. O valor sai do MDC, e não
     * de um Tracer injetado, por duas razões: é byte a byte o mesmo que aparece na linha de log acima (o
     * que torna o grep exato) e não acopla o tratamento de erro da API inteira à stack de tracing, cuja
     * ausência passaria a quebrar o boot.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiProblemDetail> handleAllExceptions(
            Exception ex, HttpServletRequest request) {

        log.error("Unhandled error at {}", request.getRequestURI(), ex);

        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");
    }

    /**
     * Constrói o corpo de erro no formato RFC 9457, sem lista de erros.
     * Centraliza a criação do {@link ApiProblemDetail} e do ResponseEntity, eliminando repetição nos
     * handlers. Usado pela maioria deles (401, 404, 405, 409, 500 e parte dos 400).
     *
     * Não recebe o request: o {@code instance} — o path que a resposta publica — é preenchido pelo próprio
     * Spring MVC com a URI da requisição na hora de escrever o corpo, e o {@code traceId} vem do MDC, que
     * é da thread. O status é passado ao ResponseEntity e ao ProblemDetail: o framework emite WARN se os
     * dois divergirem.
     */
    private ResponseEntity<ApiProblemDetail> buildErrorResponse(HttpStatus status, String detail) {
        return ResponseEntity.status(status).body(problemDetail(status, detail));
    }

    /**
     * Constrói o corpo de erro com a lista de erros detalhados por campo.
     * Usado por handlers de validação: MethodArgumentNotValidException (Bean Validation)
     * e ValidationException (unicidade nos Services).
     */
    private ResponseEntity<ApiProblemDetail> buildErrorResponse(HttpStatus status, String detail, List<String> errors) {
        ApiProblemDetail body = problemDetail(status, detail);
        body.setErrors(errors);
        return ResponseEntity.status(status).body(body);
    }

    /**
     * Constrói o corpo de erro com os headers que a resposta precisa levar além dele: o Allow e o Accept que
     * a própria exception já calculou (interface ErrorResponse) nos handlers 405/415/406, e os montados pelo
     * handler no 429 (Retry-After) e no 401 (WWW-Authenticate).
     */
    private ResponseEntity<ApiProblemDetail> buildErrorResponse(HttpStatus status, String detail, HttpHeaders headers) {
        return ResponseEntity.status(status).headers(headers).body(problemDetail(status, detail));
    }

    /**
     * Monta o {@link ApiProblemDetail} a partir do ProblemDetail do Spring e carimba o identificador de
     * correlação.
     *
     * O traceId acompanha TODA resposta de erro, não só as opacas: identificar a ocorrência e explicar a
     * causa são coisas distintas — a RFC 9457 as separa em {@code instance} e {@code detail} — e um erro
     * bem explicado continua podendo ser contestado por um cliente. Sem contexto de trace o MDC devolve
     * null e o {@code @JsonInclude(NON_NULL)} omite o campo, em vez de devolvê-lo vazio.
     */
    private ApiProblemDetail problemDetail(HttpStatus status, String detail) {
        ApiProblemDetail body = new ApiProblemDetail(ProblemDetail.forStatusAndDetail(status, detail));
        body.setTraceId(MDC.get("traceId"));
        return body;
    }

    /**
     * Extrai o SQLState ANSI SQL da DataIntegrityViolationException percorrendo a cadeia
     * de causes até encontrar a primeira SQLException.
     *
     * Códigos relevantes (compatíveis entre PostgreSQL e H2):
     *  - 23503: foreign key violation
     *  - 23505: unique constraint violation
     *  - 23502: not null violation
     *  - 23514: check constraint violation
     *
     * Retorna null se nenhuma SQLException for encontrada na chain ou se getSQLState()
     * não estiver populado — caller deve tratar como caminho default.
     */
    private String extractSQLState(DataIntegrityViolationException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof SQLException sqlException) {
                return sqlException.getSQLState();
            }
            cause = cause.getCause();
        }
        return null;
    }
}
