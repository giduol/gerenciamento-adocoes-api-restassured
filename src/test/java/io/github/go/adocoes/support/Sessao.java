package io.github.go.adocoes.support;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.Map;

import static io.restassured.RestAssured.given;

/**
 * Uma sessão HTTP com a API (cookies + token CSRF), como a de um usuário no navegador.
 * A API usa sessão por cookie e exige o cabeçalho X-XSRF-TOKEN em POST, PUT e DELETE.
 */
public final class Sessao {

    static {
        Config.garantirAlvoLocal();
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    private static Sessao padrao;

    private final SessaoFilter filtro = new SessaoFilter();

    private Sessao() {
    }

    /** Sessão autenticada com o usuário configurado, compartilhada por todos os testes. */
    public static synchronized Sessao autenticada() {
        if (padrao == null) {
            var sessao = anonima();
            sessao.login(Config.USERNAME, Config.PASSWORD)
                    .then()
                    .statusCode(200);
            padrao = sessao;
        }
        return padrao;
    }

    /** Sessão nova, sem login, mas já com o token CSRF (necessário até para o POST de login). */
    public static Sessao anonima() {
        var sessao = new Sessao();
        sessao.atualizarCsrf();
        return sessao;
    }

    /** Especificação base sem sessão nenhuma: sem cookies e sem token CSRF. */
    public static RequestSpecification semSessao() {
        return given().spec(especificacaoBase());
    }

    /** Ponto de partida das requisições desta sessão. */
    public RequestSpecification requisicao() {
        return given().spec(especificacaoBase()).filter(filtro);
    }

    public Response login(String username, String password) {
        Response response = requisicao()
                .body(Map.of("username", username, "password", password))
                .post("/auth/login");
        if (response.statusCode() == 200) {
            // O id da sessão muda no login; renova o token para mantê-lo alinhado à sessão nova.
            atualizarCsrf();
        }
        return response;
    }

    public Map<String, String> cookies() {
        return filtro.cookies();
    }

    private void atualizarCsrf() {
        var corpo = requisicao()
                .get("/auth/csrf")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath();
        filtro.csrf(corpo.getString("headerName"), corpo.getString("token"));
    }

    private static RequestSpecification especificacaoBase() {
        return new RequestSpecBuilder()
                .setBaseUri(Config.BASE_URL)
                .setContentType(ContentType.JSON)
                // O Rest Assured abre uma conexão por requisição e a API aceita só 30 ao mesmo tempo
                // (server.tomcat.max-connections). Sem fechar, os testes travam 60 s a cada 30 requisições.
                .addHeader("Connection", "close")
                .build();
    }
}
