package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.Dados;
import io.github.go.adocoes.support.Dados.OngForm;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@DisplayName("ONGs")
class OngTest extends CadastroBasicoTest<OngForm> {

    @Override
    protected String caminho() {
        return "/ongs";
    }

    @Override
    protected OngForm novoForm() {
        return Dados.ong();
    }

    @Override
    protected OngForm comNome(OngForm form, String nome) {
        return form.comNome(nome);
    }

    @Override
    protected String nome(OngForm form) {
        return form.name();
    }

    @Override
    protected String mensagemNomeDuplicado() {
        return "Já existe uma ong com esse nome.";
    }

    @Override
    protected String mensagemExclusaoBloqueada() {
        return "Não é possível excluir: existem adoções vinculadas a esta ong.";
    }

    @Override
    protected long idNaAdocao(JsonPath adocao) {
        return adocao.getLong("ong.id");
    }

    @Override
    protected String schema() {
        return "schemas/ong.json";
    }

    @Test
    @DisplayName("criar devolve todos os campos enviados")
    void criarDevolveCampos() {
        OngForm form = Dados.ong();

        long id = api().body(form)
                .post(caminho())
                .then()
                .statusCode(201)
                .body("cnpj", equalTo(form.cnpj()))
                .body("email", equalTo(form.email()))
                .body("contact", equalTo(form.contact()))
                .body("phone", equalTo(form.phone()))
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal(caminho() + "/" + id);
    }

    @Test
    @DisplayName("CNPJ é opcional")
    void cnpjOpcional() {
        OngForm form = Dados.ong();
        OngForm semCnpj = new OngForm(form.name(), null, form.email(), form.contact(), form.phone());

        long id = api().body(semCnpj)
                .post(caminho())
                .then()
                .statusCode(201)
                .body("cnpj", nullValue())
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal(caminho() + "/" + id);
    }

    @Test
    @DisplayName("criar sem e-mail, contato ou telefone devolve 400")
    void camposObrigatorios() {
        OngForm form = Dados.ong();

        api().body(new OngForm(form.name(), form.cnpj(), null, form.contact(), form.phone()))
                .post(caminho()).then().statusCode(400);
        api().body(new OngForm(form.name(), form.cnpj(), form.email(), null, form.phone()))
                .post(caminho()).then().statusCode(400);
        api().body(new OngForm(form.name(), form.cnpj(), form.email(), form.contact(), null))
                .post(caminho()).then().statusCode(400);
    }
}
