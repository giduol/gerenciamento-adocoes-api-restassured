package io.github.go.adocoes.testes;

import io.github.go.adocoes.support.Dados;
import io.github.go.adocoes.support.Dados.AcompanhamentoForm;
import io.github.go.adocoes.support.TesteApi;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

@DisplayName("Acompanhamentos")
class AcompanhamentoTest extends TesteApi {

    private JsonPath adocao;
    private long adocaoId;

    @BeforeEach
    void criarAdocao() {
        adocao = massa.adocao();
        adocaoId = adocao.getLong("id");
    }

    private static AcompanhamentoForm form(Integer periodo, Boolean comAdotante, Boolean saudavel,
                                           Boolean devolvido, Boolean naoEncontrado, String notas) {
        return new AcompanhamentoForm(periodo, comAdotante, saudavel, devolvido, naoEncontrado, null, notas);
    }

    private Response postar(AcompanhamentoForm form) {
        Response response = api().body(form).post("/adocoes/{id}/acompanhamentos", adocaoId);
        if (response.statusCode() == 201) {
            massa.excluirAoFinal("/acompanhamentos/" + response.jsonPath().getLong("id"));
        }
        return response;
    }

    @Test
    @DisplayName("criar devolve 201 com os dados da adoção, do animal e do adotante")
    void criar() {
        AcompanhamentoForm form = Dados.acompanhamento();

        postar(form).then()
                .statusCode(201)
                .body(matchesJsonSchemaInClasspath("schemas/acompanhamento.json"))
                .body("adoptionId", equalTo((int) adocaoId))
                .body("animalId", equalTo(adocao.getInt("animal.id")))
                .body("animalName", equalTo(adocao.getString("animal.name")))
                .body("adopterId", equalTo(adocao.getInt("adotante.id")))
                .body("adopterName", equalTo(adocao.getString("adotante.name")))
                .body("periodDays", equalTo(30))
                .body("animalWithAdopter", equalTo(true))
                .body("animalHealthy", equalTo(true))
                .body("methods", containsInAnyOrder("IN_PERSON", "PHOTOS"))
                .body("mediaFiles", empty())
                .body("notes", equalTo(form.notes()))
                .body("performedAt", notNullValue());
    }

    @ParameterizedTest(name = "{0} dias")
    @ValueSource(ints = {7, 30, 60, 90, 180, 365})
    @DisplayName("aceita os períodos previstos")
    void periodosValidos(int dias) {
        postar(form(dias, true, null, null, null, null))
                .then().statusCode(201).body("periodDays", equalTo(dias));
    }

    @ParameterizedTest(name = "{0} dias")
    @ValueSource(ints = {0, 1, 15, 45, 366, -7})
    @DisplayName("período fora da lista devolve 400 no campo periodDays")
    void periodoInvalido(int dias) {
        postar(form(dias, true, null, null, null, null))
                .then()
                .statusCode(400)
                .body(matchesJsonSchemaInClasspath("schemas/erro-validacao.json"))
                .body("camposInvalidos.campo", contains("periodDays"))
                .body("camposInvalidos[0].mensagem", equalTo("The period must be 7, 30, 60, 90, 180, or 365 days."));
    }

    @Test
    @DisplayName("sem período devolve 400 no campo periodDays")
    void semPeriodo() {
        postar(form(null, true, null, null, null, null))
                .then().statusCode(400).body("camposInvalidos.campo", contains("periodDays"));
    }

