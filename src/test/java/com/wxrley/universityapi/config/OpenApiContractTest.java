package com.wxrley.universityapi.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prova que o contrato OpenAPI gerado em {@code /v3/api-docs} reflete o comportamento real da API.
 *
 * Exercita o {@code errorResponsesCustomizer} (OpenApiConfig) de ponta a ponta: 401/403 injetados nos
 * endpoints protegidos espelhando o {@code SecurityConfig}, security anulado nos públicos {@code /auth/**}
 * e o schema {@code ApiProblemDetail} referenciado nas respostas de erro sob a media type da RFC 9457;
 * o 400 de parâmetro inválido injetado por
 * path param e por paginação, nomeando só a causa que se aplica a cada rota; além dos 409/429 que os
 * controllers declaram onde o conflito ocorre. Cobre também a pré-condição {@code If-Match}: o 412/428 nas
 * escritas versionadas, o header {@code ETag} na leitura que o origina, a ausência dos três nas rotas de
 * associação e a obrigatoriedade do header no contrato. Prende ainda os outros dois headers que a API
 * devolve e o contrato tem de publicar: o {@code Location} de toda resposta {@code 201} e o desafio
 * {@code WWW-Authenticate} do 401. Sobe o contexto completo (RANDOM_PORT) porque o springdoc só monta o
 * documento com o web context ativo. O próprio {@code /v3/api-docs} é público, então dispensa token.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class OpenApiContractTest {

    @Autowired
    private RestTestClient client;

    // Busca o documento inteiro de uma vez e o devolve como árvore: os testes navegam o mesmo documento
    // por vários caminhos, e uma asserção jsonPath por caminho refaria a requisição a cada uma.
    private JsonNode apiDocs() {
        return client.get().uri("/v3/api-docs")
                .exchange()
                .expectStatus().isOk()
                .expectBody(JsonNode.class)
                .returnResult()
                .getResponseBody();
    }

    // Atalho para o nó de responses de uma (path, método) do documento.
    private JsonNode responses(JsonNode doc, String path, String method) {
        return doc.path("paths").path(path).path(method).path("responses");
    }

    // Rotas que respondem um status COM o header de resposta declarado e rotas que respondem SEM ele.
    private record HeaderScan(List<String> declared, List<String> missing) {
    }

    // Varre o documento inteiro atrás de um header de resposta, em vez de olhar uma rota escolhida: o
    // Location sai de oito controllers e o WWW-Authenticate de dois pontos distintos, e o que se quer
    // prender é que nenhuma rota futura deixe de declarar o seu — uma asserção sobre uma rota só cobre a
    // rota escrita hoje. Mesmo desenho do ConditionalWriteTest, que percorre as catorze escritas.
    private HeaderScan scanHeader(String status, String header) {
        List<String> declared = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (Map.Entry<String, JsonNode> path : apiDocs().path("paths").properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                JsonNode response = operation.getValue().path("responses").path(status);
                // O nó de um path item guarda também chaves que não são operação (parameters, $ref); nelas
                // não há responses, e o path(status) devolve nó ausente.
                if (response.isMissingNode()) {
                    continue;
                }
                String route = operation.getKey() + " " + path.getKey();
                (response.path("headers").has(header) ? declared : missing).add(route);
            }
        }
        return new HeaderScan(declared, missing);
    }

    @Test
    void responses_ShouldBeListedInAscendingStatusOrder_OnEveryOperation() {
        // Varre o documento inteiro, e não os @ApiResponses dos controllers, porque ordenar as anotações não
        // basta: o customizer injeta 400/401/403 depois das declaradas, e o Swagger UI lista as respostas na
        // ordem de inserção do mapa. Com as anotações em ordem e sem o sortedByStatus, 49 das 51 operações
        // chegavam à UI com o 428 antes do 401 — e nenhuma asserção percebia.
        JsonNode paths = apiDocs().path("paths");
        List<String> outOfOrder = new ArrayList<>();

        for (Map.Entry<String, JsonNode> path : paths.properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                List<Integer> codes = new ArrayList<>();
                for (Map.Entry<String, JsonNode> response : operation.getValue().path("responses").properties()) {
                    if (response.getKey().chars().allMatch(Character::isDigit)) {
                        codes.add(Integer.parseInt(response.getKey()));
                    }
                }
                List<Integer> sorted = codes.stream().sorted().toList();
                if (!codes.equals(sorted)) {
                    outOfOrder.add(operation.getKey().toUpperCase() + " " + path.getKey() + " " + codes);
                }
            }
        }

        assertTrue(outOfOrder.isEmpty(), "Respostas fora de ordem crescente: " + outOfOrder);
    }

    @Test
    void protectedGet_ShouldDocument401() {
        // GET autenticado (USER ou ADMIN): o customizer injeta 401.
        assertTrue(responses(apiDocs(), "/universities", "get").has("401"));
    }

    @Test
    void writeEndpoint_ShouldDocument403AndExplicit409() {
        // POST exige ADMIN (403 do customizer) e pode conflitar em unicidade (409 explícito do controller).
        JsonNode post = responses(apiDocs(), "/universities", "post");
        assertTrue(post.has("403"));
        assertTrue(post.has("409"));
    }

    @Test
    void usersGet_ShouldDocument403_BecauseAdminOnly() {
        // /users é ADMIN-only inclusive em GET: 403 mesmo num verbo de leitura.
        assertTrue(responses(apiDocs(), "/users", "get").has("403"));
    }

    @Test
    void publicAuthLogin_ShouldHaveEmptySecurityAndDocument429() {
        JsonNode login = apiDocs().path("paths").path("/auth/login").path("post");
        // security = [] (lista vazia) anula o requirement global -> endpoint público, sem cadeado JWT.
        assertTrue(login.path("security").isArray());
        assertEquals(0, login.path("security").size());
        // Público: não recebe 403 do customizer; declara 429 (throttle de brute-force) explicitamente.
        assertTrue(login.path("responses").has("429"));
        assertFalse(login.path("responses").has("403"));
    }

    @Test
    void errorResponses_ShouldReferenceTheProblemDetailSchema_UnderTheRfcMediaType() {
        JsonNode doc = apiDocs();

        // O corpo de erro registrado como schema nomeado em components.
        JsonNode schema = doc.path("components").path("schemas").path("ApiProblemDetail");
        assertTrue(schema.has("properties"), "expected the ApiProblemDetail schema in components");

        // Os cinco membros da RFC 9457 mais os três do projeto — e nada do mapa 'properties' herdado, que
        // nunca aparece no JSON porque o mixin do Spring o achata no topo do objeto.
        JsonNode properties = schema.path("properties");
        for (String member : new String[]{"type", "title", "status", "detail", "instance", "timestamp", "errors", "traceId"}) {
            assertTrue(properties.has(member), "expected the schema to declare " + member);
        }
        assertFalse(properties.has("properties"));

        // Referenciado sob a media type da RFC, e não application/json: é a que o Spring MVC emite ao
        // escrever um ProblemDetail, então documentar json faria o contrato divergir da resposta real.
        //
        // A varredura cobre o documento inteiro porque as respostas de erro chegam ao contrato por dois
        // caminhos: as que o customizer injeta (401/403/400) já nascem com este schema, e as que os
        // controllers declaram só com código e descrição chegam ao customizer com o schema de sucesso da
        // operação, posto pelo springdoc. Uma amostra de uma rota só exercita o primeiro caminho.
        doc.path("paths").properties().forEach(path ->
                path.getValue().properties().forEach(operation -> {
                    if (!operation.getValue().has("responses")) {
                        return;
                    }
                    operation.getValue().path("responses").properties().forEach(response -> {
                        String code = response.getKey();
                        if (!code.startsWith("4") && !code.startsWith("5")) {
                            return;
                        }
                        String ref = response.getValue().path("content")
                                .path("application/problem+json").path("schema").path("$ref").asString();
                        assertTrue(ref.endsWith("/ApiProblemDetail"),
                                "expected a $ref to ApiProblemDetail on " + operation.getKey().toUpperCase()
                                        + " " + path.getKey() + " [" + code + "], got: " + ref);
                    });
                }));
    }

    @Test
    void conflict409_ShouldNameDependentsOnlyWhereDependentsCanBlockTheDelete() {
        JsonNode doc = apiDocs();

        // Todo delete versionado pode devolver 409 pelo lock otimista, então o código está nos dois; o que
        // distingue é a CAUSA. University tem dependentes com RESTRICT e a descrição diz isso.
        String university = responses(doc, "/universities/{id}", "delete").path("409").path("description").asString();
        assertTrue(university.contains("dependents"), university);

        // Teacher faz SET NULL/cascade no banco: dependentes nunca barram o delete, só a concorrência.
        String teacher = responses(doc, "/teachers/{id}", "delete").path("409").path("description").asString();
        assertTrue(teacher.contains("simultaneous"), teacher);
        assertFalse(teacher.contains("dependents"), teacher);
    }

    @Test
    void conditionalWrite_ShouldDocument412And428_AndTheETagOnTheReads() {
        JsonNode doc = apiDocs();

        // As escritas condicionais declaram os dois status da pré-condição.
        for (String route : new String[]{"put", "delete"}) {
            JsonNode write = responses(doc, "/universities/{id}", route);
            assertTrue(write.has("412"), route);
            assertTrue(write.has("428"), route);
        }

        // E a leitura que origina o entity tag anuncia o header de resposta.
        assertTrue(responses(doc, "/universities/{id}", "get").path("200").path("headers").has("ETag"));

        // As rotas de associação ficam fora: as link entities não têm versão, então não há o que condicionar.
        JsonNode association = responses(doc, "/employees/{employeeId}/teachers/{teacherId}", "post");
        assertFalse(association.has("412"));
        assertFalse(association.has("428"));
    }

    @Test
    void created201_ShouldDocumentTheLocationHeader_OnEveryRouteThatCreates() {
        HeaderScan scan = scanHeader("201", "Location");

        assertFalse(scan.declared().isEmpty(), "expected the document to declare 201 responses");
        assertTrue(scan.missing().isEmpty(), "201 without a documented Location header: " + scan.missing());
    }

    @Test
    void unauthorized401_ShouldDocumentTheBearerChallengeHeader_OnEveryRouteThatCanReturnIt() {
        // A RFC 9110 §15.5.2 exige um WWW-Authenticate em TODA resposta 401, e o 401 da API nasce de dois
        // pontos: o CustomAuthenticationEntryPoint nos endpoints protegidos e o GlobalExceptionHandler na
        // credencial recusada do login. Varrer todos é o que alcança o do login, declarado à mão no
        // controller porque o customizer não toca nas rotas públicas /auth/**.
        HeaderScan scan = scanHeader("401", "WWW-Authenticate");

        assertFalse(scan.declared().isEmpty(), "expected the document to declare 401 responses");
        assertTrue(scan.missing().isEmpty(), "401 without a documented WWW-Authenticate header: " + scan.missing());
    }

    @Test
    void ifMatch_ShouldBeDocumentedAsRequired_EvenThoughSpringBindsItAsOptional() {
        // O @RequestHeader é required = false de propósito (senão o binding do Spring devolveria 400 em vez
        // do 428); quem declara a obrigatoriedade no contrato é o @Parameter. Sem esta asserção, trocar um
        // pelo outro passaria despercebido e o Swagger UI deixaria de cobrar o header.
        JsonNode parameters = apiDocs().path("paths").path("/universities/{id}").path("put").path("parameters");

        boolean ifMatchRequired = false;
        for (JsonNode parameter : parameters) {
            if ("If-Match".equals(parameter.path("name").asString())) {
                ifMatchRequired = parameter.path("required").asBoolean();
            }
        }
        assertTrue(ifMatchRequired, "expected If-Match to be documented as required: " + parameters);
    }

    @Test
    void pagedListEndpoint_ShouldDocument400_ForInvalidSort() {
        // Endpoint paginado: o customizer injeta 400 (sort por propriedade inexistente).
        assertTrue(responses(apiDocs(), "/universities", "get").has("400"));
    }

    @Test
    void routeWithPathParam_ShouldDocument400_ForMalformedIdentifier() {
        JsonNode doc = apiDocs();
        // Todo id de rota é UUID: /universities/abc vira 400 antes de chegar ao controller. As rotas por id
        // não são paginadas, então não eram alcançadas pela regra do sort.
        assertTrue(responses(doc, "/universities/{id}", "get").has("400"));
        assertTrue(responses(doc, "/universities/{id}", "delete").has("400"));
        // O mesmo para as rotas de associação, que só têm path params.
        assertTrue(responses(doc, "/employees/{employeeId}/teachers/{teacherId}", "post").has("400"));
    }

    @Test
    void invalidParameter400_ShouldNameOnlyTheCausesThatApplyToTheRoute() {
        JsonNode doc = apiDocs();

        // Listagem sem path param: só o sort pode ser inválido.
        String listing = responses(doc, "/universities", "get").path("400").path("description").asString();
        assertTrue(listing.contains("'sort'"), listing);
        assertFalse(listing.contains("identifier"), listing);

        // Rota por id, não paginada: só o identificador.
        String byId = responses(doc, "/universities/{id}", "get").path("400").path("description").asString();
        assertTrue(byId.contains("identifier"), byId);
        assertFalse(byId.contains("'sort'"), byId);

        // Listagem por pai: as duas causas existem, e a descrição cita as duas.
        String byParent = responses(doc, "/teachers/by-department/{departmentId}", "get")
                .path("400").path("description").asString();
        assertTrue(byParent.contains("identifier"), byParent);
        assertTrue(byParent.contains("'sort'"), byParent);
    }

    @Test
    void listByParentEndpoint_ShouldDocument404_WhenParentMissing() {
        // GET by-parent valida o pai via existsById -> 404; o by-department também é paginado -> 400.
        JsonNode byDepartment = responses(apiDocs(), "/teachers/by-department/{departmentId}", "get");
        assertTrue(byDepartment.has("404"));
        assertTrue(byDepartment.has("400"));
    }

    @Test
    void createEndpoint_ShouldDocument404_WhenReferencedFkMissing() {
        // POST de create resolve FK via findById -> 404 quando o recurso referenciado não existe.
        assertTrue(responses(apiDocs(), "/students", "post").has("404"));
    }

    @Test
    void headType_ShouldBeResponseOnly_BecauseTheServerDerivesIt() {
        // A categoria do chefe vem de qual tabela filha da herança JOINED tem a linha, não do payload: se o
        // campo aparecesse no request, o cliente poderia declarar um tipo que contradiz a FK.
        JsonNode schemas = apiDocs().path("components").path("schemas");

        assertTrue(schemas.path("DepartmentResponseDTO").path("properties").has("headType"));
        assertFalse(schemas.path("DepartmentRequestDTO").path("properties").has("headType"));
    }

    @Test
    void dtoSchemas_ShouldExposeFieldDescriptionsAndExamples() {
        // Prova que o @Schema dos DTOs chega ao contrato: a propriedade name do UniversityRequestDTO
        // (um request) e do UniversityResponseDTO (um response) traz description e examples não vazios.
        // É 'examples', no plural: a OpenAPI 3.1 — a versão que este documento declara — depreciou o
        // 'example' singular do Schema Object em favor da palavra-chave do JSON Schema.
        JsonNode schemas = apiDocs().path("components").path("schemas");

        JsonNode requestName = schemas.path("UniversityRequestDTO").path("properties").path("name");
        assertFalse(requestName.path("description").asString().isBlank());
        assertFalse(requestName.path("examples").path(0).asString().isBlank());

        JsonNode responseName = schemas.path("UniversityResponseDTO").path("properties").path("name");
        assertFalse(responseName.path("description").asString().isBlank());
        assertFalse(responseName.path("examples").path(0).asString().isBlank());
    }
}
