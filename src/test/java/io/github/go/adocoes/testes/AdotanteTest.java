package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.Dados;
import io.github.go.adocoes.support.Dados.AdotanteForm;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.equalTo;

@DisplayName("Adotantes")
class AdotanteTest extends CadastroBasicoTest<AdotanteForm> {

    @Override
    protected String caminho() {
        return "/adotantes";
    }

    @Override
    protected AdotanteForm novoForm() {
        return Dados.adotante();
    }

    @Override
    protected AdotanteForm comNome(AdotanteForm form, String nome) {
        return form.comNome(nome);
    }

    @Override
    protected String nome(AdotanteForm form) {
        return form.name();
    }

    @Override
    protected String mensagemNomeDuplicado() {
        return "Já existe um adotante com esse nome.";
    }

    @Override
    protected String mensagemExclusaoBloqueada() {
        return "Não é possível excluir: existem adoções vinculadas a este adotante.";
    }

    @Override
    protected long idNaAdocao(JsonPath adocao) {
        return adocao.getLong("adotante.id");
    }

    @Override
    protected String schema() {
        return "schemas/adotante.json";
    }

    @Test
    @DisplayName("criar devolve todos os campos enviados")
    void criarDevolveCampos() {
        AdotanteForm form = Dados.adotante();

        long id = api().body(form)
                .post(caminho())
                .then()
                .statusCode(201)
                .body("cpf", equalTo(form.cpf()))
                .body("address", equalTo(form.address()))
                .body("email", equalTo(form.email()))
                .body("phone", equalTo(form.phone()))
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal(caminho() + "/" + id);
    }

    @Test
    @DisplayName("criar sem CPF, endereço, e-mail ou telefone devolve 400")
    void camposObrigatorios() {
        AdotanteForm f = Dados.adotante();

        api().body(new AdotanteForm(f.name(), null, f.address(), f.email(), f.phone()))
                .post(caminho()).then().statusCode(400);
        api().body(new AdotanteForm(f.name(), f.cpf(), null, f.email(), f.phone()))
                .post(caminho()).then().statusCode(400);
        api().body(new AdotanteForm(f.name(), f.cpf(), f.address(), null, f.phone()))
                .post(caminho()).then().statusCode(400);
        api().body(new AdotanteForm(f.name(), f.cpf(), f.address(), f.email(), null))
                .post(caminho()).then().statusCode(400);
    }
}
