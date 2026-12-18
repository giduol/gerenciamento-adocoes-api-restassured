package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.Config;
import io.github.go.adocoes.support.Dados;
import io.github.go.adocoes.support.Sessao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.*;

@DisplayName("Autenticação")
class AutenticacaoTest {

    @Test
    @DisplayName("GET /auth/csrf é público e devolve o cabeçalho e o token")
    void csrfPublico() {
        Sessao.semSessao()
                .get("/auth/csrf")
                .then()
                .statusCode(200)
                .cookie("XSRF-TOKEN", not(emptyOrNullString()))
                .body("headerName", equalTo("X-XSRF-TOKEN"))
                .body("token", not(emptyOrNullString()));
    }

    @Test
    @DisplayName("login com credenciais válidas devolve o usuário e os papéis")
    void loginValido() {
        Sessao.anonima()
                .login(Config.USERNAME, Config.PASSWORD)
                .then()
                .statusCode(200)
                .cookie("JSESSIONID", not(emptyOrNullString()))
                .body("username", equalToIgnoringCase(Config.USERNAME))
                .body("papeis", isA(java.util.List.class));
    }

    @Test
    @DisplayName("login com senha errada devolve 401")
    void loginSenhaErrada() {
        Sessao.anonima()
                .login(Config.USERNAME, "senha-errada-" + System.nanoTime())
                .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("login com usuário inexistente devolve 401")
    void loginUsuarioInexistente() {
        Sessao.anonima()
                .login("usuario-que-nao-existe-" + System.nanoTime(), "qualquer")
                .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("login com usuário ou senha em branco devolve 400")
    void loginEmBranco() {
        Sessao.anonima()
                .login("", "")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("login sem o token CSRF é recusado com 403")
    void loginSemCsrf() {
        Sessao.semSessao()
                .body(Map.of("username", Config.USERNAME, "password", Config.PASSWORD))
                .post("/auth/login")
                .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("GET /auth/me sem sessão devolve 401")
    void meSemSessao() {
        Sessao.semSessao()
                .get("/auth/me")
                .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("GET /auth/me com sessão devolve o usuário logado")
    void meComSessao() {
        Sessao.autenticada().requisicao()
                .get("/auth/me")
                .then()
                .statusCode(200)
                .body("username", equalToIgnoringCase(Config.USERNAME));
    }

    @Test
    @DisplayName("rotas de negócio exigem sessão (401)")
    void rotaProtegidaSemSessao() {
        Sessao.semSessao()
                .get("/ongs")
                .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("escrita com sessão válida mas sem o cabeçalho CSRF é recusada com 403")
    void escritaSemCabecalhoCsrf() {
        var sessao = Sessao.anonima();
        sessao.login(Config.USERNAME, Config.PASSWORD).then().statusCode(200);

        Sessao.semSessao()
                .cookie("JSESSIONID", sessao.cookies().get("JSESSIONID"))
                .body(Dados.ong())
                .post("/ongs")
                .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("logout encerra a sessão")
    void logout() {
        var sessao = Sessao.anonima();
        sessao.login(Config.USERNAME, Config.PASSWORD).then().statusCode(200);

        sessao.requisicao().post("/auth/logout").then().statusCode(204);

        sessao.requisicao().get("/auth/me").then().statusCode(401);
    }
}
