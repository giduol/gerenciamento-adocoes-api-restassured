package io.github.go.adocoes.support;

import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.extension.RegisterExtension;

/** Base dos testes: requisições autenticadas e massa de dados com limpeza automática. */
public abstract class TesteApi {

    /** Id que não existe na base, para os cenários de 404. */
    protected static final long ID_INEXISTENTE = 999_999_999L;

    @RegisterExtension
    protected final Massa massa = new Massa();

    /** Requisição com a sessão autenticada (cookies + CSRF). */
    protected RequestSpecification api() {
        return Sessao.autenticada().requisicao();
    }
}
