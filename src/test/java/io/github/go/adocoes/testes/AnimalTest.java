package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.Dados;
import io.github.go.adocoes.support.Dados.AnimalForm;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.Matchers.*;

@DisplayName("Animais")
class AnimalTest extends CadastroBasicoTest<AnimalForm> {

    @Override
    protected String caminho() {
        return "/animais";
    }

    @Override
    protected AnimalForm novoForm() {
        return Dados.animal();
    }

    @Override
    protected AnimalForm comNome(AnimalForm form, String nome) {
        return form.comNome(nome);
    }

    @Override
    protected String nome(AnimalForm form) {
        return form.name();
    }

    @Override
    protected String mensagemNomeDuplicado() {
        return "Já existe um animal com esse nome.";
    }

    @Override
    protected String mensagemExclusaoBloqueada() {
        return "Não é possível excluir: existem adoções vinculadas a este animal.";
    }

    @Override
    protected long idNaAdocao(JsonPath adocao) {
        return adocao.getLong("animal.id");
    }

    @Override
    protected String schema() {
        return "schemas/animal.json";
    }

    @Test
    @DisplayName("criar devolve os campos enviados")
    void criarDevolveCampos() {
        AnimalForm form = Dados.animal();

        long id = api().body(form)
                .post(caminho())
                .then()
                .statusCode(201)
                .body("species", equalTo(form.species()))
                .body("breed", equalTo(form.breed()))
                .body("specialCharacteristics", equalTo(form.specialCharacteristics()))
                .body("knownDiseases", nullValue())
                .body("birthDate", notNullValue())
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal(caminho() + "/" + id);
    }

    @Test
    @DisplayName("só nome e espécie são obrigatórios")
    void somenteNomeEEspecieObrigatorios() {
        var form = new AnimalForm(Dados.nomeUnico("RA Animal"), "Cachorro", null, null, null, null);

        long id = api().body(form)
                .post(caminho())
                .then()
                .statusCode(201)
                .body("name", equalTo(form.name()))
                .body("species", equalTo(form.species()))
                .body("birthDate", nullValue())
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal(caminho() + "/" + id);
    }

    @ParameterizedTest(name = "\"{0}\"")
    @NullSource
    @ValueSource(strings = {"", "  "})
    @DisplayName("criar sem espécie devolve 400")
    void criarSemEspecie(String especie) {
        AnimalForm form = Dados.animal();
        var semEspecie = new AnimalForm(form.name(), especie, form.birthDate(), form.breed(),
                form.specialCharacteristics(), form.knownDiseases());

        api().body(semEspecie)
                .post(caminho())
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("data de nascimento em formato inválido devolve 400")
    void dataNascimentoInvalida() {
        AnimalForm form = Dados.animal();
        var invalido = new AnimalForm(form.name(), form.species(), "15/03/2022", form.breed(),
                form.specialCharacteristics(), form.knownDiseases());

        api().body(invalido)
                .post(caminho())
                .then()
                .statusCode(400);
    }
}
