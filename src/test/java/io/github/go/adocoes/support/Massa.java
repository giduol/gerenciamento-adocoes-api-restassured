package io.github.go.adocoes.support;

import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Cria a massa de dados dos testes e exclui tudo ao fim de cada teste, na ordem inversa
 * da criação (a adoção sai antes da ONG, do animal e do adotante que ela referencia).
 *
 * <pre>
 * &#64;RegisterExtension
 * Massa massa = new Massa();
 * </pre>
 */
public class Massa implements AfterEachCallback {

    private final Deque<String> paraExcluir = new ArrayDeque<>();

    public JsonPath ong() {
        return criar("/ongs", Dados.ong());
    }

    public JsonPath animal() {
        return criar("/animais", Dados.animal());
    }

    public JsonPath adotante() {
        return criar("/adotantes", Dados.adotante());
    }

    /** Cria ONG, animal e adotante novos e uma adoção PENDENTE ligando os três. */
    public JsonPath adocao() {
        long ongId = ong().getLong("id");
        long animalId = animal().getLong("id");
        long adotanteId = adotante().getLong("id");
        return criar("/adocoes", Dados.adocao(ongId, animalId, adotanteId, "PENDENTE"));
    }

    public JsonPath acompanhamento(long adocaoId) {
        return criar("/adocoes/" + adocaoId + "/acompanhamentos", Dados.acompanhamento());
    }

    /**
     * Agenda a exclusão de um registro criado pelo próprio teste, por exemplo {@code "/ongs/12"}.
     * Para acompanhamentos, use o caminho {@code "/acompanhamentos/{id}"}.
     */
    public void excluirAoFinal(String caminho) {
        paraExcluir.push(caminho);
    }

    private JsonPath criar(String caminho, Object corpo) {
        JsonPath criado = Sessao.autenticada().requisicao()
                .body(corpo)
                .post(caminho)
                .then()
                .statusCode(201)
                .extract()
                .jsonPath();
        String recurso = caminho.endsWith("/acompanhamentos") ? "/acompanhamentos" : caminho;
        excluirAoFinal(recurso + "/" + criado.getLong("id"));
        return criado;
    }

    @Override
    public void afterEach(ExtensionContext context) {
        while (!paraExcluir.isEmpty()) {
            // 404 é esperado quando o próprio teste já excluiu o registro.
            Sessao.autenticada().requisicao().delete(paraExcluir.pop());
        }
    }
}
