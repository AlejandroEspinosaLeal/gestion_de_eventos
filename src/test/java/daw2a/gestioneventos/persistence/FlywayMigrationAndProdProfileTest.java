package daw2a.gestioneventos.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class FlywayMigrationAndProdProfileTest {

    @Autowired
    private Flyway flyway;

    @Test
    void flywayShouldApplyV1AndV2MigrationsFromScratch() {
        List<String> appliedVersions = Arrays.stream(flyway.info().applied())
                .map(MigrationInfo::getVersion)
                .map(Object::toString)
                .toList();

        assertThat(appliedVersions).containsExactly("1", "2");
    }

    @Test
    void productionProfileMustUseFlywayAndNeverAutoCreateOrUpdateSchema() throws Exception {
        ClassPathResource prodPropsResource = new ClassPathResource("application-prod.properties");
        assertThat(prodPropsResource.exists()).isTrue();

        Properties props = new Properties();
        try (InputStream is = prodPropsResource.getInputStream()) {
            props.load(is);
        }

        assertThat(props.getProperty("spring.flyway.enabled")).isEqualTo("true");
        assertThat(props.getProperty("spring.jpa.hibernate.ddl-auto"))
                .isIn("validate", "none")
                .isNotIn("create", "create-drop", "update");
        assertThat(props.getProperty("spring.h2.console.enabled")).isEqualTo("false");
    }
}
