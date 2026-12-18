package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.TesteApi;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Cenários comuns aos cadastros de ONG, animal e adotante, que têm o mesmo contrato:
 * CRUD completo, nome único e exclusão bloqueada quando há adoção vinculada.
 * Cada subclasse informa o recurso e acrescenta os cenários próprios.
 */
abstract class CadastroBasicoTest<F> extends TesteApi {

    /** Ex.: "/ongs". */
    protected abstract String caminho();

    protected abstract F novoForm();

    protected abstract F comNome(F form, String nome);

    protected abstract String nome(F form);

    /** Mensagem devolvida quando já existe um registro com o mesmo nome. */
    protected abstract String mensagemNomeDuplicado();

    /** Mensagem devolvida ao excluir um registro usado em uma adoção. */
    protected abstract String mensagemExclusaoBloqueada();

    /** Id do registro deste recurso que a adoção referencia. */
    protected abstract long idNaAdocao(JsonPath adocao);

    protected abstract String schema();

    protected JsonPath criar(F form) {
        JsonPath criado = api().body(form)
                .post(caminho())
                .then()
                .statusCode(201)
                .extract()
                .jsonPath();
        massa.excluirAoFinal(caminho() + "/" + criado.getLong("id"));
        return criado;
    }

    @Test
    @DisplayName("criar devolve 201 com o registro e o contrato esperado")
    void criar() {
        F form = novoForm();

        long id = api().body(form)
                .post(caminho())
                .then()
                .statusCode(201)
                .body(matchesJsonSchemaInClasspath(schema()))
                .body("id", notNullValue())
                .body("name", equalTo(nome(form)))
                .body("registrationDate", notNullValue())
                .extract()
                .jsonPath()
                .getLong("id");
        massa.excluirAoFinal(caminho() + "/" + id);
    }

    @Test
    @DisplayName("obter por id devolve o registro criado")
    void obterPorId() {
        F form = novoForm();
        long id = criar(form).getLong("id");

        api().get(caminho() + "/{id}", id)
                .then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath(schema()))
                .body("id", equalTo((int) id))
                .body("name", equalTo(nome(form)));
    }

    @Test
    @DisplayName("listar sem paginação devolve um array que inclui o registro criado")
    void listar() {
        long id = criar(novoForm()).getLong("id");

        var ids = api().get(caminho())
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("id", Long.class);

        assertThat(ids).contains(id);
    }

    @Test
    @DisplayName("atualizar devolve 200 com o registro alterado, e a alteração persiste")
    void atualizar() {
        long id = criar(novoForm()).getLong("id");
        F alterado = novoForm();

        api().body(alterado)
                .put(caminho() + "/{id}", id)
                .then()
                .statusCode(200)
                .body("id", equalTo((int) id))
                .body("name", equalTo(nome(alterado)));

        api().get(caminho() + "/{id}", id)
                .then()
                .statusCode(200)
                .body("name", equalTo(nome(alterado)));
    }

    @Test
    @DisplayName("atualizar mantendo o próprio nome é permitido")
    void atualizarMantendoNome() {
        F form = novoForm();
        long id = criar(form).getLong("id");

        api().body(form)
                .put(caminho() + "/{id}", id)
                .then()
                .statusCode(200)
                .body("name", equalTo(nome(form)));
    }

    @Test
    @DisplayName("criar com nome já existente devolve 400 no campo name")
    void criarNomeDuplicado() {
        F existente = novoForm();
        criar(existente);

        api().body(comNome(novoForm(), nome(existente)))
                .post(caminho())
                .then()
                .statusCode(400)
                .body(matchesJsonSchemaInClasspath("schemas/erro-validacao.json"))
                .body("camposInvalidos.campo", hasItem("name"))
                .body("camposInvalidos.mensagem", hasItem(mensagemNomeDuplicado()));
    }

    @Test
    @DisplayName("atualizar para o nome de outro registro devolve 400 no campo name")
    void atualizarNomeDuplicado() {
        F outro = novoForm();
        criar(outro);
        long id = criar(novoForm()).getLong("id");

        api().body(comNome(novoForm(), nome(outro)))
                .put(caminho() + "/{id}", id)
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", hasItem("name"))
                .body("camposInvalidos.mensagem", hasItem(mensagemNomeDuplicado()));
    }

    @Test
    @DisplayName("criar sem nome devolve 400")
    void criarSemNome() {
        api().body(comNome(novoForm(), "  "))
                .post(caminho())
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("criar com corpo vazio devolve 400")
    void criarCorpoVazio() {
        api().body(Map.of())
                .post(caminho())
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("obter id inexistente devolve 404 com o erro padrão")
    void obterInexistente() {
        api().get(caminho() + "/{id}", ID_INEXISTENTE)
                .then()
                .statusCode(404)
                .body(matchesJsonSchemaInClasspath("schemas/erro-padrao.json"))
                .body("status", equalTo(404))
                .body("error", equalTo("Resource not found"))
                .body("message", equalTo("Registro não encontrado"))
                .body("path", equalTo(caminho() + "/" + ID_INEXISTENTE));
    }

    @Test
    @DisplayName("atualizar id inexistente devolve 404")
    void atualizarInexistente() {
        api().body(novoForm())
                .put(caminho() + "/{id}", ID_INEXISTENTE)
                .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("excluir devolve 204 e o registro deixa de existir")
    void excluir() {
        long id = criar(novoForm()).getLong("id");

        api().delete(caminho() + "/{id}", id).then().statusCode(204);

        api().get(caminho() + "/{id}", id).then().statusCode(404);
    }

    @Test
    @DisplayName("excluir id inexistente devolve 404")
    void excluirInexistente() {
        api().delete(caminho() + "/{id}", ID_INEXISTENTE).then().statusCode(404);
    }

    @Test
    @DisplayName("excluir registro com adoção vinculada devolve 400 e mantém o registro")
    void excluirComAdocaoVinculada() {
        long id = idNaAdocao(massa.adocao());

        api().delete(caminho() + "/{id}", id)
                .then()
                .statusCode(400)
                .body(matchesJsonSchemaInClasspath("schemas/erro-padrao.json"))
                .body("error", equalTo("Database error"))
                .body("message", equalTo(mensagemExclusaoBloqueada()));

        api().get(caminho() + "/{id}", id).then().statusCode(200);
    }
}
