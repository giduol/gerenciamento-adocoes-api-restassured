package io.github.go.adocoes.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Payloads das requisições. Nome, CPF, CNPJ e e-mail precisam ser únicos na API,
 * então cada chamada gera um sufixo novo. Os nomes de ONG e adotante têm no máximo
 * 30 caracteres no banco, por isso o sufixo é curto (base 36).
 * Todo registro criado aqui começa com "RA " para ser fácil de achar no banco.
 */
public final class Dados {

    private static final AtomicInteger CONTADOR = new AtomicInteger();
    private static final ObjectMapper JSON = new ObjectMapper();

    private Dados() {
    }

    public record OngForm(String name, String cnpj, String email, String contact, String phone) {
        public OngForm comNome(String novoNome) {
            return new OngForm(novoNome, cnpj, email, contact, phone);
        }
    }

    public record AnimalForm(
            String name,
            String species,
            String birthDate,
            String breed,
            String specialCharacteristics,
            String knownDiseases
    ) {
        public AnimalForm comNome(String novoNome) {
            return new AnimalForm(novoNome, species, birthDate, breed, specialCharacteristics, knownDiseases);
        }
    }

    public record AdotanteForm(String name, String cpf, String address, String email, String phone) {
        public AdotanteForm comNome(String novoNome) {
            return new AdotanteForm(novoNome, cpf, address, email, phone);
        }
    }

    public record AdocaoForm(Long ongId, Long animalId, Long adotanteId, String status) {
    }

    public record AcompanhamentoForm(
            Integer periodDays,
            Boolean animalWithAdopter,
            Boolean animalHealthy,
            Boolean animalReturned,
            Boolean animalNotFound,
            List<String> methods,
            String notes
    ) {
    }

    public static OngForm ong() {
        String id = sufixo();
        return new OngForm("RA ONG " + id, digitos(14), "ra-ong-" + id + "@exemplo.test", "Contato RA", "11" + digitos(9));
    }

    public static AnimalForm animal() {
        return new AnimalForm("RA Animal " + sufixo(), "Cachorro", "2022-03-15", "SRD",
                "Criado pelo teste funcional", null);
    }

    public static AdotanteForm adotante() {
        String id = sufixo();
        return new AdotanteForm("RA Adotante " + id, digitos(11), "Rua do Teste, 123",
                "ra-adotante-" + id + "@exemplo.test", "11" + digitos(9));
    }

    public static AdocaoForm adocao(long ongId, long animalId, long adotanteId, String status) {
        return new AdocaoForm(ongId, animalId, adotanteId, status);
    }

    public static AcompanhamentoForm acompanhamento() {
        return new AcompanhamentoForm(30, true, true, false, false, List.of("IN_PERSON", "PHOTOS"),
                "Acompanhamento criado pelo teste funcional.");
    }

    /** Serializa um payload em JSON, para a parte "data" das requisições multipart. */
    public static String json(Object corpo) {
        try {
            return JSON.writeValueAsString(corpo);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Não foi possível serializar " + corpo, e);
        }
    }

    /** Conteúdo mínimo que passa na validação de PDF da API (começa com "%PDF-"). */
    public static byte[] pdf() {
        return ("%PDF-1.4\n% Documento de adoção gerado pelo teste " + sufixo() + "\n%%EOF\n")
                .getBytes(StandardCharsets.US_ASCII);
    }

    /** PNG de 1x1 pixel. */
    public static byte[] png() {
        return Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");
    }

    public static String nomeUnico(String prefixo) {
        return prefixo + " " + sufixo();
    }

    private static String sufixo() {
        String horario = Long.toString(System.currentTimeMillis(), 36);
        return horario.substring(horario.length() - 6) + "-" + Integer.toString(CONTADOR.incrementAndGet(), 36);
    }

    private static String digitos(int tamanho) {
        var random = ThreadLocalRandom.current();
        var sb = new StringBuilder(tamanho);
        for (int i = 0; i < tamanho; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
