package com.wxrley.universityapi.config;

import com.wxrley.universityapi.exception.ApiProblemDetail;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * Customiza a documentação OpenAPI gerada pelo springdoc-openapi.
 *
 * Contribui dois beans que o springdoc auto-detecta para compor {@code /v3/api-docs} e a UI em
 * {@code /swagger-ui/index.html}:
 *
 * {@link #customOpenAPI} define título, versão (resolvida em build-time via resource filtering do
 * placeholder {@code @project.version@} em {@code application.properties}), descrição e o security scheme
 * {@code bearer-jwt} (HTTP Bearer / JWT no header {@code Authorization}, espelhando o que o
 * {@code JwtAuthenticationFilter} consome). O scheme é aplicado globalmente via {@link SecurityRequirement},
 * então todo endpoint aparece com o cadeado de JWT exigido (botão Authorize) — exceto os públicos, liberados
 * pelo customizer abaixo.
 *
 * {@link #errorResponsesCustomizer} mantém a documentação de erro fiel ao comportamento real, num único
 * lugar (espelhando o {@code SecurityConfig}) em vez de repetir anotações em dezenas de endpoints: injeta 401
 * — com o desafio {@code WWW-Authenticate} que o acompanha — em todo endpoint autenticado, 403 nas operações
 * que exigem ADMIN (toda escrita e todo {@code /users}) e 400 em quem tem path param ou paginação, anula o
 * security dos endpoints públicos {@code /auth/**} (sem cadeado) e faz toda resposta de erro referenciar o
 * schema do {@link ApiProblemDetail}. Os 404/409/429, que variam por recurso ou endpoint, ficam declarados
 * explicitamente nos controllers via {@code @ApiResponse}.
 */
@Configuration
public class OpenApiConfig {

    // Descrição única do Location nas oito criações, pela mesma razão das constantes de ETag/If-Match no
    // ETagUtils: o header sai de oito controllers, e a constante é o que garante que os oito continuem
    // dizendo a mesma coisa. Mora aqui, e não ao lado daquelas duas, porque o Location não tem classe de
    // mecanismo — cada controller o monta com o ServletUriComponentsBuilder.
    public static final String LOCATION_DESCRIPTION = "URL of the created resource";

    // Descrição única do desafio do 401, pelo mesmo motivo do Location: o header é declarado em dois lugares
    // — aqui, para os endpoints autenticados, e à mão no @ApiResponse do login, a única rota pública que
    // também responde 401.
    public static final String WWW_AUTHENTICATE_DESCRIPTION = "Authentication scheme accepted by the API";

    // Prefixos que espelham a matriz de autorização do SecurityConfig.
    private static final String PUBLIC_PATH_PREFIX = "/auth";   // permitAll -> sem JWT, sem cadeado
    private static final String ADMIN_PATH_PREFIX = "/users";   // ADMIN-only inclusive em GET
    // Media type da RFC 9457, e não application/json: é o que o Spring MVC emite ao escrever um
    // ProblemDetail, então documentar json faria o contrato divergir da resposta real.
    private static final String PROBLEM_MEDIA_TYPE = "application/problem+json";
    private static final String ERROR_SCHEMA_REF = "#/components/schemas/ApiProblemDetail";

    @Bean
    public OpenAPI customOpenAPI(@Value("${app.version:unknown}") String appVersion) {
        return new OpenAPI()
                .info(new Info()
                        .title("University API")
                        .version(appVersion)
                        .description("University Management API"))
                .addSecurityItem(new SecurityRequirement().addList("bearer-jwt"))
                .components(new Components()
                        .addSecuritySchemes("bearer-jwt",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .in(SecurityScheme.In.HEADER)
                                        .name("Authorization")));
    }

    /**
     * Completa cada operação com as respostas de erro transversais, depois que o springdoc gera o modelo.
     *
     * 401 e 403 são uniformes (decorrem da matriz fixa do {@code SecurityConfig}: tudo exige JWT; escrita e
     * {@code /users} exigem ADMIN), então entram aqui — sem risco de serem esquecidos num endpoint novo. O
     * 400 de parâmetro inválido também é uniforme, por duas causas independentes do endpoint: um identificador
     * de rota que não converte para UUID ({@code MethodArgumentTypeMismatchException}) e um {@code sort} por
     * propriedade inexistente ({@code PropertyReferenceException}). É injetado em quem tem path param ou expõe
     * {@code Pageable}, nomeando só a causa que se aplica àquela rota. Os públicos {@code /auth/**} têm o
     * security anulado para não exibir cadeado. Por
     * fim, toda resposta de erro (4xx/5xx) passa a referenciar o schema do {@link ApiProblemDetail}, inclusive os
     * 400/404/409/429 que os controllers declaram só com código e descrição. Os 409/429 e os 404 (que variam
     * por recurso) não são adicionados aqui — ficam explícitos nos controllers.
     */
    @Bean
    public GlobalOpenApiCustomizer errorResponsesCustomizer() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            // Registra o schema do corpo de erro em components uma vez, para as respostas o referenciarem
            // via $ref. O converter vai em modo 3.1 (o argumento true), que é a versão que o documento
            // declara: em 3.0 o palavra-chave examples das @Schema é descartada em silêncio, e a descrição
            // do array errors ainda vazava para o items.
            ModelConverters.getInstance(true).readAll(ApiProblemDetail.class).forEach(openApi.getComponents()::addSchemas);

            openApi.getPaths().forEach((path, pathItem) ->
                    pathItem.readOperationsMap().forEach((httpMethod, operation) -> {
                        ApiResponses responses = operation.getResponses();
                        if (responses == null) {
                            return;
                        }

                        if (matchesPrefix(path, PUBLIC_PATH_PREFIX)) {
                            // Endpoint público: anula o SecurityRequirement global (root). Uma lista vazia
                            // (não null) é como a spec OpenAPI representa endpoint sem autenticação —
                            // remove o cadeado JWT.
                            operation.setSecurity(new ArrayList<>());
                        } else {
                            // Autenticado: 401 sempre; 403 onde ADMIN é exigido (escrita ou /users).
                            addUnauthorizedResponseIfAbsent(responses);
                            boolean write = httpMethod == PathItem.HttpMethod.POST
                                    || httpMethod == PathItem.HttpMethod.PUT
                                    || httpMethod == PathItem.HttpMethod.PATCH
                                    || httpMethod == PathItem.HttpMethod.DELETE;
                            if (write || matchesPrefix(path, ADMIN_PATH_PREFIX)) {
                                addErrorResponseIfAbsent(responses, "403",
                                        "The ADMIN role is required for this operation");
                            }
                        }

                        // Duas causas de 400 que independem do endpoint: identificador malformado no path
                        // (MethodArgumentTypeMismatchException) e 'sort' por propriedade inexistente
                        // (PropertyReferenceException). A descrição nomeia só a(s) que se aplica(m) à rota.
                        boolean hasPathParameter = hasPathParameter(operation);
                        boolean hasPageable = hasPageableParameter(operation);
                        if (hasPathParameter || hasPageable) {
                            addErrorResponseIfAbsent(responses, "400",
                                    invalidParameterDescription(hasPathParameter, hasPageable));
                        }

                        // Fixa o corpo de erro em toda resposta 4xx/5xx, sobrescrevendo o content que estiver
                        // lá. A sobrescrita é incondicional porque um @ApiResponse declarado no controller
                        // sem 'content' não chega aqui vazio: o springdoc já o preencheu com o schema de
                        // sucesso da operação, sob '*/*'.
                        responses.forEach((code, response) -> {
                            if (isClientOrServerError(code)) {
                                response.setContent(errorContent());
                            }
                        });

                        // Por último, a ordem: o Swagger UI percorre as respostas na ordem de inserção do mapa,
                        // e as injetadas acima entram depois das declaradas no controller — sem esta linha uma
                        // rota lista 428 antes de 401. Ordenar aqui, e não nos controllers, é o que alcança
                        // também as que este customizer acrescenta.
                        operation.setResponses(sortedByStatus(responses));
                    }));
        };
    }

    // Casa a semântica Ant de "/prefix/**" do SecurityConfig: o próprio prefixo ou qualquer subpath.
    // Evita que um startsWith() largo trate rotas irmãs (ex.: /authors, /userstats) como público/ADMIN.
    private boolean matchesPrefix(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    // Endpoints paginados expõem o Pageable como query params (page/size/sort) via @ParameterObject;
    // a presença de "page"/"sort" marca o endpoint que pode devolver 400 num sort por propriedade inexistente.
    private boolean hasPageableParameter(Operation operation) {
        if (operation.getParameters() == null) {
            return false;
        }
        return operation.getParameters().stream()
                .anyMatch(p -> "sort".equals(p.getName()) || "page".equals(p.getName()));
    }

    // Todo id de rota é UUID: um valor que não converte (ex.: /universities/abc) vira 400 antes de chegar ao
    // controller. Vale para qualquer rota com path param, então é regra de conjunto, não anotação por rota.
    private boolean hasPathParameter(Operation operation) {
        if (operation.getParameters() == null) {
            return false;
        }
        return operation.getParameters().stream().anyMatch(p -> "path".equals(p.getIn()));
    }

    // Nomeia só as causas que a rota tem: as duas mensagens de runtime são distintas, e citar 'sort' numa
    // rota sem paginação (ou o identificador numa listagem sem path param) documentaria o que não acontece.
    private String invalidParameterDescription(boolean hasPathParameter, boolean hasPageable) {
        if (hasPathParameter && hasPageable) {
            return "Invalid request parameter (e.g. a malformed identifier in the URL or an unknown 'sort' property)";
        }
        return hasPathParameter
                ? "Invalid request parameter (e.g. a malformed identifier in the URL)"
                : "Invalid request parameter (e.g. an unknown 'sort' property)";
    }

    // Documenta uma resposta de erro apenas se o código ainda não estiver presente, preservando o que o
    // controller declarou explicitamente.
    private void addErrorResponseIfAbsent(ApiResponses responses, String code, String description) {
        if (!responses.containsKey(code)) {
            responses.addApiResponse(code, new ApiResponse().description(description).content(errorContent()));
        }
    }

    // Documenta o 401 junto com o desafio que o CustomAuthenticationEntryPoint devolve: a RFC 9110 §15.5.2
    // exige um WWW-Authenticate em toda resposta 401, e o contrato tem de anunciar o header que a resposta
    // traz — mesma razão do Location e do ETag nas criações. Fica fora do addErrorResponseIfAbsent porque é
    // o único erro injetado que publica header próprio.
    private void addUnauthorizedResponseIfAbsent(ApiResponses responses) {
        if (!responses.containsKey("401")) {
            responses.addApiResponse("401", new ApiResponse()
                    .description("Authentication is required or the token is missing or invalid")
                    .content(errorContent())
                    .addHeaderObject(HttpHeaders.WWW_AUTHENTICATE, new Header()
                            .description(WWW_AUTHENTICATE_DESCRIPTION)
                            .schema(new StringSchema())));
        }
    }

    // Reconstrói o mapa em ordem crescente de status. É um LinkedHashMap: a ordem de inserção é a que sai no
    // JSON e a que a UI exibe, então recriar é o jeito de reordenar.
    private ApiResponses sortedByStatus(ApiResponses responses) {
        ApiResponses sorted = new ApiResponses();
        responses.entrySet().stream()
                .sorted(Comparator.comparingInt(entry -> statusOrder(entry.getKey())))
                .forEach(entry -> sorted.addApiResponse(entry.getKey(), entry.getValue()));
        return sorted;
    }

    // O código como número para ordenar; "default" e qualquer chave não numérica da spec vão para o fim.
    private int statusOrder(String code) {
        return code.length() == 3 && code.chars().allMatch(Character::isDigit)
                ? Integer.parseInt(code)
                : Integer.MAX_VALUE;
    }

    // True para códigos de erro HTTP (4xx/5xx); ignora "default" e respostas 2xx/3xx.
    private boolean isClientOrServerError(String code) {
        return code.length() == 3 && (code.charAt(0) == '4' || code.charAt(0) == '5');
    }

    // Corpo application/problem+json apontando para o schema nomeado ApiProblemDetail (em components).
    private Content errorContent() {
        return new Content().addMediaType(PROBLEM_MEDIA_TYPE,
                new MediaType().schema(new Schema<>().$ref(ERROR_SCHEMA_REF)));
    }
}
