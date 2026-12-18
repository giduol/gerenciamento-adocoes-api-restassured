package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.Dados;
import io.github.go.adocoes.support.Dados.AdocaoForm;
import io.github.go.adocoes.support.TesteApi;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

@DisplayName("Adoções")
class AdocaoTest extends TesteApi {

    private long ongId;
    private long animalId;
    private long adotanteId;

    @BeforeEach
    void criarCadastros() {
        ongId = massa.ong().getLong("id");
        animalId = massa.animal().getLong("id");
        adotanteId = massa.adotante().getLong("id");
    }

    private AdocaoForm form(String status) {
        return Dados.adocao(ongId, animalId, adotanteId, status);
    }

    private long criar(AdocaoForm form) {
        long id = api().body(form)
                .post("/adocoes")
                .then()
                .statusCode(201)
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal("/adocoes/" + id);
        return id;
    }

    @Test
    @DisplayName("criar devolve 201 com ONG, animal e adotante completos")
    void criar() {
        long id = api().body(form("PENDENTE"))
                .post("/adocoes")
                .then()
                .statusCode(201)
                .body(matchesJsonSchemaInClasspath("schemas/adocao.json"))
                .body("ong.id", equalTo((int) ongId))
                .body("animal.id", equalTo((int) animalId))
                .body("adotante.id", equalTo((int) adotanteId))
                .body("status", equalTo("PENDENTE"))
                .body("adoptionDate", notNullValue())
                .body("adoptionDocument", nullValue())
                .extract().jsonPath().getLong("id");
        massa.excluirAoFinal("/adocoes/" + id);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"PENDENTE", "APROVADA", "REJEITADA", "CANCELADA", "CONCLUIDA"})
    @DisplayName("aceita todos os status")
    void todosOsStatus(String status) {
        long id = criar(form(status));

        api().get("/adocoes/{id}", id).then().statusCode(200).body("status", equalTo(status));
    }

    @Test
    @DisplayName("status desconhecido devolve 400")
    void statusInvalido() {
        api().body(Map.of("ongId", ongId, "animalId", animalId, "adotanteId", adotanteId, "status", "XYZ"))
                .post("/adocoes")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("sem ONG, animal e adotante devolve 400 com os três campos")
    void camposObrigatorios() {
        api().body(Map.of("status", "PENDENTE"))
                .post("/adocoes")
                .then()
                .statusCode(400)
                .body(matchesJsonSchemaInClasspath("schemas/erro-validacao.json"))
                .body("camposInvalidos.campo", containsInAnyOrder("ongId", "animalId", "adotanteId"))
                .body("camposInvalidos.mensagem", hasItems(
                        "O ID da ONG é obrigatório.",
                        "O ID do animal é obrigatório.",
                        "O ID do adotante é obrigatório."));
    }

    @Test
    @DisplayName("ONG inexistente devolve 404")
    void ongInexistente() {
        api().body(Dados.adocao(ID_INEXISTENTE, animalId, adotanteId, "PENDENTE"))
                .post("/adocoes").then().statusCode(404);
    }

    @Test
    @DisplayName("animal inexistente devolve 404")
    void animalInexistente() {
        api().body(Dados.adocao(ongId, ID_INEXISTENTE, adotanteId, "PENDENTE"))
                .post("/adocoes").then().statusCode(404);
    }

    @Test
    @DisplayName("adotante inexistente devolve 404")
    void adotanteInexistente() {
        api().body(Dados.adocao(ongId, animalId, ID_INEXISTENTE, "PENDENTE"))
                .post("/adocoes").then().statusCode(404);
    }

    @Test
    @DisplayName("obter por id devolve a adoção")
    void obterPorId() {
        long id = criar(form("PENDENTE"));

        api().get("/adocoes/{id}", id)
                .then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/adocao.json"))
                .body("id", equalTo((int) id))
                .body("ong.id", equalTo((int) ongId));
    }

    @Test
    @DisplayName("listar inclui a adoção criada")
    void listar() {
        long id = criar(form("PENDENTE"));

        assertThat(api().get("/adocoes").then().statusCode(200).extract().jsonPath().getList("id", Long.class))
                .contains(id);
    }

    @Test
    @DisplayName("obter id inexistente devolve 404")
    void obterInexistente() {
        api().get("/adocoes/{id}", ID_INEXISTENTE)
                .then()
                .statusCode(404)
                .body("message", equalTo("Registro não encontrado"));
    }

    @Test
    @DisplayName("atualizar status devolve 200 com o registro alterado")
    void atualizarStatus() {
        long id = criar(form("PENDENTE"));

        api().body(form("APROVADA"))
                .put("/adocoes/{id}", id)
                .then()
                .statusCode(200)
                .body("id", equalTo((int) id))
                .body("status", equalTo("APROVADA"));

        api().get("/adocoes/{id}", id).then().body("status", equalTo("APROVADA"));
    }

    @Test
    @DisplayName("atualizar pode trocar o animal da adoção")
    void atualizarAnimal() {
        // Criado antes da adoção para ser excluído depois dela na limpeza.
        long outroAnimal = massa.animal().getLong("id");
        long id = criar(form("PENDENTE"));

        api().body(Dados.adocao(ongId, outroAnimal, adotanteId, "PENDENTE"))
                .put("/adocoes/{id}", id)
                .then()
                .statusCode(200)
                .body("animal.id", equalTo((int) outroAnimal));
    }

    @Test
    @DisplayName("atualizar id inexistente devolve 404")
    void atualizarInexistente() {
        api().body(form("APROVADA")).put("/adocoes/{id}", ID_INEXISTENTE).then().statusCode(404);
    }

    @Test
    @DisplayName("excluir devolve 204 e a adoção deixa de existir")
    void excluir() {
        long id = criar(form("PENDENTE"));

        api().delete("/adocoes/{id}", id).then().statusCode(204);

        api().get("/adocoes/{id}", id).then().statusCode(404);
    }

    @Test
    @DisplayName("excluir leva junto os acompanhamentos da adoção")
    void excluirRemoveAcompanhamentos() {
        long id = criar(form("APROVADA"));
        long acompanhamentoId = massa.acompanhamento(id).getLong("id");

        api().delete("/adocoes/{id}", id).then().statusCode(204);

        api().get("/acompanhamentos/{id}", acompanhamentoId).then().statusCode(404);
    }

    @Test
    @DisplayName("excluir libera a exclusão da ONG, do animal e do adotante")
    void excluirLiberaCadastros() {
        long id = criar(form("PENDENTE"));
        api().delete("/ongs/{id}", ongId).then().statusCode(400);

        api().delete("/adocoes/{id}", id).then().statusCode(204);

        api().delete("/ongs/{id}", ongId).then().statusCode(204);
        api().delete("/animais/{id}", animalId).then().statusCode(204);
        api().delete("/adotantes/{id}", adotanteId).then().statusCode(204);
    }

    @Test
    @DisplayName("excluir id inexistente devolve 404")
    void excluirInexistente() {
        api().delete("/adocoes/{id}", ID_INEXISTENTE).then().statusCode(404);
    }

    @Nested
    @DisplayName("Documento PDF")
    class Documento {

        private Response criarComArquivo(String parte, String nomeArquivo, byte[] conteudo, String tipo) {
            return api().contentType("multipart/form-data")
                    .multiPart("data", Dados.json(form("PENDENTE")))
                    .multiPart(parte, nomeArquivo, conteudo, tipo)
                    .post("/adocoes");
        }

        private long criarComPdf(byte[] pdf) {
            JsonPath criado = criarComArquivo("document", "termo.pdf", pdf, "application/pdf")
                    .then()
                    .statusCode(201)
                    .extract().jsonPath();
            long id = criado.getLong("id");
            massa.excluirAoFinal("/adocoes/" + id);
            return id;
        }

        @Test
        @DisplayName("criar com PDF guarda o documento e o devolve no download")
        void criarComPdf() {
            byte[] pdf = Dados.pdf();
            long id = criarComPdf(pdf);

            byte[] baixado = api().get("/adocoes/{id}/document", id)
                    .then()
                    .statusCode(200)
                    .contentType("application/pdf")
                    .header("Content-Disposition", containsString("adoption-" + id + ".pdf"))
                    .extract().asByteArray();

            assertThat(baixado).isEqualTo(pdf);
        }

        @Test
        @DisplayName("a parte também pode se chamar \"media\"")
        void parteMedia() {
            Response response = criarComArquivo("media", "termo.pdf", Dados.pdf(), "application/pdf");
            response.then().statusCode(201);
            massa.excluirAoFinal("/adocoes/" + response.jsonPath().getLong("id"));
        }

        @Test
        @DisplayName("PDF enviado como application/octet-stream é aceito")
        void octetStream() {
            Response response = criarComArquivo("document", "termo.pdf", Dados.pdf(), "application/octet-stream");
            response.then().statusCode(201);
            massa.excluirAoFinal("/adocoes/" + response.jsonPath().getLong("id"));
        }

        @Test
        @DisplayName("multipart sem arquivo cria a adoção sem documento")
        void multipartSemArquivo() {
            Response response = api().contentType("multipart/form-data")
                    .multiPart("data", Dados.json(form("PENDENTE")))
                    .post("/adocoes");
            response.then().statusCode(201);
            long id = response.jsonPath().getLong("id");
            massa.excluirAoFinal("/adocoes/" + id);

            api().get("/adocoes/{id}/document", id).then().statusCode(404);
        }

        @Test
        @DisplayName("arquivo com tipo diferente de PDF devolve 400")
        void tipoNaoPdf() {
            criarComArquivo("document", "foto.png", Dados.png(), "image/png")
                    .then()
                    .statusCode(400)
                    .body("camposInvalidos.campo", hasItem("document"))
                    .body("camposInvalidos.mensagem", hasItem("The uploaded file must be a PDF."));
        }

        @Test
        @DisplayName("arquivo que não começa com %PDF- devolve 400")
        void conteudoNaoPdf() {
            criarComArquivo("document", "falso.pdf", "não sou um PDF".getBytes(), "application/pdf")
                    .then()
                    .statusCode(400)
                    .body("camposInvalidos.campo", hasItem("document"))
                    .body("camposInvalidos.mensagem", hasItem("The uploaded file is not a valid PDF."));
        }

        @Test
        @DisplayName("parte data com JSON inválido devolve 400")
        void dataInvalida() {
            api().contentType("multipart/form-data")
                    .multiPart("data", "{isso não é json")
                    .post("/adocoes")
                    .then()
                    .statusCode(400);
        }

        @Test
        @DisplayName("adoção sem documento devolve 404 no download")
        void semDocumento() {
            long id = criar(form("PENDENTE"));

            api().get("/adocoes/{id}/document", id).then().statusCode(404);
        }

        @Test
        @DisplayName("PUT multipart substitui o documento")
        void substituirDocumento() {
            long id = criarComPdf(Dados.pdf());
            byte[] novo = Dados.pdf();

            api().contentType("multipart/form-data")
                    .multiPart("data", Dados.json(form("APROVADA")))
                    .multiPart("document", "termo-assinado.pdf", novo, "application/pdf")
                    .put("/adocoes/{id}", id)
                    .then()
                    .statusCode(200)
                    .body("status", equalTo("APROVADA"));

            assertThat(api().get("/adocoes/{id}/document", id).then().statusCode(200).extract().asByteArray())
                    .isEqualTo(novo);
        }

        @Test
        @DisplayName("PUT JSON sem documento mantém o PDF que já existia")
        void atualizarMantemDocumento() {
            byte[] pdf = Dados.pdf();
            long id = criarComPdf(pdf);

            api().body(form("CONCLUIDA")).put("/adocoes/{id}", id).then().statusCode(200);

            assertThat(api().get("/adocoes/{id}/document", id).then().statusCode(200).extract().asByteArray())
                    .isEqualTo(pdf);
        }
    }
}
