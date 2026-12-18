package br.uece.extensao.redacao.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

class OpenAiPropertiesTest {

    @Test
    void carregaVariavelDeAmbienteComPrioridadeSobreArquivoLocal() throws IOException {
        OpenAiProperties properties = carregar(Map.of("OPENAI_API_KEY", "  \"sk-teste-ambiente\"  "),
                Map.of("OPENAI_API_KEY", "sk-teste-local"));

        assertTrue(properties.chaveConfigurada());
        assertEquals("sk-teste-ambiente", properties.apiKey());
    }

    @Test
    void carregaChaveDoArquivoLocalQuandoNaoHaVariavel() throws IOException {
        OpenAiProperties properties = carregar(Map.of(), Map.of("OPENAI_API_KEY", "sk-teste-local"));

        assertTrue(properties.chaveConfigurada());
        assertEquals("sk-teste-local", properties.apiKey());
    }

    @Test
    void chaveAusenteOuPlaceholderNaoContaComoConfigurada() throws IOException {
        assertFalse(carregar(Map.of(), Map.of()).chaveConfigurada());
        assertFalse(new OpenAiProperties("${OPENAI_API_KEY}", null, null, null).chaveConfigurada());
        for (String chave : new String[]{"", "  ", "sk-coloque-sua-chave-aqui", "sk-..."}) {
            assertFalse(carregar(Map.of("OPENAI_API_KEY", chave), Map.of()).chaveConfigurada());
        }
    }

    private static OpenAiProperties carregar(Map<String, Object> variaveis, Map<String, Object> local)
            throws IOException {
        StandardEnvironment ambiente = new StandardEnvironment();
        var fontes = ambiente.getPropertySources();
        fontes.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        fontes.replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                new SystemEnvironmentPropertySource(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                        variaveis));
        fontes.addLast(new MapPropertySource("arquivo-local", local));
        fontes.addLast(new PropertiesPropertySource("application.properties",
                PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"))));
        return Binder.get(ambiente).bind("openai", OpenAiProperties.class).get();
    }
}
