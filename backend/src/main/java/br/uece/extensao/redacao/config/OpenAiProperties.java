package br.uece.extensao.redacao.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "openai")
public record OpenAiProperties(String apiKey, String model, String baseUrl, Duration timeout) {

    public OpenAiProperties {
        apiKey = normalizarChave(apiKey);
    }

    public boolean chaveConfigurada() {
        return !apiKey.isEmpty();
    }

    private static String normalizarChave(String valor) {
        if (valor == null) {
            return "";
        }
        String chave = valor.strip();
        // Alguns painéis de hospedagem mantêm aspas copiadas junto com o valor.
        if (chave.length() >= 2 && ((chave.startsWith("\"") && chave.endsWith("\""))
                || (chave.startsWith("'") && chave.endsWith("'")))) {
            chave = chave.substring(1, chave.length() - 1).strip();
        }
        if (chave.startsWith("${") || chave.equals("sk-coloque-sua-chave-aqui")
                || chave.equals("sk-...") || chave.chars().anyMatch(Character::isWhitespace)
                || chave.indexOf('"') >= 0 || chave.indexOf('\'') >= 0) {
            return "";
        }
        return chave;
    }
}