    @Test
    @DisplayName("sem resposta, meio, arquivo ou observação devolve 400 no campo followUp")
    void acompanhamentoVazio() {
        postar(form(30, null, null, null, null, "   "))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("followUp"));
    }

    @Test
    @DisplayName("só uma observação já basta")
    void somenteObservacao() {
        postar(form(30, null, null, null, null, "Contato por telefone.")).then().statusCode(201);
    }

    @Test
    @DisplayName("só um meio de acompanhamento já basta")
    void somenteMeio() {
        postar(new AcompanhamentoForm(30, null, null, null, null, List.of("VIDEOS"), null))
                .then().statusCode(201).body("methods", contains("VIDEOS"));
    }

    @Test
    @DisplayName("meio de acompanhamento desconhecido devolve 400")
    void meioInvalido() {
        postar(new AcompanhamentoForm(30, null, null, null, null, List.of("TELEPATIA"), null))
                .then().statusCode(400);
    }

    @Test
    @DisplayName("animal devolvido não pode estar com o adotante")
    void devolvidoComAdotante() {
        postar(form(30, true, null, true, null, "Foi devolvido."))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("animalWithAdopter"))
                .body("camposInvalidos[0].mensagem", equalTo("A returned animal cannot be with the adopter."));
    }

    @Test
    @DisplayName("animal não encontrado não pode estar com o adotante")
    void naoEncontradoComAdotante() {
        postar(form(30, true, null, null, true, "Não foi encontrado."))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("animalWithAdopter"))
                .body("camposInvalidos[0].mensagem",
                        equalTo("An animal that was not found cannot be with the adopter."));
    }

    @Test
    @DisplayName("animal devolvido exige observação")
    void devolvidoSemObservacao() {
        postar(form(30, false, null, true, null, null))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("notes"));
    }

    @Test
    @DisplayName("animal não encontrado exige observação")
    void naoEncontradoSemObservacao() {
        postar(form(30, false, null, null, true, null))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("notes"));
    }

    @Test
    @DisplayName("animal devolvido com observação é aceito")
    void devolvidoComObservacao() {
        postar(form(30, false, null, true, null, "Adotante se mudou e devolveu o animal."))
                .then().statusCode(201).body("animalReturned", equalTo(true));
    }

    @Test
    @DisplayName("observação com 10000 caracteres é aceita; com 10001, recusada")
    void limiteObservacao() {
        postar(form(30, null, null, null, null, "a".repeat(10_000))).then().statusCode(201);

        postar(form(30, null, null, null, null, "a".repeat(10_001)))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", contains("notes"))
                .body("camposInvalidos[0].mensagem", equalTo("Notes must not exceed 10000 characters."));
    }

    @Test
    @DisplayName("vários erros vêm juntos na mesma resposta")
    void variosErros() {
        postar(form(15, true, null, true, null, null))
                .then()
                .statusCode(400)
                .body("camposInvalidos.campo", hasItems("periodDays", "animalWithAdopter", "notes"));
    }

    @Test
    @DisplayName("adoção inexistente devolve 404 ao criar")
    void criarEmAdocaoInexistente() {
        api().body(Dados.acompanhamento())
                .post("/adocoes/{id}/acompanhamentos", ID_INEXISTENTE)
                .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("listar por adoção devolve os acompanhamentos em ordem de realização")
    void listarPorAdocao() {
        long primeiro = postar(Dados.acompanhamento()).jsonPath().getLong("id");
        long segundo = postar(Dados.acompanhamento()).jsonPath().getLong("id");

        assertThat(api().get("/adocoes/{id}/acompanhamentos", adocaoId)
                .then().statusCode(200)
                .extract().jsonPath().getList("id", Long.class))
                .containsExactly(primeiro, segundo);
    }

    @Test
    @DisplayName("listar por adoção sem acompanhamentos devolve lista vazia")
    void listarPorAdocaoVazia() {
        api().get("/adocoes/{id}/acompanhamentos", adocaoId).then().statusCode(200).body("$", empty());
    }

    @Test
    @DisplayName("listar por adoção inexistente devolve 404")
    void listarPorAdocaoInexistente() {
        api().get("/adocoes/{id}/acompanhamentos", ID_INEXISTENTE).then().statusCode(404);
    }

    @Test
    @DisplayName("listar pelo CPF do adotante devolve o acompanhamento com a adoção")
    void listarPorCpf() {
        long id = postar(Dados.acompanhamento()).jsonPath().getLong("id");

        api().queryParam("cpf", adocao.getString("adotante.cpf"))
                .get("/acompanhamentos")
                .then()
                .statusCode(200)
                .body("acompanhamentos", hasSize(1))
                .body("acompanhamentos[0].acompanhamento.id", equalTo((int) id))
                .body("acompanhamentos[0].adocao.id", equalTo((int) adocaoId))
                .body("acompanhamentos[0].adocao.adotante.cpf", equalTo(adocao.getString("adotante.cpf")));
    }

    @Test
    @DisplayName("listar por CPF sem acompanhamentos devolve lista vazia")
    void listarPorCpfSemRegistros() {
        api().queryParam("cpf", "00000000000-nao-existe")
                .get("/acompanhamentos")
                .then()
                .statusCode(200)
                .body("acompanhamentos", empty());
    }

    @Test
    @DisplayName("listar sem o parâmetro cpf devolve 400")
    void listarSemCpf() {
        api().get("/acompanhamentos").then().statusCode(400);
    }

    @Test
    @DisplayName("obter por id devolve o acompanhamento")
    void obterPorId() {
        long id = postar(Dados.acompanhamento()).jsonPath().getLong("id");

        api().get("/acompanhamentos/{id}", id)
                .then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/acompanhamento.json"))
                .body("id", equalTo((int) id))
                .body("adoptionId", equalTo((int) adocaoId));
    }

    @Test
    @DisplayName("obter id inexistente devolve 404")
    void obterInexistente() {
        api().get("/acompanhamentos/{id}", ID_INEXISTENTE).then().statusCode(404);
    }

    @Test
    @DisplayName("excluir devolve 204 e o acompanhamento deixa de existir")
    void excluir() {
        long id = postar(Dados.acompanhamento()).jsonPath().getLong("id");

        api().delete("/acompanhamentos/{id}", id).then().statusCode(204);

        api().get("/acompanhamentos/{id}", id).then().statusCode(404);
        api().get("/adocoes/{id}", adocaoId).then().statusCode(200);
    }

    @Test
    @DisplayName("excluir id inexistente devolve 404")
    void excluirInexistente() {
        api().delete("/acompanhamentos/{id}", ID_INEXISTENTE).then().statusCode(404);
    }

    @Nested
    @DisplayName("Fotos e vídeos")
    class Midias {

        private RequestSpecification multipart(AcompanhamentoForm form) {
            return api().contentType("multipart/form-data").multiPart("data", Dados.json(form));
        }

        private Response postar(RequestSpecification requisicao) {
            Response response = requisicao.post("/adocoes/{id}/acompanhamentos", adocaoId);
            if (response.statusCode() == 201) {
                massa.excluirAoFinal("/acompanhamentos/" + response.jsonPath().getLong("id"));
            }
            return response;
        }

        @Test
        @DisplayName("upload de imagem fica disponível para download")
        void uploadEDownload() {
            byte[] png = Dados.png();

            JsonPath criado = postar(multipart(form(30, true, null, null, null, null))
                    .multiPart("files", "foto.png", png, "image/png"))
                    .then()
                    .statusCode(201)
                    .body("mediaFiles", hasSize(1))
                    .body("mediaFiles[0].index", equalTo(0))
                    .body("mediaFiles[0].fileName", equalTo("foto.png"))
                    .body("mediaFiles[0].contentType", equalTo("image/png"))
                    .body("mediaFiles[0].sizeBytes", equalTo(png.length))
                    .body("mediaFiles[0].downloadUrl", not(emptyOrNullString()))
                    .extract().jsonPath();
            long id = criado.getLong("id");

            byte[] baixado = api().get("/acompanhamentos/{id}/media/{index}", id, 0)
                    .then()
                    .statusCode(200)
                    .contentType("image/png")
                    .header("Content-Disposition", allOf(containsString("attachment"), containsString("foto.png")))
                    .extract().asByteArray();
            assertThat(baixado).isEqualTo(png);
        }

        @Test
        @DisplayName("só um arquivo, sem outra informação, já basta")
        void somenteArquivo() {
            postar(multipart(form(30, null, null, null, null, null))
                    .multiPart("files", "foto.png", Dados.png(), "image/png"))
                    .then().statusCode(201);
        }

        @Test
        @DisplayName("as partes \"files\" e \"medias\" são somadas")
        void filesEMedias() {
            postar(multipart(form(30, true, null, null, null, null))
                    .multiPart("files", "a.png", Dados.png(), "image/png")
                    .multiPart("medias", "b.png", Dados.png(), "image/png"))
                    .then()
                    .statusCode(201)
                    .body("mediaFiles.fileName", containsInAnyOrder("a.png", "b.png"));
        }

        @Test
        @DisplayName("índice de mídia inexistente devolve 404")
        void indiceInexistente() {
            long id = postar(multipart(form(30, true, null, null, null, null))
                    .multiPart("files", "foto.png", Dados.png(), "image/png"))
                    .then().statusCode(201).extract().jsonPath().getLong("id");

            api().get("/acompanhamentos/{id}/media/{index}", id, 1).then().statusCode(404);
            api().get("/acompanhamentos/{id}/media/{index}", id, -1).then().statusCode(404);
        }

        @Test
        @DisplayName("tipo de arquivo não permitido devolve 400 no campo files")
        void tipoNaoPermitido() {
            postar(multipart(form(30, true, null, null, null, null))
                    .multiPart("files", "documento.txt", "texto".getBytes(), "text/plain"))
                    .then()
                    .statusCode(400)
                    .body("camposInvalidos.campo", hasItem("files"))
                    .body("camposInvalidos.mensagem",
                            hasItem("Only JPEG, PNG, GIF, WebP, MP4, WebM, and QuickTime files are allowed."));
        }

        @Test
        @DisplayName("mais de 5 arquivos devolve 400")
        void maisDeCincoArquivos() {
            var requisicao = multipart(form(30, true, null, null, null, null));
            for (int i = 0; i < 6; i++) {
                requisicao.multiPart("files", "foto-" + i + ".png", Dados.png(), "image/png");
            }

            postar(requisicao)
                    .then()
                    .statusCode(400)
                    .body("camposInvalidos.mensagem", hasItem("Upload no more than 5 files per follow-up."));
        }

        @Test
        @DisplayName("parte data com JSON inválido devolve 400")
        void dataInvalida() {
            postar(api().contentType("multipart/form-data").multiPart("data", "{nao e json"))
                    .then().statusCode(400);
        }
    }
}
