package io.github.go.adocoes.support;

import java.net.URI;
import java.util.Set;

/**
 * Configuração dos testes. Cada valor pode vir de uma propriedade do sistema
 * ({@code mvn test -DbaseUrl=...}) ou de uma variável de ambiente ({@code BASE_URL=...}).
 */
public final class Config {

    public static final String BASE_URL = valor("baseUrl", "BASE_URL", "http://localhost:8080")
            .replaceAll("/$", "");
    public static final String USERNAME = valor("apiUsername", "API_USERNAME", "admin");
    public static final String PASSWORD = valor("apiPassword", "API_PASSWORD", "admin");
    private static final boolean ALLOW_REMOTE =
            Boolean.parseBoolean(valor("allowRemote", "ALLOW_REMOTE", "false"));

    private static final Set<String> HOSTS_LOCAIS = Set.of("localhost", "127.0.0.1", "host.docker.internal");

    private Config() {
    }

    /**
     * Os testes criam e excluem registros. Para não sujar produção por engano,
     * só rodam contra um endereço local, a não ser que ALLOW_REMOTE=true.
     */
    static void garantirAlvoLocal() {
        String host = URI.create(BASE_URL).getHost();
        if (!HOSTS_LOCAIS.contains(host) && !ALLOW_REMOTE) {
            throw new IllegalStateException(
                    "BASE_URL aponta para \"" + host + "\", que não é local. "
                            + "Os testes criam e excluem dados e só devem rodar contra a API local. "
                            + "Se tiver certeza, use -DallowRemote=true.");
        }
    }

    private static String valor(String propriedade, String variavel, String padrao) {
        String valor = System.getProperty(propriedade);
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(variavel);
        }
        return valor == null || valor.isBlank() ? padrao : valor;
    }
}
