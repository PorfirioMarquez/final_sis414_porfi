package com.sisi414.parcial.config;

import com.sisi414.parcial.common.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.stream.Collectors;

@Component
public class SeedDataLoader implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(SeedDataLoader.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final boolean enabled;
    private final String adminPassword;

    public SeedDataLoader(
            DataSource dataSource,
            JdbcTemplate jdbcTemplate,
            @Value("${sisi414.seed.enabled:true}") boolean enabled,
            @Value("${sisi414.seed.admin-password:}") String adminPassword) {

        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
        this.enabled = enabled;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {

        if (!enabled) {
            log.info("Carga inicial deshabilitada.");
            return;
        }

        Integer unidades = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM unidadadmin", Integer.class);

        Integer meses = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mes", Integer.class);

        boolean baseVacia =
                (unidades == null || unidades == 0) &&
                (meses == null || meses == 0);

        if (baseVacia) {
            cargarSeed();
        } else {
            log.info("La base ya contiene datos principales. Se conservan.");
        }

        crearAdministradorSiNoExiste();
    }

    private void cargarSeed() throws Exception {

        String databaseProduct;

        try (Connection connection = dataSource.getConnection()) {
            databaseProduct =
                    connection.getMetaData().getDatabaseProductName();
        }

        log.info("Base de datos detectada: {}", databaseProduct);

        ClassPathResource seedResource =
                new ClassPathResource("seed/seed.sql");

        String sql = seedResource.getContentAsString(
                StandardCharsets.UTF_8);

        // No insertar el administrador LEGACY del SQL.
        // Se creará uno nuevo con contraseña PBKDF2.
        sql = sql.lines()
                .filter(line -> !line.stripLeading()
                        .toLowerCase()
                        .startsWith("insert into passw"))
                .collect(Collectors.joining("\n"));

        if (databaseProduct.toLowerCase().contains("postgresql")) {
            sql = sql.replaceAll(
                    "(?im)^\\s*SET\\s+REFERENTIAL_INTEGRITY\\s+(?:FALSE|TRUE)\\s*;\\s*$",
                    "");
        }

        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator();

        populator.addScript(new ByteArrayResource(
                sql.getBytes(StandardCharsets.UTF_8)));

        populator.execute(dataSource);

        log.info("Carga inicial completada.");
    }

    private void crearAdministradorSiNoExiste() {

        Integer usuarios = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM passw", Integer.class);

        if (usuarios != null && usuarios > 0) {
            log.info("La tabla passw ya contiene usuarios.");
            return;
        }

        if (adminPassword == null || adminPassword.length() < 8) {
            log.error(
                    "No se creó el administrador: configura sisi414.seed.admin-password con una contraseña de al menos 8 caracteres.");
            return;
        }

        String hash = PasswordHasher.hash(adminPassword);

        jdbcTemplate.update(
                """
                INSERT INTO passw
                (usuario, completo, des, psw, tipo, grupo, feult, usuar)
                VALUES (?, ?, ?, ?, ?, ?, CURRENT_DATE, ?)
                """,
                "admin",
                "Administrador",
                null,
                hash,
                true,
                "Admin",
                "admin"
        );

        log.info("Administrador inicial creado con contraseña PBKDF2.");
    }
}