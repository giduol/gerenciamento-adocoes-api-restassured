package io.github.go.adocoes.support;

import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.http.Cookie;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Faz o papel do navegador: guarda os cookies que a API devolve (JSESSIONID e XSRF-TOKEN),
 * reenvia-os nas próximas requisições e acrescenta o cabeçalho do token CSRF.
 */
class SessaoFilter implements Filter {

    private final Map<String, String> cookies = new LinkedHashMap<>();
    private String csrfHeader;
    private String csrfToken;

    void csrf(String header, String token) {
        this.csrfHeader = header;
        this.csrfToken = token;
    }

    Map<String, String> cookies() {
        return Map.copyOf(cookies);
    }

    @Override
    public Response filter(
            FilterableRequestSpecification requisicao,
            FilterableResponseSpecification resposta,
            FilterContext contexto
    ) {
        cookies.forEach((nome, valor) -> {
            if (!requisicao.getCookies().hasCookieWithName(nome)) {
                requisicao.cookie(nome, valor);
            }
        });
        if (csrfToken != null && !requisicao.getHeaders().hasHeaderWithName(csrfHeader)) {
            requisicao.header(csrfHeader, csrfToken);
        }

        Response response = contexto.next(requisicao, resposta);

        for (Cookie cookie : response.getDetailedCookies()) {
            boolean removido = cookie.getMaxAge() == 0 || cookie.getValue() == null || cookie.getValue().isEmpty();
            if (removido) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie.getValue());
            }
        }
        return response;
    }
}
