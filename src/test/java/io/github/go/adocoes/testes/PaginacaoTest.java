package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.TesteApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

@DisplayName("Paginação das listagens")
class PaginacaoTest extends TesteApi {

    @BeforeEach
    void garantirRegistros() {
        // Duas adoções completas: pelo menos 2 registros em cada listagem.
        massa.adocao();
        massa.adocao();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("sem page e size devolve um array com todos os registros")
    void semParametrosDevolveArray(String caminho) {
        Object corpo = api().get(caminho)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .get("$");

        assertThat(corpo).isInstanceOf(List.class);
        assertThat((List<?>) corpo).hasSizeGreaterThanOrEqualTo(2);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("com page e size devolve uma página no formato esperado")
    void comParametrosDevolvePagina(String caminho) {
        var pagina = api().queryParam("page", 0).queryParam("size", 1)
                .get(caminho)
                .then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/pagina.json"))
                .body("page", equalTo(0))
                .body("size", equalTo(1))
                .body("content", hasSize(1))
                .extract()
                .jsonPath();

        long total = pagina.getLong("totalElements");
        assertThat(total).isGreaterThanOrEqualTo(2);
        assertThat(pagina.getInt("totalPages")).isEqualTo((int) total);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("só com page usa o tamanho padrão de 20")
    void tamanhoPadrao(String caminho) {
        api().queryParam("page", 0)
                .get(caminho)
                .then()
                .statusCode(200)
                .body("size", equalTo(20))
                .body("content.size()", lessThanOrEqualTo(20));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("só com size começa na página 0")
    void paginaPadrao(String caminho) {
        api().queryParam("size", 5)
                .get(caminho)
                .then()
                .statusCode(200)
                .body("page", equalTo(0))
                .body("size", equalTo(5));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("a página vem ordenada por id")
    void ordenadaPorId(String caminho) {
        List<Long> ids = api().queryParam("size", 100)
                .get(caminho)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("content.id", Long.class);

        assertThat(ids).isSorted();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("páginas consecutivas não repetem registros")
    void paginasNaoSeRepetem(String caminho) {
        long primeira = api().queryParam("page", 0).queryParam("size", 1)
                .get(caminho).then().statusCode(200)
                .extract().jsonPath().getLong("content[0].id");
        long segunda = api().queryParam("page", 1).queryParam("size", 1)
                .get(caminho).then().statusCode(200)
                .extract().jsonPath().getLong("content[0].id");

        assertThat(segunda).isGreaterThan(primeira);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("página além do fim devolve content vazio")
    void paginaAlemDoFim(String caminho) {
        api().queryParam("page", 1_000_000).queryParam("size", 100)
                .get(caminho)
                .then()
                .statusCode(200)
                .body("content", empty())
                .body("page", equalTo(1_000_000));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("size 100 é o máximo aceito")
    void tamanhoMaximo(String caminho) {
        api().queryParam("size", 100).get(caminho).then().statusCode(200).body("size", equalTo(100));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("page negativa devolve 400 no campo page")
    void paginaNegativa(String caminho) {
        api().queryParam("page", -1)
                .get(caminho)
                .then()
                .statusCode(400)
                .body(matchesJsonSchemaInClasspath("schemas/erro-validacao.json"))
                .body("camposInvalidos.campo", contains("page"))
                .body("camposInvalidos[0].mensagem", equalTo("A página deve ser maior ou igual a 0."));
    }

    @ParameterizedTest(name = "{0} size={1}")
    @DisplayName("size fora de 1..100 devolve 400 no campo size")
    @CsvSource({
            "/ongs, 0", "/ongs, 101",
            "/animais, 0", "/animais, 101",
            "/adotantes, 0", "/adotantes, 101",
            "/adocoes, 0", "/adocoes, 101"
    })
    void tamanhoInvalido(String caminho, int size) {
        api().queryParam("size", size)
                .get(caminho)
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("size"))
                .body("camposInvalidos[0].mensagem", equalTo("O tamanho da página deve estar entre 1 e 100."));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/ongs", "/animais", "/adotantes", "/adocoes"})
    @DisplayName("page e size inválidos juntos devolvem os dois erros")
    void doisErros(String caminho) {
        api().queryParam("page", -1).queryParam("size", 0)
                .get(caminho)
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", containsInAnyOrder("page", "size"));
    }
}
